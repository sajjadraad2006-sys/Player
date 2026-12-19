package dev.auralis.studio.audio.dsp

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.UnhandledAudioFormatException
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import dev.auralis.studio.core.model.AudioConfig
import dev.auralis.studio.core.model.ChannelMode
import dev.auralis.studio.core.model.OrbitDirection
import dev.auralis.studio.core.model.OrbitMath
import dev.auralis.studio.audio.visualizer.PcmAudioTap
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Low-allocation PCM processing for tone, stereo, spatial and dynamics effects.
 * Order:
 * Preamp → Graphic EQ → Stereo matrix → 8D orbit → Reverb → Safe limiter.
 */
@UnstableApi
class StudioAudioProcessor(
    private val pcmTap: PcmAudioTap = PcmAudioTap(),
) : BaseAudioProcessor() {
    private val requestedConfig = AtomicReference(AudioConfig())
    private val requestedRoomWarmth = AtomicReference(0.35f)
    private var activeConfig = AudioConfig()
    private var sampleRate = 44_100
    private var channelCount = 2
    private var phase = 0.0
    private var smoothedPan = 0f
    private val bassAnchorL = Biquad()
    private val bassAnchorR = Biquad()
    private val bassAnchorHpL = Biquad()
    private val bassAnchorHpR = Biquad()
    private val headShadowFilterL = Biquad()
    private val headShadowFilterR = Biquad()
    private var erDampL = 0f
    private var erDampR = 0f
    private var itdBufferL = FloatArray(256)
    private var itdBufferR = FloatArray(256)
    private var itdIndex = 0
    private var erBufferL = FloatArray(1024)
    private var erBufferR = FloatArray(1024)
    private var erIndex = 0
    private val haasBufferL = FloatArray(64)
    private val haasBufferR = FloatArray(64)
    private var haasIndex = 0
    private val exciterFilterL = Biquad()
    private val exciterFilterR = Biquad()
    private var smoothedWet = 0f
    private var leftFilters = emptyList<Biquad>()
    private var rightFilters = emptyList<Biquad>()
    private var filterSignature = 0
    private var leftDelay = FloatArray(1)
    private var rightDelay = FloatArray(1)
    private var delayIndex = 0

    fun update(config: AudioConfig) {
        requestedConfig.set(config)
    }

    fun updateEightDRoomWarmth(warmth: Float) {
        requestedRoomWarmth.set(warmth.coerceIn(0f, 1f))
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw UnhandledAudioFormatException(inputAudioFormat)
        }
        sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8_000)
        channelCount = inputAudioFormat.channelCount
        pcmTap.configure(sampleRate)
        bassAnchorL.setLowPass(sampleRate, 110f, 0.7071f)
        bassAnchorR.setLowPass(sampleRate, 110f, 0.7071f)
        bassAnchorHpL.setHighPass(sampleRate, 110f, 0.7071f)
        bassAnchorHpR.setHighPass(sampleRate, 110f, 0.7071f)
        headShadowFilterL.setLowPass(sampleRate, 2600f, 0.7071f)
        headShadowFilterR.setLowPass(sampleRate, 2600f, 0.7071f)
        exciterFilterL.setHighPass(sampleRate, 4800f, 0.7071f)
        exciterFilterR.setHighPass(sampleRate, 4800f, 0.7071f)
        rebuildDelays()
        rebuildFilters(requestedConfig.get(), force = true)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val bytes = inputBuffer.remaining()
        if (bytes == 0) return
        val output = replaceOutputBuffer(bytes).order(ByteOrder.nativeOrder())
        inputBuffer.order(ByteOrder.nativeOrder())
        val config = requestedConfig.get()
        activeConfig = config
        rebuildFilters(config)

        val tapActive = pcmTap.active
        if (!config.dspEnabled) {
            if (tapActive) {
                val savedPos = inputBuffer.position()
                val savedLimit = inputBuffer.limit()
                tapBypass(inputBuffer)
                inputBuffer.position(savedPos)
                inputBuffer.limit(savedLimit)
            }
            output.put(inputBuffer)
            output.flip()
            return
        }

        val frameBytes = channelCount * 2
        val preampGain = 10f.pow(config.preampDb / 20f)
        val eqActive = config.equalizerEnabled || config.bassDb != 0f || config.trebleDb != 0f
        val lFilters = leftFilters
        val rFilters = rightFilters
        val analogActive = config.analogWarmth > 0.001f
        val analogWarmth = config.analogWarmth
        val analogDrive = if (analogActive) 1f + analogWarmth * 0.70f else 1f
        val exciterAmt = config.clarityExciter.coerceIn(0f, 1f)
        val exciterActive = exciterAmt > 0.001f
        val haasWidth = config.soundstageExpansion.coerceIn(0f, 1f)
        val haasActive = haasWidth > 0.001f && channelCount > 1
        val balanceLeft = if (config.balance > 0f) 1f - config.balance else 1f
        val balanceRight = if (config.balance < 0f) 1f + config.balance else 1f
        val eightDActive = config.eightDEnabled && channelCount > 1 && config.eightDStrength > 0.0001f
        val eightDDepth = if (eightDActive) config.eightDStrength.coerceIn(0f, 1f) else 0f
        val binauralDepth = if (eightDActive) config.eightDBinauralDepth.coerceIn(0f, 1f) * eightDDepth else 0f
        val panAlpha = if (eightDActive) {
            (1.0 - kotlin.math.exp(-2.0 * PI * 18.0 / sampleRate.coerceAtLeast(8_000))).toFloat()
        } else 0f
        val maxItdSamples = if (eightDActive) (0.00035f + 0.00030f * binauralDepth) * sampleRate else 0f
        val roomWarmth = if (eightDActive) requestedRoomWarmth.get().coerceIn(0f, 1f) * eightDDepth else 0f
        val tapOffsetL = if (eightDActive && erBufferL.size > 1) (sampleRate * 0.011f).toInt().coerceIn(1, erBufferL.size - 1) else 1
        val tapOffsetR = if (eightDActive && erBufferR.size > 1) (sampleRate * 0.017f).toInt().coerceIn(1, erBufferR.size - 1) else 1
        val isSpherical3D = config.eightDMode == dev.auralis.studio.core.model.EightDMode.SPHERICAL_3D
        val limiterActive = config.limiterEnabled || config.eightDEnabled
        val extraChannels = (channelCount - 2).coerceAtLeast(0)

        while (inputBuffer.remaining() >= frameBytes) {
            var left = inputBuffer.short / 32768f
            var right = if (channelCount > 1) inputBuffer.short / 32768f else left

            left *= preampGain
            right *= preampGain

            // Equalizer
            if (eqActive) {
                for (i in lFilters.indices) left = lFilters[i].process(left)
                for (i in rFilters.indices) right = rFilters[i].process(right)
            }

            // Analog Tube Warmth (even-order soft saturation for analog punch)
            if (analogActive) {
                val xL = (left * analogDrive).coerceIn(-2.2f, 2.2f)
                val xR = (right * analogDrive).coerceIn(-2.2f, 2.2f)
                left = (xL - (xL * xL * xL * 0.14f) + (xL * kotlin.math.abs(xL) * 0.08f * analogWarmth)) / analogDrive
                right = (xR - (xR * xR * xR * 0.14f) + (xR * kotlin.math.abs(xR) * 0.08f * analogWarmth)) / analogDrive
            }

            // Vocal Clarity & Air Exciter (harmonic sparkle in 4.8kHz+ band)
            if (exciterActive) {
                val highL = exciterFilterL.process(left)
                val highR = exciterFilterR.process(right)
                left += (highL * kotlin.math.abs(highL)) * 0.38f * exciterAmt
                right += (highR * kotlin.math.abs(highR)) * 0.38f * exciterAmt
            }

            val channelPair = applyChannelMode(left, right, config.channelMode)
            left = channelPair.first
            right = channelPair.second

            // Stereo Width
            val mid = (left + right) * 0.5f
            val side = (left - right) * 0.5f * config.stereoWidth
            left = mid + side
            right = mid - side

            // Concert Soundstage Expansion (Haas psychoacoustic decorrelation)
            if (haasActive) {
                haasBufferL[haasIndex] = left
                haasBufferR[haasIndex] = right
                val delayedIdx = (haasIndex - 28 + 64) % 64
                val delayedR = haasBufferR[delayedIdx]
                val delayedL = haasBufferL[delayedIdx]
                left += (left - delayedR) * 0.25f * haasWidth
                right += (right - delayedL) * 0.25f * haasWidth
                haasIndex = (haasIndex + 1) % 64
            }

            // Balance
            left *= balanceLeft
            right *= balanceRight

            // 8D Binaural Spatial Audio
            if (eightDActive) {
                phase = OrbitMath.advance(phase, config.eightDRateHz, sampleRate)
                val targetPan = OrbitMath.pan(phase, config.orbitDirection) * eightDDepth
                smoothedPan += (targetPan - smoothedPan) * panAlpha

                // 1. Low-frequency mono-anchor (<110Hz) via complementary 2nd-order Butterworth crossover
                // (LP - HP sums to exact all-pass unity magnitude across all frequencies)
                val bassL = bassAnchorL.process(left)
                val bassR = bassAnchorR.process(right)
                val monoBass = (bassL + bassR) * 0.5f
                val highL = -bassAnchorHpL.process(left)
                val highR = -bassAnchorHpR.process(right)

                // 2. Smooth sin/cos constant-power panning on spatial band (>110Hz)
                val pan = smoothedPan.coerceIn(-1f, 1f)
                val theta = (pan + 1f) * (PI.toFloat() * 0.25f)
                val panGainL = cos(theta) * 1.4142135f
                val panGainR = sin(theta) * 1.4142135f
                var spatialL = highL * panGainL
                var spatialR = highR * panGainR

                // Optional rear pinna damping in SPHERICAL_3D mode
                if (isSpherical3D) {
                    val frontBack = OrbitMath.frontBack(phase) * eightDDepth
                    if (frontBack < -0.05f) {
                        val pinnaDamp = (1f + frontBack * 0.24f).coerceIn(0.76f, 1f)
                        spatialL *= pinnaDamp
                        spatialR *= pinnaDamp
                    }
                }

                // 3. Interaural Time Difference (Haas micro-delay ~0.35-0.65ms scaled by azimuth)
                itdBufferL[itdIndex] = spatialL
                itdBufferR[itdIndex] = spatialR
                val delaySamplesL = pan.coerceAtLeast(0f) * maxItdSamples
                val delaySamplesR = (-pan).coerceAtLeast(0f) * maxItdSamples
                val delayedL = readInterpolated(itdBufferL, itdIndex, delaySamplesL)
                val delayedR = readInterpolated(itdBufferR, itdIndex, delaySamplesR)
                itdIndex = (itdIndex + 1) % itdBufferL.size

                // 4. Far-ear head-shadow high-frequency roll-off (continuous filter state)
                val shadowedL = headShadowFilterL.process(delayedL)
                val shadowedR = headShadowFilterR.process(delayedR)
                val shadowAmtL = (pan.coerceAtLeast(0f) * 0.45f * binauralDepth).coerceIn(0f, 0.65f)
                val shadowAmtR = ((-pan).coerceAtLeast(0f) * 0.45f * binauralDepth).coerceIn(0f, 0.65f)
                spatialL = delayedL * (1f - shadowAmtL) + shadowedL * shadowAmtL
                spatialR = delayedR * (1f - shadowAmtR) + shadowedR * shadowAmtR

                // 5. Gentle early-reflection room warmth
                erBufferL[erIndex] = spatialL
                erBufferR[erIndex] = spatialR
                if (roomWarmth > 0.001f && erBufferL.size > 1) {
                    val rawErL = erBufferR[(erIndex - tapOffsetL + erBufferR.size) % erBufferR.size]
                    val rawErR = erBufferL[(erIndex - tapOffsetR + erBufferL.size) % erBufferL.size]
                    erDampL += (rawErL - erDampL) * 0.35f
                    erDampR += (rawErR - erDampR) * 0.35f
                    spatialL += erDampL * 0.14f * roomWarmth
                    spatialR += erDampR * 0.14f * roomWarmth
                }
                erIndex = (erIndex + 1) % erBufferL.size

                // Recombine spatialized band with centered mono bass anchor
                left = spatialL + monoBass
                right = spatialR + monoBass
            } else {
                // Strength 0 is an actual bypass, including removal of residual pan.
                smoothedPan = 0f
            }

            // Reverb
            smoothedWet += (config.reverbMix - smoothedWet) * 0.0008f
            if (smoothedWet > 0.0001f) {
                val delayedLeft = leftDelay[delayIndex]
                val delayedRight = rightDelay[delayIndex]
                leftDelay[delayIndex] = (left + delayedRight * 0.52f).coerceIn(-1.2f, 1.2f)
                rightDelay[delayIndex] = (right + delayedLeft * 0.49f).coerceIn(-1.2f, 1.2f)
                left = left * (1f - smoothedWet) + delayedLeft * smoothedWet
                right = right * (1f - smoothedWet) + delayedRight * smoothedWet
                delayIndex = (delayIndex + 1) % leftDelay.size
            }

            // Limiter (always protect 8D output against clipping even if limiterEnabled is false)
            if (limiterActive) {
                left = softLimit(left)
                right = softLimit(right)
            }

            output.putShort((left.coerceIn(-1f, 1f) * 32767f).toInt().toShort())
            if (channelCount > 1) output.putShort((right.coerceIn(-1f, 1f) * 32767f).toInt().toShort())
            repeat(extraChannels) { output.putShort(inputBuffer.short) }

            if (tapActive) {
                pcmTap.write((left + right) * 0.5f)
            }
        }
        output.flip()
    }

    private fun tapBypass(buf: ByteBuffer) {
        val frameBytes = channelCount * 2
        val readBuf = buf.duplicate().order(ByteOrder.nativeOrder())
        while (readBuf.remaining() >= frameBytes) {
            val left = readBuf.short / 32768f
            val right = if (channelCount > 1) readBuf.short / 32768f else left
            repeat((channelCount - 2).coerceAtLeast(0)) { readBuf.short }
            pcmTap.write((left + right) * 0.5f)
        }
    }

    override fun onFlush() {
        phase = 0.0
        smoothedPan = 0f
        erDampL = 0f
        erDampR = 0f
        itdBufferL.fill(0f)
        itdBufferR.fill(0f)
        itdIndex = 0
        erBufferL.fill(0f)
        erBufferR.fill(0f)
        erIndex = 0
        smoothedWet = 0f
        bassAnchorL.reset()
        bassAnchorR.reset()
        bassAnchorHpL.reset()
        bassAnchorHpR.reset()
        headShadowFilterL.reset()
        headShadowFilterR.reset()
        leftFilters.forEach(Biquad::reset)
        rightFilters.forEach(Biquad::reset)
        leftDelay.fill(0f)
        rightDelay.fill(0f)
        delayIndex = 0
    }

    override fun onReset() {
        leftFilters = emptyList()
        rightFilters = emptyList()
        leftDelay = FloatArray(1)
        rightDelay = FloatArray(1)
        itdBufferL.fill(0f)
        itdBufferR.fill(0f)
        itdIndex = 0
        erBufferL.fill(0f)
        erBufferR.fill(0f)
        erIndex = 0
        erDampL = 0f
        erDampR = 0f
        bassAnchorL.reset()
        bassAnchorR.reset()
        bassAnchorHpL.reset()
        bassAnchorHpR.reset()
        headShadowFilterL.reset()
        headShadowFilterR.reset()
        pcmTap.clear()
    }

    private fun rebuildFilters(config: AudioConfig, force: Boolean = false) {
        val signature = 31 * config.eqBandsDb.hashCode() + 17 * config.bassDb.hashCode() + config.trebleDb.hashCode() + sampleRate
        if (!force && signature == filterSignature) return
        filterSignature = signature
        val frequencies = listOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
        val gains = config.eqBandsDb.toMutableList()
        gains[1] = (gains[1] + config.bassDb).coerceIn(-18f, 18f)
        gains[8] = (gains[8] + config.trebleDb).coerceIn(-18f, 18f)
        leftFilters  = frequencies.mapIndexed { index, frequency -> Biquad().apply { setPeaking(sampleRate, frequency, gains[index], 1.15f) } }
        rightFilters = frequencies.mapIndexed { index, frequency -> Biquad().apply { setPeaking(sampleRate, frequency, gains[index], 1.15f) } }
    }

    private fun rebuildDelays() {
        val delayFrames = (sampleRate * 0.043f).toInt().coerceAtLeast(1)
        leftDelay  = FloatArray(delayFrames)
        rightDelay = FloatArray(delayFrames)
        delayIndex = 0

        val itdFrames = (sampleRate * 0.005f).toInt().coerceAtLeast(256)
        itdBufferL = FloatArray(itdFrames)
        itdBufferR = FloatArray(itdFrames)
        itdIndex = 0

        val erFrames = (sampleRate * 0.030f).toInt().coerceAtLeast(256)
        erBufferL = FloatArray(erFrames)
        erBufferR = FloatArray(erFrames)
        erIndex = 0
    }

    private fun readInterpolated(buffer: FloatArray, writeIndex: Int, delaySamples: Float): Float {
        val size = buffer.size
        if (size <= 1) return buffer.getOrElse(0) { 0f }
        val clampedDelay = delaySamples.coerceIn(0f, (size - 2).toFloat())
        val intDelay = clampedDelay.toInt()
        val frac = clampedDelay - intDelay
        val idx0 = (writeIndex - intDelay + size) % size
        val idx1 = (idx0 - 1 + size) % size
        return buffer[idx0] * (1f - frac) + buffer[idx1] * frac
    }

    private fun applyChannelMode(left: Float, right: Float, mode: ChannelMode): Pair<Float, Float> = when (mode) {
        ChannelMode.STEREO -> left to right
        ChannelMode.MONO   -> ((left + right) * 0.5f).let { it to it }
        ChannelMode.LEFT   -> left to left
        ChannelMode.RIGHT  -> right to right
        ChannelMode.SWAP   -> right to left
    }

    private fun softLimit(value: Float): Float {
        val ceiling = 0.88f
        val threshold = 0.72f
        val absolute = abs(value)
        if (absolute <= threshold) return value
        val excess = absolute - threshold
        val headroom = ceiling - threshold
        val compressed = threshold + headroom * (excess / (excess + headroom))
        return if (value < 0f) -compressed else compressed
    }
}
