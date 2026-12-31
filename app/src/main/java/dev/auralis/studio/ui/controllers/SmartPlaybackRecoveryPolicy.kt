package dev.auralis.studio.ui.controllers

/**
 * Prevents infinite error loops when multiple consecutive online streams are unreachable
 * while still allowing seamless auto-skip over a single broken/geo-blocked track.
 */
class SmartPlaybackRecoveryPolicy(
    private val maxConsecutiveAutoSkips: Int = 3,
) {
    private var consecutiveAutoSkips = 0

    fun onPlaybackRecovered() {
        consecutiveAutoSkips = 0
    }

    fun shouldAutoSkipOnTerminalError(hasNextTrack: Boolean): Boolean {
        if (!hasNextTrack) {
            consecutiveAutoSkips = 0
            return false
        }
        return if (consecutiveAutoSkips < maxConsecutiveAutoSkips) {
            consecutiveAutoSkips++
            true
        } else {
            consecutiveAutoSkips = 0
            false
        }
    }

    fun currentSkipCount(): Int = consecutiveAutoSkips
}
