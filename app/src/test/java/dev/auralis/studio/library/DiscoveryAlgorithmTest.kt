package dev.auralis.studio.library

import dev.auralis.studio.core.database.PlaybackHistoryEntity
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.online.OnlineTrack
import dev.auralis.studio.online.ProviderResult
import dev.auralis.studio.online.YouTubeCatalogProvider
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscoveryAlgorithmTest {

    @Test
    fun isMusicSongCandidate_filtersPodcastsReactionsAndLongCompilations() {
        assertTrue(SmartRecommendationEngine.isMusicSongCandidate("Amr Diab - Tamally Maak (Official Audio)", 269_000L))
        assertFalse(SmartRecommendationEngine.isMusicSongCandidate("Full Podcast Episode 42", 180_000L))
        assertFalse(SmartRecommendationEngine.isMusicSongCandidate("Billie Eilish Reaction Video", 220_000L))
        assertFalse(SmartRecommendationEngine.isMusicSongCandidate("1 Hour Relaxing Mix", 3_600_000L))
        assertFalse(SmartRecommendationEngine.isMusicSongCandidate("رد فعل على اغنية", 200_000L))
        assertFalse(SmartRecommendationEngine.isMusicSongCandidate("Tiny clip", 10_000L))
        assertFalse(SmartRecommendationEngine.isMusicSongCandidate("TikTok Mashup 2026 Nonstop", 240_000L))
        assertFalse(SmartRecommendationEngine.isMusicSongCandidate("Top 100 Songs 2027 Playlist", 210_000L))
        assertFalse(SmartRecommendationEngine.isMusicSongCandidate("Funny Meme Sound", 45_000L))
        assertFalse(SmartRecommendationEngine.isMusicSongCandidate("ماش اب اغاني تيك توك", 220_000L))
        assertFalse(SmartRecommendationEngine.isMusicSongCandidate("Best Songs 2026", 190_000L))
        assertFalse(SmartRecommendationEngine.isUsefulArtistName("YouTube"))
        assertFalse(SmartRecommendationEngine.isUsefulArtistName("Unknown Artist"))
        assertTrue(SmartRecommendationEngine.isUsefulArtistName("Tame Impala"))
    }

    @Test
    fun interleaveByArtist_avoidsConsecutiveSameArtistClusters() {
        val input = listOf(
            "A1" to "a",
            "A2" to "a",
            "A3" to "a",
            "B1" to "b",
            "B2" to "b",
            "C1" to "c",
        )
        val out = SmartRecommendationEngine.interleaveByArtist(input, maxConsecutiveSameArtist = 1)
        assertEquals(6, out.size)
        // First 4 tracks must alternate artists without consecutive duplicates
        assertEquals("A1", out[0])
        assertEquals("B1", out[1])
        assertNotEquals(out[1].first(), out[2].first())
    }

    @Test
    fun normalizeArtistAndSong_collapseTopicAndOfficialVideoSuffixes() {
        assertEquals(
            SmartRecommendationEngine.normalizeArtistKey("Amr Diab"),
            SmartRecommendationEngine.normalizeArtistKey("Amr Diab - Topic"),
        )
        assertEquals(
            SmartRecommendationEngine.normalizeSongKey("Blinding Lights"),
            SmartRecommendationEngine.normalizeSongKey("Blinding Lights (Official Video)"),
        )
    }

    @Test
    fun buildDailyMixes_separatesArabicAndLatinClustersWithoutRepeatingArtists() = runTest {
        val now = System.currentTimeMillis()
        val fakeCatalog = object : YouTubeCatalogProvider(apiKey = "", enableWebFallback = false) {
            override suspend fun search(query: String, page: Int): ProviderResult<List<OnlineTrack>> =
                ProviderResult.Success(
                    listOf(
                        OnlineTrack(
                            provider = "youtube",
                            id = "vid_${query.hashCode()}_1",
                            title = "$query Track 1",
                            artist = query.split(" ").first(),
                            durationMs = 210_000L,
                            sourceUrl = "https://www.youtube.com/watch?v=vid11111111",
                            downloadAllowed = true,
                        ),
                    ),
                )

            override suspend fun fetchWatchNext(videoId: String): ProviderResult<List<OnlineTrack>> =
                ProviderResult.Success(emptyList())
        }

        val recEngine = SmartRecommendationEngine(youtubeCatalog = fakeCatalog)
        val discovery = SpotifyStyleDiscoveryEngine(recEngine, fakeCatalog)

        val tracks = listOf(
            Track(1, "content://1", "تملي معاك", "عمرو دياب", durationMs = 260_000L),
            Track(2, "content://2", "كدابين", "شيرين", durationMs = 230_000L),
            Track(3, "content://3", "Blinding Lights", "The Weeknd", durationMs = 200_000L),
            Track(4, "content://4", "Shape of You", "Ed Sheeran", durationMs = 233_000L),
        )
        val history = tracks.mapIndexed { idx, t ->
            PlaybackHistoryEntity(t.uri, lastPlayedAt = now - idx * 3_600_000L, playCount = 5 - idx, lastPositionMs = 0L)
        }

        val feed = discovery.generateDiscoveryFeed(tracks, history, favorites = setOf("content://1", "content://3"), includeOnline = true)
        assertTrue(feed.dailyMixes.size >= 2)
        // First two Daily Mixes cover Arabic and English cleanly with BOTH local and online items blended
        val subtitles = feed.dailyMixes.map { it.subtitle }
        assertTrue(subtitles.any { it.contains("عمرو دياب") })
        assertTrue(subtitles.any { it.contains("The Weeknd") })
        // Each mix shouldn't duplicate artists from another mix
        assertFalse(feed.dailyMixes[0].subtitle.contains("The Weeknd") && feed.dailyMixes[1].subtitle.contains("The Weeknd"))
    }
}
