package dev.auralis.studio.audio.dsp

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import dev.auralis.studio.core.model.AudioConfig
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class StudioAudioProcessorTest {
    @Test
    fun bypassReturnsPcmUnchanged() {
        val processor = configuredProcessor(AudioConfig(dspEnabled = false))
        val samples = shortArrayOf(0, 1_000, -1_000, 20_000, -20_000, 32_000, -32_000, 0)
        val output = process(processor, samples)
        assertArrayEquals(samples, output)
    }

    @Test
    fun limiterContainsAggressivelyAmplifiedSignal() {
        val processor = configuredProcessor(AudioConfig(preampDb = 6f, bassDb = 12f, trebleDb = 12f, limiterEnabled = true))
        val samples = ShortArray(4_096) { if (it % 2 == 0) 30_000 else -30_000 }
        val output = process(processor, samples)
        val peak = output.maxOf { kotlin.math.abs(it.toInt()) }
        assertTrue("Limiter peak was $peak", peak <= 32_113)
    }

    @Test
    fun enabledDspChangesActualPcmWhileBypassDoesNot() {
        val samples = ShortArray(4_096) { if (it % 2 == 0) 4_000 else -4_000 }
        val bypass = process(configuredProcessor(AudioConfig(dspEnabled = false)), samples)
        val boosted = process(configuredProcessor(AudioConfig(dspEnabled = true, preampDb = 6f)), samples)
        assertArrayEquals(samples, bypass)
        assertFalse("DSP output unexpectedly matched bypass", boosted.contentEquals(bypass))
    }

    @Test
    fun eightDStrengthZeroIsRealBypassAndHighStrengthMovesPcm() {
        val samples = ShortArray(48_000 * 2) { 5_000 }
        val noSpatial = process(configuredProcessor(AudioConfig(eightDEnabled = false, limiterEnabled = false)), samples)
        val zeroStrength = process(configuredProcessor(AudioConfig(eightDEnabled = true, eightDStrength = 0f, limiterEnabled = false)), samples)
        val spatial = process(configuredProcessor(AudioConfig(eightDEnabled = true, eightDStrength = 1f, eightDRateHz = 0.5f, limiterEnabled = false)), samples)
        assertArrayEquals(noSpatial, zeroStrength)
        assertFalse("8D output unexpectedly matched dry PCM", spatial.contentEquals(noSpatial))
    }

    @Test
    fun eightDNeverClipsOnFullScaleSignal() {
        val processor = configuredProcessor(
            AudioConfig(
                eightDEnabled = true,
                eightDStrength = 1f,
                eightDRateHz = 0.5f,
                eightDBinauralDepth = 1f,
                limiterEnabled = false,
            ),
        ).apply { updateEightDRoomWarmth(1f) }

        val sr = 48_000
        val frames = sr * 2
        val samples = ShortArray(frames * 2)
        for (i in 0 until frames) {
            val v = (kotlin.math.sin(2.0 * Math.PI * 1000.0 * i / sr) * 32_000.0).toInt().toShort()
            samples[i * 2] = v
            samples[i * 2 + 1] = v
        }
        val output = process(processor, samples)
        val peak = output.maxOf { kotlin.math.abs(it.toInt()) }
        val ceilingPcm = (0.88f * 32_767f).toInt() + 4
        assertTrue("8D output clipped or exceeded 0.88f ceiling: peak=$peak", peak <= ceilingPcm)
    }

    @Test
    fun eightDMonoBassAnchorKeepsSubBassCentered() {
        val processor = configuredProcessor(
            AudioConfig(
                eightDEnabled = true,
                eightDStrength = 1f,
                eightDRateHz = 0.5f,
                eightDBinauralDepth = 1f,
                limiterEnabled = true,
            ),
        ).apply { updateEightDRoomWarmth(0f) }

        val sr = 48_000
        val frames = sr * 2
        val subBass = ShortArray(frames * 2)
        for (i in 0 until frames) {
            val v = (kotlin.math.sin(2.0 * Math.PI * 60.0 * i / sr) * 16_000.0).toInt().toShort()
            subBass[i * 2] = v
            subBass[i * 2 + 1] = v
        }
        val out = process(processor, subBass)

        // Check second half (after filter & LFO settle): L and R should remain tightly centered
        var diffEnergy = 0.0
        var totalEnergy = 0.0
        for (i in frames / 2 until frames) {
            val l = out[i * 2].toDouble()
            val r = out[i * 2 + 1].toDouble()
            diffEnergy += (l - r) * (l - r)
            totalEnergy += l * l + r * r
        }
        val ratio = diffEnergy / totalEnergy.coerceAtLeast(1.0)
        assertTrue("Sub-bass (<110Hz) should remain mono-anchored, diff/total ratio=$ratio", ratio < 0.05)
    }

    @Test
    fun eightDStereoItdSeparationAndConstantPower() {
        val processor = configuredProcessor(
            AudioConfig(
                eightDEnabled = true,
                eightDStrength = 1f,
                eightDRateHz = 0.5f,
                eightDBinauralDepth = 1f,
                limiterEnabled = true,
            ),
        ).apply { updateEightDRoomWarmth(0f) }

        val sr = 48_000
        val frames = sr * 2
        val samples = ShortArray(frames * 2)
        for (i in 0 until frames) {
            val v = (kotlin.math.sin(2.0 * Math.PI * 1000.0 * i / sr) * 12_000.0).toInt().toShort()
            samples[i * 2] = v
            samples[i * 2 + 1] = v
        }
        val out = process(processor, samples)

        // Measure L vs R energy in quarter-second windows across 1 full 2-second orbit (0.5Hz)
        val window = sr / 4
        var sawLeftDominant = false
        var sawRightDominant = false
        val windowPowers = mutableListOf<Double>()
        for (w in 1 until 8) {
            var sumL = 0.0
            var sumR = 0.0
            val start = w * window
            for (i in start until start + window) {
                val l = out[i * 2].toDouble()
                val r = out[i * 2 + 1].toDouble()
                sumL += l * l
                sumR += r * r
            }
            if (sumL > sumR * 1.5) sawLeftDominant = true
            if (sumR > sumL * 1.5) sawRightDominant = true
            windowPowers += (sumL + sumR) / window
        }
        assertTrue("Expected left-dominant phase during 8D orbit", sawLeftDominant)
        assertTrue("Expected right-dominant phase during 8D orbit", sawRightDominant)
        val minPower = windowPowers.minOrNull() ?: 0.0
        val maxPower = windowPowers.maxOrNull() ?: 1.0
        assertTrue("Constant-power orbit varied too widely: min=$minPower max=$maxPower", minPower / maxPower > 0.55)
    }

    private fun configuredProcessor(config: AudioConfig): StudioAudioProcessor = StudioAudioProcessor().apply {
        update(config)
        configure(AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        flush()
    }

    private fun process(processor: StudioAudioProcessor, samples: ShortArray): ShortArray {
        val input = ByteBuffer.allocateDirect(samples.size * 2).order(ByteOrder.nativeOrder())
        samples.forEach(input::putShort)
        input.flip()
        processor.queueInput(input)
        val output = processor.output.order(ByteOrder.nativeOrder())
        return ShortArray(output.remaining() / 2) { output.short }
    }
}
