package dev.auralis.studio.audio

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.os.Build
import android.util.Log
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import dev.auralis.studio.core.model.AudioConfig
import dev.auralis.studio.core.model.AudioDspState
import dev.auralis.studio.core.model.AudioSignalPathStage
import dev.auralis.studio.core.model.DspEqPreset
import dev.auralis.studio.core.model.PitchMath
import dev.auralis.studio.core.model.PitchTempoMode
import dev.auralis.studio.core.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private const val TAG = "AudioDspController"

/**
 * Abstraction over Android [android.media.audiofx] so hardware effect attachment
 * stays resilient to missing OEM DSP drivers and remains deterministic in unit tests.
 */
interface AudioEffectHandle {
    fun applyEqualizer(enabled: Boolean, bandLevelsDb: List<Float>)
    fun applyBassBoost(strength: Int)
    fun applyReverb(preset: Int)
    fun applyLoudness(gainMb: Int, normalized: Boolean)
    fun release()
}

private class AndroidAudioEffectHandle(sessionId: Int) : AudioEffectHandle {
    private val equalizer: Equalizer? = runCatching {
        Equalizer(0, sessionId)
    }.onFailure {
        Log.w(TAG, "Equalizer unavailable for session $sessionId: ${it.message}")
    }.getOrNull()

    private val bassBoost: BassBoost? = runCatching {
        BassBoost(0, sessionId)
    }.onFailure {
        Log.w(TAG, "BassBoost unavailable for session $sessionId: ${it.message}")
    }.getOrNull()

    private val presetReverb: PresetReverb? = runCatching {
        PresetReverb(0, sessionId)
    }.onFailure {
        Log.w(TAG, "PresetReverb unavailable for session $sessionId: ${it.message}")
    }.getOrNull()

    private val loudnessEnhancer: LoudnessEnhancer? = runCatching {
        LoudnessEnhancer(sessionId)
    }.onFailure {
        Log.w(TAG, "LoudnessEnhancer unavailable for session $sessionId: ${it.message}")
    }.getOrNull()

    override fun applyEqualizer(enabled: Boolean, bandLevelsDb: List<Float>) {
        val eq = equalizer ?: return
        runCatching {
            eq.enabled = enabled
            val numBands = eq.numberOfBands.toInt()
            if (numBands <= 0 || bandLevelsDb.isEmpty()) return@runCatching
            val range = eq.bandLevelRange
            val minMb = range.getOrElse(0) { (-1500).toShort() }.toInt()
            val maxMb = range.getOrElse(1) { 1500.toShort() }.toInt()
            for (bandIdx in 0 until numBands) {
                val mappedIdx = if (numBands == bandLevelsDb.size) {
                    bandIdx
                } else {
                    ((bandIdx.toFloat() / (numBands - 1).coerceAtLeast(1)) * (bandLevelsDb.size - 1))
                        .roundToInt()
                        .coerceIn(0, bandLevelsDb.lastIndex)
                }
                val targetMb = (bandLevelsDb[mappedIdx] * 100f).roundToInt().coerceIn(minMb, maxMb)
                eq.setBandLevel(bandIdx.toShort(), targetMb.toShort())
            }
        }.onFailure { Log.w(TAG, "Failed updating Equalizer: ${it.message}") }
    }

    override fun applyBassBoost(strength: Int) {
        val bb = bassBoost ?: return
        runCatching {
            val safe = strength.coerceIn(0, 1000)
            bb.enabled = safe > 0
            if (bb.strengthSupported) {
                bb.setStrength(safe.toShort())
            }
        }.onFailure { Log.w(TAG, "Failed updating BassBoost: ${it.message}") }
    }

    override fun applyReverb(preset: Int) {
        val rev = presetReverb ?: return
        runCatching {
            val safe = preset.coerceIn(0, 6)
            rev.enabled = safe > 0
            rev.preset = safe.toShort()
        }.onFailure { Log.w(TAG, "Failed updating PresetReverb: ${it.message}") }
    }

    override fun applyLoudness(gainMb: Int, normalized: Boolean) {
        val le = loudnessEnhancer ?: return
        runCatching {
            val effectiveMb = when {
                gainMb > 0 -> gainMb.coerceIn(0, 1500)
                normalized -> 350
                else -> 0
            }
            le.enabled = effectiveMb > 0
            le.setTargetGain(effectiveMb)
        }.onFailure { Log.w(TAG, "Failed updating LoudnessEnhancer: ${it.message}") }
    }

    override fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { presetReverb?.release() }
        runCatching { loudnessEnhancer?.release() }
    }
}

/**
 * Shared Audio DSP controller used across Lyrune, BitChord, Cubic, and LastWave UIs.
 *
 * Responsibilities:
 * - Attaches safely to Media3 [Player] and [audioSessionId] (`Equalizer`, `BassBoost`,
 *   `PresetReverb`, `LoudnessEnhancer`) without crashing on unsupported hardware.
 * - Drives real playback speed & pitch on Media3 [Player].
 * - Runs timed & end-of-current-track Sleep Timer coroutines.
 * - Bridges DSP state cleanly with Lyrune's existing [AudioConfig] PCM processor.
 */
class AudioDspController(
    private val context: Context? = null,
    private val scope: CoroutineScope,
    private val onPausePlayback: () -> Unit = {},
    private val onAudioConfigChanged: ((AudioConfig) -> Unit)? = null,
    private val effectHandleFactory: (Int) -> AudioEffectHandle = ::AndroidAudioEffectHandle,
) {
    private val _state = MutableStateFlow(AudioDspState())
    val state: StateFlow<AudioDspState> = _state.asStateFlow()

    private var attachedPlayer: Player? = null
    private var effectHandle: AudioEffectHandle? = null
    private var sleepTimerJob: Job? = null
    private var baseAudioConfig: AudioConfig = AudioConfig()
    private var suppressConfigCallback = false

    val eqPresets: List<DspEqPreset> = listOf(
        DspEqPreset("Flat", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
        DspEqPreset("Bass Boost", listOf(5.5f, 4.5f, 3.0f, 1.0f, 0f, 0f, 0f, 0.5f, 1.0f, 0.5f)),
        DspEqPreset("Treble Sparkle", listOf(0f, 0f, 0f, 0f, 0.5f, 1.0f, 2.0f, 3.5f, 4.5f, 5.0f)),
        DspEqPreset("Vocal Clarity", listOf(-2.0f, -1.5f, -0.5f, 1.0f, 3.0f, 4.0f, 3.5f, 2.0f, 1.0f, 0f)),
        DspEqPreset("Pop", listOf(-1.0f, 1.5f, 3.0f, 3.5f, 1.5f, -0.5f, -1.0f, 1.0f, 2.5f, 3.0f)),
        DspEqPreset("Rock", listOf(4.0f, 3.0f, 1.5f, -0.5f, -1.5f, 0.5f, 2.5f, 3.5f, 4.0f, 4.5f)),
        DspEqPreset("Electronic", listOf(4.5f, 4.0f, 2.0f, 0f, -1.5f, 1.0f, 2.0f, 3.0f, 4.5f, 4.0f)),
        DspEqPreset("Acoustic", listOf(1.5f, 2.0f, 1.5f, 0.5f, 1.5f, 1.5f, 2.0f, 2.5f, 2.0f, 1.0f)),
        DspEqPreset("Late Night", listOf(2.5f, 2.0f, 1.0f, 0f, -0.5f, -0.5f, 0f, 1.0f, 1.5f, 1.0f)),
        DspEqPreset("Classical", listOf(0f, 0f, 0f, 0f, 0f, 0f, -1.5f, -2.0f, -2.0f, -2.5f)),
    )

    private val playerListener = object : Player.Listener {
        @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            attachSession(audioSessionId)
        }

        override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
            if (_state.value.sleepAfterCurrentTrack &&
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
            ) {
                triggerSleepPause()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (_state.value.sleepAfterCurrentTrack && playbackState == Player.STATE_ENDED) {
                triggerSleepPause()
            }
        }
    }

    init {
        refreshOutputRoute()
    }

    fun attachPlayer(player: Player?, audioSessionId: Int = 0) {
        if (attachedPlayer === player) {
            if (audioSessionId > 0 && audioSessionId != _state.value.audioSessionId) {
                attachSession(audioSessionId)
            }
            return
        }
        attachedPlayer?.let { old ->
            runCatching { old.removeListener(playerListener) }
        }
        attachedPlayer = player
        if (player != null) {
            runCatching { player.addListener(playerListener) }
            applyPlaybackParameters(player, _state.value)
            applySkipSilenceToPlayer(player, _state.value.skipSilenceEnabled)
            if (audioSessionId > 0) {
                attachSession(audioSessionId)
            }
        }
        refreshOutputRoute()
    }

    fun attachSession(audioSessionId: Int) {
        val currentSession = _state.value.audioSessionId
        if (audioSessionId <= 0) {
            if (currentSession != 0) {
                effectHandle?.release()
                effectHandle = null
                _state.update { it.copy(audioSessionId = 0) }
            }
            return
        }
        if (currentSession == audioSessionId && effectHandle != null) {
            applyAllEffectsToHandle(_state.value)
            return
        }
        effectHandle?.release()
        effectHandle = runCatching { effectHandleFactory(audioSessionId) }.getOrNull()
        _state.update { it.copy(audioSessionId = audioSessionId) }
        applyAllEffectsToHandle(_state.value)
        refreshOutputRoute()
    }

    fun setEqEnabled(enabled: Boolean) {
        updateStateAndApply { it.copy(eqEnabled = enabled) }
    }

    fun setBandLevel(index: Int, gainDb: Float) {
        val current = _state.value.bandLevelsDb.toMutableList()
        if (index !in current.indices) return
        current[index] = gainDb.coerceIn(-12f, 12f)
        updateStateAndApply {
            it.copy(
                eqEnabled = true,
                bandLevelsDb = current,
                eqPresetName = "Custom",
            )
        }
    }

    fun setBandLevels(levelsDb: List<Float>, presetName: String = "Custom") {
        val normalized = AudioDspState.normalizedBands(levelsDb)
        updateStateAndApply {
            it.copy(
                eqEnabled = true,
                bandLevelsDb = normalized,
                eqPresetName = presetName,
            )
        }
    }

    fun applyEqPreset(presetName: String) {
        val preset = eqPresets.firstOrNull { it.name.equals(presetName, ignoreCase = true) } ?: return
        val isFlat = preset.name.equals("Flat", ignoreCase = true)
        updateStateAndApply {
            it.copy(
                eqEnabled = !isFlat,
                bandLevelsDb = preset.bandLevelsDb,
                eqPresetName = preset.name,
                tonePadX = 0f,
                tonePadY = 0f,
            )
        }
    }

    /**
     * BitChord-style 11x11 Tone Pad:
     * - [tiltX] (-1..1): dark/warm (-1) to bright/crisp (+1)
     * - [contourY] (-1..1): vocal mid-forward (-1) to V-shape bass/air (+1)
     */
    fun setTonePad(tiltX: Float, contourY: Float) {
        val x = tiltX.coerceIn(-1f, 1f)
        val y = contourY.coerceIn(-1f, 1f)
        val bandCount = if (_state.value.bandLevelsDb.size == 7) 7 else 10
        val bands = List(bandCount) { idx ->
            val normPos = if (bandCount <= 1) 0f else (idx.toFloat() / (bandCount - 1)) * 2f - 1f // -1..1
            val tiltDb = normPos * x * 5.0f
            val midDipOrBoost = (1f - 2f * abs(normPos)) * (-y * 4.0f)
            (tiltDb + midDipOrBoost).coerceIn(-12f, 12f)
        }
        val active = abs(x) > 0.04f || abs(y) > 0.04f
        updateStateAndApply {
            it.copy(
                eqEnabled = active || it.eqEnabled,
                tonePadX = x,
                tonePadY = y,
                bandLevelsDb = bands,
                eqPresetName = if (active) "Tone Pad" else "Flat",
            )
        }
    }

    fun setBassBoost(strength: Int) {
        updateStateAndApply { it.copy(bassBoostStrength = strength.coerceIn(0, 1000)) }
    }

    fun setReverbPreset(preset: Int) {
        updateStateAndApply { it.copy(reverbPreset = preset.coerceIn(0, 6)) }
    }

    fun setLoudness(gainMb: Int, normalized: Boolean = _state.value.loudnessNormalized) {
        updateStateAndApply {
            it.copy(
                loudnessGainMb = gainMb.coerceIn(0, 1500),
                loudnessNormalized = normalized,
            )
        }
    }

    fun setLoudnessNormalized(normalized: Boolean) {
        updateStateAndApply { it.copy(loudnessNormalized = normalized) }
    }

    fun setSpatialEnabled(enabled: Boolean) {
        updateStateAndApply { it.copy(spatialEnabled = enabled) }
    }

    fun setEightDEnabled(enabled: Boolean) {
        updateStateAndApply {
            it.copy(
                eightDEnabled = enabled,
                spatialEnabled = enabled || it.spatialEnabled,
            )
        }
    }

    fun setEightDSpeed(speedHz: Float) {
        updateStateAndApply { it.copy(eightDSpeed = speedHz.coerceIn(0.05f, 0.8f)) }
    }

    fun setEightDDepth(depth: Float) {
        updateStateAndApply { it.copy(eightDDepth = depth.coerceIn(0f, 1f)) }
    }

    fun setEightDRoomWarmth(warmth: Float) {
        updateStateAndApply { it.copy(eightDRoomWarmth = warmth.coerceIn(0f, 1f)) }
    }

    fun setSkipSilenceEnabled(enabled: Boolean) {
        updateStateAndApply { it.copy(skipSilenceEnabled = enabled) }
        attachedPlayer?.let { applySkipSilenceToPlayer(it, enabled) }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        updateStateAndApply { it.copy(crossfadeSeconds = seconds.coerceIn(0, 15)) }
    }

    fun setAutomixEnabled(enabled: Boolean) {
        updateStateAndApply { it.copy(automixEnabled = enabled) }
    }

    fun setSpeed(speed: Float) {
        val safeSpeed = speed.coerceIn(0.25f, 3.0f)
        updateStateAndApply { it.copy(speed = safeSpeed) }
    }

    fun setPitch(pitch: Float) {
        val safePitch = pitch.coerceIn(0.5f, 2.0f)
        updateStateAndApply { it.copy(pitch = safePitch) }
    }

    fun setBalanceLR(balance: Float) {
        updateStateAndApply { it.copy(balanceLR = balance.coerceIn(-1f, 1f)) }
    }

    fun updateState(transform: (AudioDspState) -> AudioDspState) {
        updateStateAndApply(transform)
    }

    fun resetAllDsp() {
        val currentSession = _state.value.audioSessionId
        val route = _state.value.outputRouteLabel
        val sr = _state.value.sampleRateHz
        val depth = _state.value.bitDepth
        val remaining = _state.value.sleepTimerRemainingMs
        val afterTrack = _state.value.sleepAfterCurrentTrack
        updateStateAndApply {
            AudioDspState(
                audioSessionId = currentSession,
                outputRouteLabel = route,
                sampleRateHz = sr,
                bitDepth = depth,
                sleepTimerRemainingMs = remaining,
                sleepAfterCurrentTrack = afterTrack,
            )
        }
    }

    fun startSleepTimer(minutes: Int, afterCurrentTrack: Boolean = false) {
        if (afterCurrentTrack) {
            sleepTimerJob?.cancel()
            sleepTimerJob = null
            _state.update { it.copy(sleepTimerRemainingMs = null, sleepAfterCurrentTrack = true) }
            return
        }
        val durationMs = minutes.coerceAtLeast(0) * 60_000L
        if (durationMs <= 0L) {
            cancelSleepTimer()
            return
        }
        startSleepTimerMs(durationMs)
    }

    fun startSleepTimerMs(durationMs: Long, tickStepMs: Long = 1_000L) {
        sleepTimerJob?.cancel()
        if (durationMs <= 0L) {
            _state.update { it.copy(sleepTimerRemainingMs = null, sleepAfterCurrentTrack = false) }
            return
        }
        val step = tickStepMs.coerceAtLeast(10L)
        _state.update { it.copy(sleepTimerRemainingMs = durationMs, sleepAfterCurrentTrack = false) }
        sleepTimerJob = scope.launch {
            var remaining = durationMs
            while (isActive && remaining > 0L) {
                val wait = minOf(step, remaining)
                delay(wait)
                remaining = (remaining - wait).coerceAtLeast(0L)
                _state.update { it.copy(sleepTimerRemainingMs = remaining.takeIf { ms -> ms > 0L }) }
            }
            if (isActive) {
                triggerSleepPause()
            }
        }
    }

    fun enableSleepAfterCurrentTrack() {
        startSleepTimer(minutes = 0, afterCurrentTrack = true)
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _state.update { it.copy(sleepTimerRemainingMs = null, sleepAfterCurrentTrack = false) }
    }

    private fun triggerSleepPause() {
        sleepTimerJob = null
        _state.update { it.copy(sleepTimerRemainingMs = null, sleepAfterCurrentTrack = false) }
        attachedPlayer?.let { player ->
            runCatching {
                if (player.isPlaying) player.pause()
            }
        }
        onPausePlayback()
    }

    fun refreshOutputRoute() {
        val ctx = context ?: return
        runCatching {
            val audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return@runCatching
            val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            val preferred = outputs.firstOrNull { isExternalOutput(it.type) }
                ?: outputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                ?: outputs.firstOrNull()

            val routeLabel = preferred?.let(::formatOutputLabel) ?: "Phone Speaker"
            val sampleRate = preferred?.sampleRates?.maxOrNull()?.takeIf { it >= 8_000 }
                ?: audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull()?.takeIf { it >= 8_000 }
                ?: 48_000
            val bitDepth = preferred?.encodings?.let(::inferBitDepth) ?: 16

            _state.update {
                it.copy(
                    outputRouteLabel = routeLabel,
                    sampleRateHz = sampleRate,
                    bitDepth = bitDepth,
                )
            }
        }.onFailure {
            Log.w(TAG, "Unable to inspect audio output route: ${it.message}")
        }
    }

    fun syncFromAudioConfig(config: AudioConfig) {
        baseAudioConfig = config
        suppressConfigCallback = true
        try {
            val pitchFactor = config.effectivePitchFactor.coerceIn(0.5f, 2.0f)
            val bassFromDb = ((config.bassDb / 12f).coerceIn(0f, 1f) * 1000f).roundToInt()
            val reverbPresetFromMix = ((config.reverbMix / 0.6f).coerceIn(0f, 1f) * 6f).roundToInt()
            _state.update { current ->
                current.copy(
                    eqEnabled = config.equalizerEnabled,
                    bandLevelsDb = AudioDspState.normalizedBands(config.eqBandsDb),
                    bassBoostStrength = if (current.bassBoostStrength > 0) current.bassBoostStrength else bassFromDb,
                    reverbPreset = if (current.reverbPreset > 0) current.reverbPreset else reverbPresetFromMix,
                    spatialEnabled = config.eightDEnabled || config.soundstageExpansion > 0.05f,
                    eightDEnabled = config.eightDEnabled,
                    eightDSpeed = config.eightDRateHz.coerceIn(0.05f, 0.8f),
                    eightDDepth = config.eightDStrength.coerceIn(0f, 1f),
                    speed = config.speed.coerceIn(0.25f, 3.0f),
                    pitch = pitchFactor,
                    balanceLR = config.balance.coerceIn(-1f, 1f),
                ).coerced()
            }
            applyAllEffectsToHandle(_state.value)
            attachedPlayer?.let { applyPlaybackParameters(it, _state.value) }
        } finally {
            suppressConfigCallback = false
        }
    }

    fun toAudioConfig(base: AudioConfig = baseAudioConfig): AudioConfig {
        val s = _state.value
        val bands10 = if (s.bandLevelsDb.size == 10) {
            s.bandLevelsDb
        } else {
            List(10) { idx ->
                val mapped = ((idx / 9f) * (s.bandLevelsDb.lastIndex.coerceAtLeast(1))).roundToInt()
                    .coerceIn(0, s.bandLevelsDb.lastIndex.coerceAtLeast(0))
                s.bandLevelsDb.getOrElse(mapped) { 0f }
            }
        }
        val pitchSemi = PitchMath.factorToSemitones(s.pitch).coerceIn(-12f, 12f)
        val bassDb = (s.bassBoostStrength / 1000f) * 10f
        val reverbMix = if (s.reverbPreset > 0) ((s.reverbPreset / 6f) * 0.45f).coerceIn(0f, 0.6f) else base.reverbMix
        val mode = if (abs(pitchSemi) > 0.05f) PitchTempoMode.INDEPENDENT else base.mode
        return base.copy(
            dspEnabled = true,
            equalizerEnabled = s.eqEnabled,
            eqBandsDb = bands10,
            bassDb = if (s.bassBoostStrength > 0) bassDb else base.bassDb,
            reverbMix = if (s.reverbPreset > 0) reverbMix else 0f,
            soundstageExpansion = if (s.spatialEnabled) maxOf(base.soundstageExpansion, 0.5f) else 0f,
            eightDEnabled = s.eightDEnabled,
            eightDRateHz = s.eightDSpeed.coerceIn(0.05f, 0.8f),
            eightDStrength = s.eightDDepth.coerceIn(0f, 1f),
            eightDBinauralDepth = if (s.eightDEnabled) maxOf(base.eightDBinauralDepth, s.eightDDepth) else base.eightDBinauralDepth,
            speed = s.speed,
            pitchSemitones = pitchSemi,
            mode = mode,
            balance = s.balanceLR,
        )
    }

    fun buildSignalPathStages(track: Track?, activeConfig: AudioConfig = baseAudioConfig): List<AudioSignalPathStage> {
        val s = _state.value
        val anyDspActive = s.eqEnabled ||
            s.bassBoostStrength > 0 ||
            s.reverbPreset > 0 ||
            s.spatialEnabled ||
            s.loudnessNormalized ||
            s.loudnessGainMb > 0 ||
            abs(s.speed - 1f) > 0.01f ||
            abs(s.pitch - 1f) > 0.01f ||
            abs(s.balanceLR) > 0.01f ||
            s.eightDEnabled ||
            activeConfig.eightDEnabled

        val sourceDetail = if (track == null) {
            "Idle — waiting for track"
        } else {
            val mime = track.mimeType?.substringAfter('/')?.uppercase() ?: "STREAM"
            val location = if (track.uri.startsWith("http")) "Network Stream" else "Local Storage"
            "$mime • $location"
        }

        val dspDetails = buildList {
            if (s.eqEnabled) add("${s.bandLevelsDb.size}-Band EQ (${s.eqPresetName})")
            if (s.bassBoostStrength > 0) add("Bass +${s.bassBoostStrength / 10}%")
            if (s.reverbPreset > 0) add("Reverb #${s.reverbPreset}")
            if (s.eightDEnabled || activeConfig.eightDEnabled) {
                add("8D Binaural (${"%.2f".format(s.eightDSpeed)} Hz)")
            } else if (s.spatialEnabled) {
                add("Spatial")
            }
            if (abs(s.speed - 1f) > 0.01f || abs(s.pitch - 1f) > 0.01f) {
                add("${"%.2f".format(s.speed)}x / ${"%.2f".format(s.pitch)}p")
            }
        }.joinToString(", ").ifBlank { "Bypassed (Bit-Transparent)" }

        val normDetail = when {
            s.loudnessGainMb > 0 -> "Loudness +${s.loudnessGainMb} mB"
            s.loudnessNormalized -> "Normalized (-14 LUFS target)"
            else -> "Unity Gain (0 dB)"
        }

        return listOf(
            AudioSignalPathStage(
                stageName = "Source",
                title = track?.title?.ifBlank { "Audio Source" } ?: "No Source",
                detail = sourceDetail,
                isActive = track != null,
                isLosslessOrDirect = track?.mimeType?.contains("flac", true) == true || track?.mimeType?.contains("wav", true) == true,
            ),
            AudioSignalPathStage(
                stageName = "Decoder",
                title = "Media3 ExoPlayer",
                detail = "${s.sampleRateHz / 1000f} kHz • ${s.bitDepth}-bit PCM",
                isActive = track != null,
                isLosslessOrDirect = true,
            ),
            AudioSignalPathStage(
                stageName = "DSP & EQ",
                title = if (anyDspActive) "Studio DSP Active" else "Direct Pass-Through",
                detail = dspDetails,
                isActive = anyDspActive,
                isLosslessOrDirect = !anyDspActive,
            ),
            AudioSignalPathStage(
                stageName = "Dynamics",
                title = "Volume & Limiter",
                detail = normDetail,
                isActive = s.loudnessNormalized || s.loudnessGainMb > 0 || activeConfig.limiterEnabled,
                isLosslessOrDirect = !s.loudnessNormalized && s.loudnessGainMb == 0,
            ),
            AudioSignalPathStage(
                stageName = "Output",
                title = s.outputRouteLabel,
                detail = "${s.sampleRateHz} Hz • Session #${s.audioSessionId}",
                isActive = true,
                isLosslessOrDirect = true,
            ),
        )
    }

    fun release() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        attachedPlayer?.let { runCatching { it.removeListener(playerListener) } }
        attachedPlayer = null
        effectHandle?.release()
        effectHandle = null
    }

    private fun updateStateAndApply(transform: (AudioDspState) -> AudioDspState) {
        val next = transform(_state.value).coerced()
        _state.value = next
        applyAllEffectsToHandle(next)
        attachedPlayer?.let { applyPlaybackParameters(it, next) }
        if (!suppressConfigCallback) {
            val nextConfig = toAudioConfig(baseAudioConfig)
            baseAudioConfig = nextConfig
            onAudioConfigChanged?.invoke(nextConfig)
        }
    }

    private fun applyAllEffectsToHandle(s: AudioDspState) {
        val handle = effectHandle ?: return
        handle.applyEqualizer(s.eqEnabled, s.bandLevelsDb)
        handle.applyBassBoost(s.bassBoostStrength)
        handle.applyReverb(s.reverbPreset)
        handle.applyLoudness(s.loudnessGainMb, s.loudnessNormalized)
    }

    private fun applyPlaybackParameters(player: Player, s: AudioDspState) {
        runCatching {
            val target = PlaybackParameters(s.speed, s.pitch)
            if (player.playbackParameters != target) {
                player.playbackParameters = target
            }
        }
    }

    private fun applySkipSilenceToPlayer(player: Player, enabled: Boolean) {
        runCatching {
            val method = player.javaClass.getMethod("setSkipSilenceEnabled", Boolean::class.javaPrimitiveType)
            method.invoke(player, enabled)
        }
    }

    private fun isExternalOutput(type: Int): Boolean = when (type) {
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> true
        else -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
    }

    private fun formatOutputLabel(info: AudioDeviceInfo): String {
        val product = info.productName?.toString()?.trim().orEmpty()
        val typeLabel = when (info.type) {
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth"
            AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB DAC"
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired Headphones"
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Phone Speaker"
            else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                (info.type == AudioDeviceInfo.TYPE_BLE_HEADSET || info.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
            ) {
                "LE Audio"
            } else {
                "Audio Output"
            }
        }
        return if (product.isNotBlank() && !product.equals(typeLabel, ignoreCase = true) &&
            info.type != AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
        ) {
            "$typeLabel ($product)"
        } else {
            typeLabel
        }
    }

    private fun inferBitDepth(encodings: IntArray): Int = when {
        encodings.contains(AudioFormat.ENCODING_PCM_FLOAT) -> 32
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && encodings.contains(AudioFormat.ENCODING_PCM_24BIT_PACKED) -> 24
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && encodings.contains(AudioFormat.ENCODING_PCM_32BIT) -> 32
        else -> 16
    }
}
