package dev.auralis.studio.audio

import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.online.CanonicalRecording
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Immutable
data class DualDeckRuntimeState(
    val deckATitle: String = "",
    val deckAArtist: String = "",
    val deckAArtworkUri: String? = null,
    val deckAPositionMs: Long = 0L,
    val deckADurationMs: Long = 0L,
    val deckAPlaying: Boolean = false,
    val deckBTrack: Track? = null,
    val deckBTitle: String = "",
    val deckBArtist: String = "",
    val deckBArtworkUri: String? = null,
    val deckBPositionMs: Long = 0L,
    val deckBDurationMs: Long = 0L,
    val deckBPlaying: Boolean = false,
    val deckBLoading: Boolean = false,
    val deckBError: String? = null,
    val crossfader: Float = 0f,
    val deckAVolume: Float = 1f,
    val deckBVolume: Float = 1f,
)

/**
 * Manages a real second [ExoPlayer] instance (Deck B) for simultaneous dual-deck mixing
 * alongside the primary player (Deck A), with constant-power crossfading and independent
 * transport controls.
 */
@OptIn(UnstableApi::class)
class DualDeckPlayerController(
    private val context: Context?,
    private val scope: CoroutineScope,
    private val dataSourceFactory: DataSource.Factory? = null,
    private val trackResolver: suspend (CanonicalRecording) -> Track? = { null },
    private val playerFactory: (() -> Player)? = null,
    private val mediaItemFactory: ((Track) -> MediaItem)? = null,
) {
    private val _dualDeckState = MutableStateFlow(DualDeckRuntimeState())
    val dualDeckState: StateFlow<DualDeckRuntimeState> = _dualDeckState.asStateFlow()

    private var deckAPlayer: Player? = null
    private var deckBPlayer: Player? = null
    private var loadJob: Job? = null
    private var tickerJob: Job? = null

    private val deckBListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            updateDeckBTelemetry()
            if (isPlaying) startTicker() else stopTicker()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            updateDeckBTelemetry()
            if (playbackState == Player.STATE_ENDED) {
                stopTicker()
                _dualDeckState.update { it.copy(deckBPlaying = false, deckBPositionMs = 0L) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            stopTicker()
            _dualDeckState.update {
                it.copy(
                    deckBLoading = false,
                    deckBPlaying = false,
                    deckBError = error.localizedMessage ?: "Deck B playback error",
                )
            }
        }
    }

    fun attachDeckAPlayer(player: Player?) {
        deckAPlayer = player
        applyVolumes()
    }

    fun syncDeckASnapshot(
        title: String,
        artist: String,
        artworkUri: String?,
        positionMs: Long,
        durationMs: Long,
        isPlaying: Boolean,
    ) {
        val safePos = positionMs.coerceAtLeast(0L)
        val safeDur = durationMs.coerceAtLeast(0L)
        val current = _dualDeckState.value
        val metadataChanged = current.deckATitle != title ||
            current.deckAArtist != artist ||
            current.deckAArtworkUri != artworkUri ||
            current.deckADurationMs != safeDur ||
            current.deckAPlaying != isPlaying
        if (!metadataChanged && current.deckAPositionMs == safePos) return
        // Avoid pushing 4 Hz position-only updates into all ExperienceRoot collectors while Deck B is unused.
        if (!metadataChanged && current.deckBTrack == null && !current.deckBPlaying) return
        _dualDeckState.update {
            it.copy(
                deckATitle = title,
                deckAArtist = artist,
                deckAArtworkUri = artworkUri,
                deckAPositionMs = safePos,
                deckADurationMs = safeDur,
                deckAPlaying = isPlaying,
            )
        }
    }

    fun loadTrackB(track: Track) {
        loadJob?.cancel()
        if (track.uri.isBlank()) {
            _dualDeckState.update {
                it.copy(deckBLoading = false, deckBError = "Invalid track URI")
            }
            return
        }
        _dualDeckState.update {
            it.copy(
                deckBTrack = track,
                deckBTitle = track.title,
                deckBArtist = track.artist,
                deckBArtworkUri = track.artworkUri,
                deckBPositionMs = 0L,
                deckBDurationMs = track.durationMs.coerceAtLeast(0L),
                deckBPlaying = false,
                deckBLoading = true,
                deckBError = null,
            )
        }
        prepareDeckBPlayer(track)
    }

    fun loadTrackB(unifiedTrack: CanonicalRecording) {
        loadJob?.cancel()
        _dualDeckState.update {
            it.copy(
                deckBTrack = null,
                deckBTitle = unifiedTrack.title,
                deckBArtist = unifiedTrack.artist,
                deckBArtworkUri = unifiedTrack.artworkUrl.takeIf(String::isNotBlank),
                deckBPositionMs = 0L,
                deckBDurationMs = unifiedTrack.durationMs.coerceAtLeast(0L),
                deckBPlaying = false,
                deckBLoading = true,
                deckBError = null,
            )
        }
        loadJob = scope.launch {
            try {
                val resolved = withContext(Dispatchers.IO) {
                    trackResolver(unifiedTrack)
                }
                if (resolved == null || resolved.uri.isBlank()) {
                    _dualDeckState.update {
                        it.copy(
                            deckBLoading = false,
                            deckBError = "Could not resolve stream for Deck B",
                        )
                    }
                    return@launch
                }
                val enriched = if (resolved.customArtworkUri.isNullOrBlank() && unifiedTrack.artworkUrl.isNotBlank()) {
                    resolved.copy(customArtworkUri = unifiedTrack.artworkUrl)
                } else {
                    resolved
                }
                _dualDeckState.update {
                    it.copy(
                        deckBTrack = enriched,
                        deckBTitle = enriched.title.ifBlank { unifiedTrack.title },
                        deckBArtist = enriched.artist.ifBlank { unifiedTrack.artist },
                        deckBArtworkUri = enriched.artworkUri ?: unifiedTrack.artworkUrl.takeIf(String::isNotBlank),
                        deckBDurationMs = enriched.durationMs.coerceAtLeast(unifiedTrack.durationMs),
                    )
                }
                prepareDeckBPlayer(enriched)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _dualDeckState.update {
                    it.copy(
                        deckBLoading = false,
                        deckBError = e.localizedMessage ?: "Failed to load Deck B track",
                    )
                }
            }
        }
    }

    fun playPauseDeckB() {
        val player = deckBPlayer ?: return
        if (player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0L)
        }
        if (player.isPlaying) {
            player.pause()
        } else {
            player.play()
        }
        updateDeckBTelemetry()
    }

    fun seekDeckB(positionMs: Long) {
        val player = deckBPlayer ?: return
        val duration = player.duration.takeIf { it > 0L } ?: _dualDeckState.value.deckBDurationMs
        val target = if (duration > 0L) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
        player.seekTo(target)
        _dualDeckState.update { it.copy(deckBPositionMs = target) }
    }

    fun seekDeckBFraction(fraction: Float) {
        val duration = deckBPlayer?.duration?.takeIf { it > 0L } ?: _dualDeckState.value.deckBDurationMs
        if (duration <= 0L) return
        val target = (fraction.coerceIn(0f, 1f) * duration).toLong()
        seekDeckB(target)
    }

    fun setCrossfader(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        _dualDeckState.update { it.copy(crossfader = clamped) }
        applyVolumes()
    }

    fun setVolumes(deckA: Float, deckB: Float) {
        _dualDeckState.update {
            it.copy(
                deckAVolume = deckA.coerceIn(0f, 1f),
                deckBVolume = deckB.coerceIn(0f, 1f),
            )
        }
        applyVolumes()
    }

    fun stopDeckB() {
        loadJob?.cancel()
        loadJob = null
        stopTicker()
        runCatching {
            deckBPlayer?.stop()
            deckBPlayer?.clearMediaItems()
        }
        _dualDeckState.update {
            it.copy(
                deckBTrack = null,
                deckBTitle = "",
                deckBArtist = "",
                deckBArtworkUri = null,
                deckBPositionMs = 0L,
                deckBDurationMs = 0L,
                deckBPlaying = false,
                deckBLoading = false,
                deckBError = null,
                crossfader = 0f,
            )
        }
        applyVolumes()
    }

    fun release() {
        loadJob?.cancel()
        loadJob = null
        stopTicker()
        runCatching {
            deckBPlayer?.removeListener(deckBListener)
            deckBPlayer?.release()
        }
        deckBPlayer = null
        runCatching {
            deckAPlayer?.volume = 1f
        }
        deckAPlayer = null
    }

    private fun prepareDeckBPlayer(track: Track) {
        val player = getOrCreateDeckBPlayer()
        if (player == null) {
            _dualDeckState.update {
                it.copy(deckBLoading = false, deckBError = "Audio player unavailable")
            }
            return
        }
        val mediaItem = mediaItemFactory?.invoke(track) ?: MediaItem.Builder()
            .setMediaId(track.uri)
            .setUri(track.uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.artist)
                    .setAlbumTitle(track.album)
                    .setArtworkUri(track.artworkUri?.let(Uri::parse))
                    .build(),
            )
            .build()

        runCatching {
            player.repeatMode = Player.REPEAT_MODE_OFF
            player.setMediaItem(mediaItem, 0L)
            player.prepare()
            applyVolumes()
            _dualDeckState.update { it.copy(deckBLoading = false, deckBError = null) }
            updateDeckBTelemetry()
        }.onFailure { err ->
            _dualDeckState.update {
                it.copy(
                    deckBLoading = false,
                    deckBError = err.localizedMessage ?: "Failed to prepare Deck B",
                )
            }
        }
    }

    private fun getOrCreateDeckBPlayer(): Player? {
        deckBPlayer?.let { return it }
        val created = playerFactory?.invoke() ?: context?.let { ctx ->
            val builder = ExoPlayer.Builder(ctx)
                .setLooper(Looper.getMainLooper())
            if (dataSourceFactory != null) {
                builder.setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            }
            builder.build().apply {
                repeatMode = Player.REPEAT_MODE_OFF
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .setUsage(C.USAGE_MEDIA)
                        .build(),
                    /* handleAudioFocus = */ false,
                )
            }
        } ?: return null

        created.repeatMode = Player.REPEAT_MODE_OFF
        created.addListener(deckBListener)
        deckBPlayer = created
        return created
    }

    private fun applyVolumes() {
        val s = _dualDeckState.value
        val (gainA, gainB) = computeCrossfadeGains(s.crossfader, s.deckAVolume, s.deckBVolume)
        runCatching { deckAPlayer?.volume = gainA }
        runCatching { deckBPlayer?.volume = gainB }
    }

    private fun updateDeckBTelemetry() {
        val player = deckBPlayer ?: return
        val pos = runCatching { player.currentPosition }.getOrDefault(0L).coerceAtLeast(0L)
        val dur = runCatching { player.duration }.getOrDefault(C.TIME_UNSET)
        val playing = runCatching { player.isPlaying }.getOrDefault(false)
        _dualDeckState.update { current ->
            current.copy(
                deckBPositionMs = pos,
                deckBDurationMs = if (dur > 0L) dur else current.deckBDurationMs,
                deckBPlaying = playing,
            )
        }
    }

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (isActive) {
                updateDeckBTelemetry()
                delay(200L)
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    companion object {
        /**
         * Constant-power crossfade law:
         * `crossfader = 0f` -> 100% Deck A, 0% Deck B
         * `crossfader = 0.5f` -> ~70.7% Deck A, ~70.7% Deck B (sum of squares = 1.0)
         * `crossfader = 1f` -> 0% Deck A, 100% Deck B
         */
        fun computeCrossfadeGains(
            crossfader: Float,
            deckAVolume: Float = 1f,
            deckBVolume: Float = 1f,
        ): Pair<Float, Float> {
            val x = crossfader.coerceIn(0f, 1f)
            val angle = x * (PI / 2.0)
            val gainA = (cos(angle).toFloat() * deckAVolume.coerceIn(0f, 1f)).coerceIn(0f, 1f)
            val gainB = (sin(angle).toFloat() * deckBVolume.coerceIn(0f, 1f)).coerceIn(0f, 1f)
            return gainA to gainB
        }
    }
}
