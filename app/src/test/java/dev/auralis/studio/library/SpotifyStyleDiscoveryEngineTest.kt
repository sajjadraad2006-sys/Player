package dev.auralis.studio.library

import dev.auralis.studio.core.database.PlaybackHistoryEntity
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.online.OnlineTrack
import dev.auralis.studio.online.ProviderResult
import dev.auralis.studio.online.YouTubeCatalogProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotifyStyleDiscoveryEngineTest {

    private class FakeYouTubeCatalogProvider(
        private val searchMap: Map<String, List<OnlineTrack>> = emptyMap(),
        private val watchNextMap: Map<String, List<OnlineTrack>> = emptyMap(),
    ) : YouTubeCatalogProvider() {
        override suspend fun search(query: String, page: Int): ProviderResult<List<OnlineTrack>> {
            val match = searchMap.entries.firstOrNull { (k, _) ->
                query.contains(k, ignoreCase = true) || k.contains(query, ignoreCase = true)
            }?.value.orEmpty()
            return ProviderResult.Success(match)
        }

        override suspend fun fetchWatchNext(videoId: String): ProviderResult<List<OnlineTrack>> {
            return ProviderResult.Success(watchNextMap[videoId].orEmpty())
        }
    }

    private fun localTrack(id: Long, title: String, artist: String, album: String = "Album"): Track = Track(
        id = id,
        uri = "content://media/external/audio/$id",
        title = title,
        artist = artist,
        album = album,
        durationMs = 200_000L,
    )

    @Test
    fun `generateDiscoveryFeed creates Daily Mixes, Discover Weekly, and Because You Listened shelves`() = runBlocking {
        val tracks = listOf(
            localTrack(1, "Ya Rayah", "Rachid Taha"),
            localTrack(2, "Abdel Kader", "Khaled"),
            localTrack(3, "Tamally Maak", "Amr Diab"),
            localTrack(4, "Bohemian Rhapsody", "Queen"),
            localTrack(5, "Killer Queen", "Queen"),
            localTrack(6, "Clair de Lune", "Debussy"),
            localTrack(7, "Midnight City", "M83"),
            localTrack(8, "Fresh Unplayed Track", "New Artist"),
        )
        val history = listOf(
            PlaybackHistoryEntity(trackUri = tracks[0].uri, lastPlayedAt = 5_000L, playCount = 10, lastPositionMs = 0L),
            PlaybackHistoryEntity(trackUri = tracks[3].uri, lastPlayedAt = 4_000L, playCount = 8, lastPositionMs = 0L),
            PlaybackHistoryEntity(trackUri = tracks[2].uri, lastPlayedAt = 3_000L, playCount = 6, lastPositionMs = 0L),
        )
        val fakeCatalog = FakeYouTubeCatalogProvider(
            searchMap = mapOf(
                "Rachid Taha" to listOf(
                    OnlineTrack(provider = "youtube", id = "yt_taha_1", title = "Barra Barra", artist = "Rachid Taha", durationMs = 220_000L)
                ),
                "Queen" to listOf(
                    OnlineTrack(provider = "youtube", id = "yt_queen_1", title = "Don't Stop Me Now", artist = "Queen", durationMs = 210_000L)
                ),
                "discover" to listOf(
                    OnlineTrack(provider = "youtube", id = "yt_fresh_1", title = "Fresh Indie Gem", artist = "Indie Band", durationMs = 195_000L)
                ),
            ),
        )

        val recEngine = SmartRecommendationEngine(youtubeCatalog = fakeCatalog)
        val discoveryEngine = SpotifyStyleDiscoveryEngine(recEngine, fakeCatalog)

        val feed = discoveryEngine.generateDiscoveryFeed(
            allTracks = tracks,
            recentHistory = history,
            favorites = setOf(tracks[3].uri),
            includeOnline = true,
        )

        assertTrue("Expected 1-4 daily mixes", feed.dailyMixes.size in 1..4)
        assertTrue(feed.dailyMixes.all { it.kind == DiscoveryMixKind.DAILY_MIX && it.items.isNotEmpty() })

        assertNotNull(feed.discoverWeekly)
        // Discover Weekly should exclude already-played recent history tracks when alternatives exist
        val historyUris = history.map { it.trackUri }.toSet()
        assertFalse(feed.discoverWeekly!!.items.any { it.localTrack?.uri in historyUris })

        assertTrue(feed.becauseYouListenedShelves.isNotEmpty())
        assertTrue(feed.becauseYouListenedShelves.first().title.contains("Because you listened to", ignoreCase = true))
    }

    @Test
    fun `buildSmartRadio generates personalized mix from seed track and exports playlist uris`() = runBlocking {
        val tracks = listOf(
            localTrack(10, "Starlight", "Muse"),
            localTrack(11, "Uprising", "Muse"),
            localTrack(12, "Supermassive Black Hole", "Muse"),
        )
        val fakeCatalog = FakeYouTubeCatalogProvider(
            watchNextMap = mapOf(
                "seedVid1234" to listOf(
                    OnlineTrack(
                        provider = "youtube",
                        id = "radioNext01",
                        title = "Hysteria",
                        artist = "Muse",
                        sourceUrl = "https://www.youtube.com/watch?v=radioNext01",
                    )
                )
            )
        )
        val recEngine = SmartRecommendationEngine(youtubeCatalog = fakeCatalog)
        val discoveryEngine = SpotifyStyleDiscoveryEngine(recEngine, fakeCatalog)

        val seed = Track(
            id = 10L,
            uri = "https://www.youtube.com/watch?v=seedVid1234",
            title = "Starlight",
            artist = "Muse",
        )
        val radioMix = discoveryEngine.buildSmartRadio(
            seedTrack = seed,
            seedRecording = null,
            moodQuery = null,
            allTracks = tracks,
            limit = 15,
        )

        assertEquals(DiscoveryMixKind.SMART_RADIO, radioMix.kind)
        assertTrue(radioMix.items.isNotEmpty())

        val uris = discoveryEngine.toPlaylistTrackUris(radioMix)
        assertEquals(radioMix.items.size, uris.size)
        assertTrue(uris.any { it.contains("radioNext01") || it.startsWith("content://") })
    }
}
