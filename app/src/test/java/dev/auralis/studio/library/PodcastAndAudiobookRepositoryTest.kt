package dev.auralis.studio.library

import dev.auralis.studio.core.model.LyricsLine
import dev.auralis.studio.core.model.LyricsSource
import dev.auralis.studio.core.model.SyncedLyrics
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.lyrics.YouTubeCaptionsClient
import dev.auralis.studio.online.OnlineTrack
import dev.auralis.studio.online.ProviderResult
import dev.auralis.studio.online.YouTubeCatalogProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PodcastAndAudiobookRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeYouTubeCatalogProvider(
        private val searchMap: Map<String, List<OnlineTrack>> = emptyMap(),
    ) : YouTubeCatalogProvider() {
        override suspend fun search(query: String, page: Int): ProviderResult<List<OnlineTrack>> {
            val exact = searchMap[query]
            if (exact != null) return ProviderResult.Success(exact)
            val fallback = searchMap.entries.firstOrNull { (k, _) ->
                query.contains(k, ignoreCase = true) || k.contains(query, ignoreCase = true)
            }?.value.orEmpty()
            return ProviderResult.Success(fallback)
        }
    }

    @Test
    fun `fetchCategoryEpisodes returns curated podcasts and audiobooks across categories`() = runBlocking {
        val techTrack = OnlineTrack(
            provider = "youtube",
            id = "techPod1",
            title = "AI Systems Deep Dive",
            artist = "Tech Podcast",
            durationMs = 3_600_000L,
            sourceUrl = "https://www.youtube.com/watch?v=techPod1",
        )
        val arabicTrack = OnlineTrack(
            provider = "youtube",
            id = "arabPod1",
            title = "بودكاست فنجان - التقنية",
            artist = "ثمانية",
            durationMs = 4_200_000L,
            sourceUrl = "https://www.youtube.com/watch?v=arabPod1",
        )
        val catalog = FakeYouTubeCatalogProvider(
            searchMap = mapOf(
                PodcastCategory.TECHNOLOGY.query to listOf(techTrack),
                PodcastCategory.ARABIC_PODCASTS.query to listOf(arabicTrack),
            )
        )
        val repo = PodcastAndAudiobookRepository(
            storageDir = tempFolder.newFolder("podcasts1"),
            youtubeCatalog = catalog,
        )

        val techEpisodes = repo.fetchCategoryEpisodes(PodcastCategory.TECHNOLOGY)
        assertEquals(1, techEpisodes.size)
        assertEquals("techPod1", techEpisodes[0].videoId)
        assertEquals(PodcastCategory.TECHNOLOGY, techEpisodes[0].category)
        assertTrue(techEpisodes[0].isVideoAvailable)

        val arabicEpisodes = repo.fetchCategoryEpisodes(PodcastCategory.ARABIC_PODCASTS)
        assertEquals(1, arabicEpisodes.size)
        assertEquals("arabPod1", arabicEpisodes[0].videoId)
    }

    @Test
    fun `resume position and chapters persist across repository restarts`() = runBlocking {
        val dir = tempFolder.newFolder("podcasts2")
        val repo1 = PodcastAndAudiobookRepository(storageDir = dir, youtubeCatalog = null)

        val chapters = listOf(
            PodcastChapter("Introduction", 0L),
            PodcastChapter("Main Discussion", 600_000L),
            PodcastChapter("Q&A", 1_800_000L),
        )
        repo1.saveChapters("ep_100", chapters)
        repo1.saveResumePosition("ep_100", positionMs = 745_000L, durationMs = 3_600_000L, completed = false)

        // Simulate app restart with a fresh repository instance reading the same directory
        val repo2 = PodcastAndAudiobookRepository(storageDir = dir, youtubeCatalog = null)
        val loadedState = repo2.getResumePosition("ep_100")
        val loadedChapters = repo2.getChapters("ep_100")

        assertNotNull(loadedState)
        assertEquals(745_000L, loadedState?.positionMs)
        assertEquals(3_600_000L, loadedState?.durationMs)
        assertEquals(3, loadedChapters.size)
        assertEquals("Main Discussion", loadedChapters[1].title)
    }

    @Test
    fun `downloadAndPersistTranscript translates and saves permanently offline`() = runBlocking {
        val dir = tempFolder.newFolder("podcasts3")
        val sampleLines = listOf(
            LyricsLine(timeMs = 1_000L, text = "Welcome to the show"),
            LyricsLine(timeMs = 4_000L, text = "Today we discuss systems"),
        )
        var networkCalls = 0
        val repo1 = PodcastAndAudiobookRepository(
            storageDir = dir,
            youtubeCatalog = null,
            captionsFetcher = { _: Track, _: Boolean ->
                networkCalls++
                YouTubeCaptionsClient.CaptionsResult(
                    lyrics = SyncedLyrics(
                        lines = sampleLines,
                        synced = true,
                        source = LyricsSource.YOUTUBE_CAPTIONS,
                    ),
                    lrcText = "[00:01.00]Welcome to the show\n[00:04.00]Today we discuss systems",
                    plainText = "Welcome to the show\nToday we discuss systems",
                    videoId = "podVid123",
                )
            },
            translator = { lines, targetLang ->
                lines.map { line ->
                    line.copy(translation = "[$targetLang] ${line.text}")
                }
            },
        )

        val episode = PodcastEpisode(
            id = "yt:podVid123",
            videoId = "podVid123",
            title = "Systems Show",
            author = "Host",
            durationMs = 1_200_000L,
            artworkUrl = "",
            sourceUrl = "https://www.youtube.com/watch?v=podVid123",
            category = PodcastCategory.TECHNOLOGY,
            kind = PodcastKind.VIDEO_PODCAST,
        )

        val saved = repo1.downloadAndPersistTranscript(
            episode = episode,
            translateToLang = "ar",
            localAudioPath = "/storage/emulated/0/Music/systems_show.m4a",
        )
        assertNotNull(saved)
        assertEquals(1, networkCalls)
        assertEquals("ar", saved?.targetLang)
        assertEquals("[ar] Welcome to the show", saved?.lines?.first()?.translation)
        assertEquals("/storage/emulated/0/Music/systems_show.m4a", saved?.localAudioPath)

        // Simulate offline restart with NO captionsFetcher/translator
        val offlineRepo = PodcastAndAudiobookRepository(
            storageDir = dir,
            youtubeCatalog = null,
            captionsFetcher = { _, _ -> null },
            translator = { lines, _ -> lines },
        )
        val offlineLoaded = offlineRepo.loadOfflineTranscript("yt:podVid123")
        assertNotNull(offlineLoaded)
        assertEquals(2, offlineLoaded?.lines?.size)
        assertEquals("[ar] Today we discuss systems", offlineLoaded?.lines?.get(1)?.translation)
        assertEquals("/storage/emulated/0/Music/systems_show.m4a", offlineLoaded?.localAudioPath)

        // Missing ID returns null
        assertNull(offlineRepo.loadOfflineTranscript("nonexistent"))
    }

    @Test
    fun `buildLongFormDownloadRequest creates valid request for podcast episode`() {
        val repo = PodcastAndAudiobookRepository(
            storageDir = tempFolder.newFolder("podcasts4"),
            youtubeCatalog = null,
        )
        val episode = PodcastEpisode(
            id = "yt:book999",
            videoId = "book999",
            title = "Complete History Audiobook",
            author = "Historian",
            durationMs = 14_400_000L, // 4 hours
            artworkUrl = "https://example.com/art.jpg",
            sourceUrl = "https://www.youtube.com/watch?v=book999",
            category = PodcastCategory.ENGLISH_AUDIOBOOKS,
            kind = PodcastKind.AUDIOBOOK,
        )

        val request = repo.buildLongFormDownloadRequest(
            episode = episode,
            directUrl = "https://cdn.example.com/audio.m4a",
            formatExtension = "m4a",
        )
        assertEquals("youtube_podcast", request.provider)
        assertEquals("book999", request.providerTrackId)
        assertEquals(14_400_000L, request.durationMs)
        assertEquals("m4a", request.expectedFormat)
    }
}
