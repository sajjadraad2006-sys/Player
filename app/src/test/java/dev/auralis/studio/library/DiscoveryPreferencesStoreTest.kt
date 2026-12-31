package dev.auralis.studio.library

import dev.auralis.studio.core.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DiscoveryPreferencesStoreTest {

    @Test
    fun hideArtistAndTrack_andCacheFeedRoundTrip() {
        val tmp = File.createTempFile("discovery_cache_test", ".json")
        try {
            val store = DiscoveryPreferencesStore(context = null, cacheFileOverride = tmp)
            val track = Track(id = 1L, uri = "content://audio/1", title = "Borderline", artist = "Tame Impala", durationMs = 238_000L)
            val item = DiscoveryMixItem(id = "local:content://audio/1", title = "Borderline", artist = "Tame Impala", localTrack = track)
            val feed = DiscoveryFeed(
                dailyMixes = listOf(
                    DiscoveryMix(
                        id = "daily_mix_1",
                        kind = DiscoveryMixKind.DAILY_MIX,
                        title = "Daily Mix 1",
                        subtitle = "Tame Impala",
                        items = listOf(item),
                    ),
                ),
            )
            store.saveFeed(feed)
            val restored = store.loadFeed(mapOf(track.uri to track))
            assertNotNull(restored)
            assertEquals(1, restored!!.dailyMixes.size)
            assertEquals("Borderline", restored.dailyMixes.first().items.first().title)

            assertFalse(store.isHidden(item.title, item.artist, item.id))
            store.hideArtist("Tame Impala - Topic")
            assertTrue(store.isHidden("Let It Happen", "Tame Impala", "other"))
            store.clearHidden()
            assertFalse(store.isHidden("Let It Happen", "Tame Impala", "other"))

            // HLS segment magic-byte sniffing verification
            assertEquals("m4a", DownloadIngestionManager.detectHlsSegmentFormat("#EXTM3U\n#EXT-X-MAP:URI=\"init.mp4\"", null).extension)
            val ftypBytes = ByteArray(16).apply { "ftyp".toByteArray().copyInto(this, 4) }
            assertEquals("m4a", DownloadIngestionManager.detectHlsSegmentFormat("#EXTM3U\nseg0", ftypBytes).extension)
            val tsBytes = ByteArray(200).apply { this[0] = 0x47; this[188] = 0x47 }
            assertEquals("ts", DownloadIngestionManager.detectHlsSegmentFormat("#EXTM3U\nseg0", tsBytes).extension)
            val adtsBytes = ByteArray(16).apply { this[0] = 0xFF.toByte(); this[1] = 0xF1.toByte() }
            assertEquals("aac", DownloadIngestionManager.detectHlsSegmentFormat("#EXTM3U\nseg0", adtsBytes).extension)
        } finally {
            tmp.delete()
        }
    }
}
