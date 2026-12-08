package dev.auralis.studio.audio

import dev.auralis.studio.core.model.AudioConfig
import dev.auralis.studio.core.model.Track
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AudioDspControllerTest {

    private class FakeEffectHandle : AudioEffectHandle {
        var eqEnabled = false
        var bands: List<Float> = emptyList()
        var bassStrength = 0
        var reverbPreset = 0
        var loudnessMb = 0
        var loudnessNormalized = false
        var released = false

        override fun applyEqualizer(enabled: Boolean, bandLevelsDb: List<Float>) {
            eqEnabled = enabled
            bands = bandLevelsDb
        }

        override fun applyBassBoost(strength: Int) {
            bassStrength = strength
        }

        override fun applyReverb(preset: Int) {
            reverbPreset = preset
        }

        override fun applyLoudness(gainMb: Int, normalized: Boolean) {
            loudnessMb = gainMb
            loudnessNormalized = normalized
        }

        override fun release() {
            released = true
        }
    }

    @Test
    fun attachSession_doesNotCrashWhenHardwareEffectsThrow() = runTest {
        val controller = AudioDspController(
            context = null,
            scope = this,
            effectHandleFactory = { throw UnsupportedOperationException("No hardware DSP") },
        )

        controller.attachSession(42)
        controller.setEqEnabled(true)
        controller.setBassBoost(650)
        controller.setReverbPreset(3)
        controller.setLoudness(400, normalized = true)

        val state = controller.state.value
        assertEquals(42, state.audioSessionId)
        assertTrue(state.eqEnabled)
        assertEquals(650, state.bassBoostStrength)
        assertEquals(3, state.reverbPreset)
        assertEquals(400, state.loudnessGainMb)
        assertTrue(state.loudnessNormalized)
    }

    @Test
    fun dspControls_driveEffectHandleAndTonePadAndBridgeAudioConfig() = runTest {
        val fakeHandle = FakeEffectHandle()
        val emittedConfigs = mutableListOf<AudioConfig>()
        val controller = AudioDspController(
            context = null,
            scope = this,
            onAudioConfigChanged = { emittedConfigs.add(it) },
            effectHandleFactory = { fakeHandle },
        )

        controller.attachSession(101)
        controller.applyEqPreset("Bass Boost")
        assertTrue(controller.state.value.eqEnabled)
        assertTrue(fakeHandle.eqEnabled)
        assertEquals("Bass Boost", controller.state.value.eqPresetName)

        // Tone Pad tilt & contour updates bands and sets Tone Pad preset name
        controller.setTonePad(tiltX = 0.8f, contourY = 0.5f)
        assertEquals("Tone Pad", controller.state.value.eqPresetName)
        assertTrue(controller.state.value.bandLevelsDb.last() > controller.state.value.bandLevelsDb.first())

        controller.setSpeed(1.35f)
        controller.setPitch(0.85f)
        controller.setBalanceLR(0.4f)
        controller.setCrossfadeSeconds(8)
        controller.setAutomixEnabled(true)
        controller.setSpatialEnabled(true)
        controller.setEightDEnabled(true)
        controller.setEightDSpeed(0.45f)
        controller.setEightDDepth(0.85f)
        controller.setEightDRoomWarmth(0.60f)

        val state = controller.state.value
        assertEquals(1.35f, state.speed, 0.001f)
        assertEquals(0.85f, state.pitch, 0.001f)
        assertEquals(0.4f, state.balanceLR, 0.001f)
        assertEquals(8, state.crossfadeSeconds)
        assertTrue(state.automixEnabled)
        assertTrue(state.spatialEnabled)
        assertTrue(state.eightDEnabled)
        assertEquals(0.45f, state.eightDSpeed, 0.001f)
        assertEquals(0.85f, state.eightDDepth, 0.001f)
        assertEquals(0.60f, state.eightDRoomWarmth, 0.001f)

        val bridged = controller.toAudioConfig()
        assertEquals(1.35f, bridged.speed, 0.001f)
        assertEquals(0.4f, bridged.balance, 0.001f)
        assertTrue(bridged.equalizerEnabled)
        assertTrue(bridged.eightDEnabled)
        assertEquals(0.45f, bridged.eightDRateHz, 0.001f)
        assertEquals(0.85f, bridged.eightDStrength, 0.001f)
        assertTrue(emittedConfigs.isNotEmpty())

        val stages = controller.buildSignalPathStages(
            Track(id = 1L, uri = "content://media/1", title = "Test", artist = "Artist", mimeType = "audio/flac"),
            bridged,
        )
        assertEquals(5, stages.size)
        assertEquals("Source", stages[0].stageName)
        assertEquals("Output", stages[4].stageName)

        controller.release()
        assertTrue(fakeHandle.released)
    }

    @Test
    fun sleepTimer_countsDownAndTriggersPauseOrCancelsCleanly() = runTest {
        var pausedCount = 0
        val controller = AudioDspController(
            context = null,
            scope = this,
            onPausePlayback = { pausedCount++ },
            effectHandleFactory = { FakeEffectHandle() },
        )

        controller.startSleepTimerMs(durationMs = 3_000L, tickStepMs = 1_000L)
        assertEquals(3_000L, controller.state.value.sleepTimerRemainingMs)

        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(2_000L, controller.state.value.sleepTimerRemainingMs)
        assertEquals(0, pausedCount)

        advanceTimeBy(2_000L)
        runCurrent()
        assertNull(controller.state.value.sleepTimerRemainingMs)
        assertEquals(1, pausedCount)

        // Start & cancel before expiry
        controller.startSleepTimerMs(durationMs = 5_000L, tickStepMs = 1_000L)
        advanceTimeBy(1_000L)
        runCurrent()
        controller.cancelSleepTimer()
        assertNull(controller.state.value.sleepTimerRemainingMs)
        advanceTimeBy(5_000L)
        runCurrent()
        assertEquals(1, pausedCount)

        // End of track mode
        controller.enableSleepAfterCurrentTrack()
        assertTrue(controller.state.value.sleepAfterCurrentTrack)
        assertNull(controller.state.value.sleepTimerRemainingMs)
        controller.cancelSleepTimer()
        assertFalse(controller.state.value.sleepAfterCurrentTrack)
    }
}
