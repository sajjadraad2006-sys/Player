package dev.auralis.studio.audio

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import dev.auralis.studio.core.model.Track
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
class DualDeckPlayerControllerTest {

    @Test
    fun constantPowerCrossfadeGainsAreAccurate() {
        val (a0, b0) = DualDeckPlayerController.computeCrossfadeGains(0f)
        assertEquals(1f, a0, 1e-4f)
        assertEquals(0f, b0, 1e-4f)

        val (a1, b1) = DualDeckPlayerController.computeCrossfadeGains(1f)
        assertEquals(0f, a1, 1e-4f)
        assertEquals(1f, b1, 1e-4f)

        val (aMid, bMid) = DualDeckPlayerController.computeCrossfadeGains(0.5f)
        assertEquals(0.7071f, aMid, 1e-3f)
        assertEquals(0.7071f, bMid, 1e-3f)
        assertEquals(1f, aMid * aMid + bMid * bMid, 1e-4f)

        val (aScaled, bScaled) = DualDeckPlayerController.computeCrossfadeGains(0.5f, deckAVolume = 0.5f, deckBVolume = 0.8f)
        assertEquals(0.7071f * 0.5f, aScaled, 1e-3f)
        assertEquals(0.7071f * 0.8f, bScaled, 1e-3f)
    }

    @Test
    fun crossfaderAndStopDeckBUpdateStateAndPlayerVolumes() = runTest {
        var deckAVol = 1f
        var deckBVol = 1f
        val fakeDeckA = fakePlayer(onSetVolume = { deckAVol = it })
        val fakeDeckB = fakePlayer(onSetVolume = { deckBVol = it })

        val controller = DualDeckPlayerController(
            context = null,
            scope = this,
            playerFactory = { fakeDeckB },
            mediaItemFactory = { MediaItem.EMPTY },
        )
        controller.attachDeckAPlayer(fakeDeckA)
        controller.syncDeckASnapshot(
            title = "Deck A Song",
            artist = "Artist A",
            artworkUri = null,
            positionMs = 12_000L,
            durationMs = 180_000L,
            isPlaying = true,
        )

        val localTrack = Track(
            id = 42L,
            uri = "content://media/external/audio/media/42",
            title = "Deck B Song",
            artist = "Artist B",
            durationMs = 200_000L,
        )
        controller.loadTrackB(localTrack)
        assertEquals("Deck B Song", controller.dualDeckState.value.deckBTitle)
        assertFalse(controller.dualDeckState.value.deckBLoading)
        assertNull(controller.dualDeckState.value.deckBError)

        controller.setCrossfader(0.5f)
        assertEquals(0.7071f, deckAVol, 1e-3f)
        assertEquals(0.7071f, deckBVol, 1e-3f)

        controller.setVolumes(deckA = 0.8f, deckB = 0.6f)
        assertEquals(0.7071f * 0.8f, deckAVol, 1e-3f)
        assertEquals(0.7071f * 0.6f, deckBVol, 1e-3f)

        controller.stopDeckB()
        assertNull(controller.dualDeckState.value.deckBTrack)
        assertEquals(0f, controller.dualDeckState.value.crossfader, 1e-4f)
        assertEquals(0.8f, deckAVol, 1e-3f)
        assertTrue(controller.dualDeckState.value.deckAPlaying)

        controller.release()
        assertEquals(1f, deckAVol, 1e-4f)
    }

    private fun fakePlayer(onSetVolume: (Float) -> Unit): Player {
        var repeatMode = Player.REPEAT_MODE_OFF
        var volume = 1f
        return Proxy.newProxyInstance(
            Player::class.java.classLoader,
            arrayOf(Player::class.java),
        ) { _, method, args ->
            when (method.name) {
                "setVolume" -> {
                    volume = args?.get(0) as? Float ?: 1f
                    onSetVolume(volume)
                    Unit
                }
                "getVolume" -> volume
                "setRepeatMode" -> {
                    repeatMode = args?.get(0) as? Int ?: Player.REPEAT_MODE_OFF
                    Unit
                }
                "getRepeatMode" -> repeatMode
                "getCurrentPosition" -> 0L
                "getDuration" -> 200_000L
                "isPlaying" -> false
                "getPlaybackState" -> Player.STATE_READY
                "addListener", "removeListener", "setMediaItem", "prepare", "play", "pause", "stop", "clearMediaItems", "release", "seekTo" -> Unit
                else -> defaultReturnValue(method.returnType)
            }
        } as Player
    }

    private fun defaultReturnValue(type: Class<*>): Any? = when (type) {
        Boolean::class.javaPrimitiveType -> false
        Int::class.javaPrimitiveType -> 0
        Long::class.javaPrimitiveType -> 0L
        Float::class.javaPrimitiveType -> 0f
        Double::class.javaPrimitiveType -> 0.0
        else -> null
    }
}
