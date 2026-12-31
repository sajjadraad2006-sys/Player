package dev.auralis.studio.ui.controllers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartPlaybackRecoveryPolicyTest {

    @Test
    fun autoSkipsUpToLimitThenStopsToAvoidInfiniteLoops() {
        val policy = SmartPlaybackRecoveryPolicy(maxConsecutiveAutoSkips = 3)
        assertTrue(policy.shouldAutoSkipOnTerminalError(hasNextTrack = true))
        assertTrue(policy.shouldAutoSkipOnTerminalError(hasNextTrack = true))
        assertTrue(policy.shouldAutoSkipOnTerminalError(hasNextTrack = true))
        assertFalse(policy.shouldAutoSkipOnTerminalError(hasNextTrack = true))
        assertEquals(0, policy.currentSkipCount())

        assertTrue(policy.shouldAutoSkipOnTerminalError(hasNextTrack = true))
        policy.onPlaybackRecovered()
        assertEquals(0, policy.currentSkipCount())
        assertFalse(policy.shouldAutoSkipOnTerminalError(hasNextTrack = false))
    }
}
