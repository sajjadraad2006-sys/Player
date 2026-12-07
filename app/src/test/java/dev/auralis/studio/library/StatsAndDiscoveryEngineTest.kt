package dev.auralis.studio.library

import dev.auralis.studio.core.database.PlaybackHistoryEntity
import dev.auralis.studio.core.model.ExternalPlaylistBundle
import dev.auralis.studio.core.model.ListenerStage
import dev.auralis.studio.core.model.PlaylistPortabilityFormat
import dev.auralis.studio.core.model.PortableTrackEntry
import dev.auralis.studio.core.model.RewindSlideKind
import dev.auralis.studio.core.model.SmartPlaylistKind
import dev.auralis.studio.core.model.Track
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class StatsAndDiscoveryEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun sampleTracks(): List<Track> = listOf(
        Track(
            id = 1L,
            uri = "content://media/1",
            title = "Midnight Oud (Acoustic)",
            artist = "Fairuz",
            album = "Evening Sessions",
            durationMs = 280_000L,
            dateAddedSeconds = 1_700_000_100L,
        ),
        Track(
            id = 2L,
            uri = "content://media/2",
            title = "Neon Club Remix",
            artist = "DJ Pulse",
            album = "Night Drive",
            durationMs = 195_000L,
            dateAddedSeconds = 1_700_000_500L,
        ),
        Track(
            id = 3L,
            uri = "content://media/3",
            title = "Forgotten Melody",
            artist = "Fairuz",
            album = "Classic Gold",
            durationMs = 210_000L,
            dateAddedSeconds = 1_690_000_000L,
        ),
        Track(
            id = 4L,
            uri = "https://example.com/stream/4",
            title = "Cloud Stream Hit",
            artist = "Nova",
            album = "Singles",
            durationMs = 180_000L,
            dateAddedSeconds = 1_700_000_900L,
        ),
    )

    @Test
    fun atomicPersistence_statsSummary_andRewindSlides() = runTest {
        val statsFile = File(tempFolder.root, "stats.json")
        val engine = StatsAndDiscoveryEngine(statsFile)
        val tracks = sampleTracks()
        val now = 1_750_000_000_000L
        val oneDayMs = 86_400_000L

        // Record plays across multiple days
        repeat(6) { idx ->
            engine.recordPlayEvent(tracks[0], listenDurationMs = 180_000L, playedAtMs = now - idx * oneDayMs)
        }
        repeat(3) { idx ->
            engine.recordPlayEvent(tracks[1], listenDurationMs = 120_000L, playedAtMs = now - idx * oneDayMs)
        }
        engine.addListenDuration(tracks[0].uri, 60_000L, tracks[0], now)

        // Reload in fresh engine instance to verify atomic JSON persistence
        val reloaded = StatsAndDiscoveryEngine(statsFile)
        reloaded.load()

        val roomHistory = listOf(
            PlaybackHistoryEntity(
                trackUri = tracks[2].uri,
                lastPlayedAt = now - 15 * oneDayMs,
                playCount = 2,
                lastPositionMs = 0L,
            ),
        )
        val summary = reloaded.computeStatsSummary(tracks, roomHistory, nowMs = now)
        assertEquals(11, summary.totalPlays)
        assertEquals(3, summary.uniqueTracks)
        assertEquals(2, summary.uniqueArtists)
        assertTrue(summary.totalListenMs >= (6 * 180_000L + 60_000L + 3 * 120_000L))
        assertEquals(7, summary.weeklyRhythm.size)
        assertTrue(summary.consistencyScore in 1..100)
        assertTrue(summary.listenerStage == ListenerStage.FLOW || summary.listenerStage == ListenerStage.DEEP_FOCUS)
        assertEquals("Midnight Oud (Acoustic)", summary.topTracks.first().title)
        assertEquals("Fairuz", summary.topArtists.first().artist)
        assertTrue(summary.personalRecords.isNotEmpty())

        val slides = reloaded.generateRewindSlides(summary, tracks)
        assertEquals(7, slides.size)
        assertEquals(
            listOf(
                RewindSlideKind.TOTAL_MINUTES,
                RewindSlideKind.TOP_TRACK,
                RewindSlideKind.TOP_ARTIST,
                RewindSlideKind.TOP_GENRE_MOOD,
                RewindSlideKind.PEAK_DAY,
                RewindSlideKind.LISTENER_PERSONA,
                RewindSlideKind.SUMMARY_CARD,
            ),
            slides.map { it.kind },
        )
        assertEquals("Midnight Oud (Acoustic)", slides[1].primaryMetric)
        assertEquals("Fairuz", slides[2].primaryMetric)
    }

    @Test
    fun smartPlaylists_generateAllSevenRealCollections() {
        val engine = StatsAndDiscoveryEngine(File(tempFolder.root, "smart.json"))
        val tracks = sampleTracks()
        val now = 1_750_000_000_000L
        val roomHistory = listOf(
            PlaybackHistoryEntity(tracks[0].uri, lastPlayedAt = now - 1_000L, playCount = 12, lastPositionMs = 0L),
            PlaybackHistoryEntity(tracks[2].uri, lastPlayedAt = now - 14L * 86_400_000L, playCount = 5, lastPositionMs = 0L),
        )
        val presets = engine.generateSmartPlaylists(
            allTracks = tracks,
            favorites = setOf(tracks[2].uri),
            roomHistory = roomHistory,
            downloadedUris = emptySet(),
            nowMs = now,
        )

        assertEquals(7, presets.size)
        assertEquals(SmartPlaylistKind.entries, presets.map { it.kind })

        val mostPlayed = presets.first { it.kind == SmartPlaylistKind.MOST_PLAYED }
        assertEquals(tracks[0].uri, mostPlayed.tracks.first().uri)

        val recentlyAdded = presets.first { it.kind == SmartPlaylistKind.RECENTLY_ADDED }
        assertEquals(tracks[3].uri, recentlyAdded.tracks.first().uri)

        val forgotten = presets.first { it.kind == SmartPlaylistKind.FORGOTTEN_FAVORITES }
        assertTrue(forgotten.tracks.any { it.uri == tracks[2].uri })

        val chill = presets.first { it.kind == SmartPlaylistKind.LATE_NIGHT_CHILL }
        assertTrue(chill.tracks.any { it.uri == tracks[0].uri })

        val energy = presets.first { it.kind == SmartPlaylistKind.HIGH_ENERGY }
        assertTrue(energy.tracks.any { it.uri == tracks[1].uri })

        val offline = presets.first { it.kind == SmartPlaylistKind.OFFLINE_READY }
        assertFalseContainsUri(offline.tracks, tracks[3].uri)
        assertTrue(offline.tracks.any { it.uri == tracks[0].uri })

        val spotlight = presets.first { it.kind == SmartPlaylistKind.ARTIST_SPOTLIGHT }
        assertTrue(spotlight.title.contains("Fairuz"))
        assertEquals(2, spotlight.trackCount)
    }

    private fun assertFalseContainsUri(tracks: List<Track>, uri: String) {
        assertTrue(tracks.none { it.uri == uri })
    }

    @Test
    fun playlistPortability_csvJsonM3uAndCShareRoundTrip() {
        val engine = StatsAndDiscoveryEngine(File(tempFolder.root, "portability.json"))
        val bundle = ExternalPlaylistBundle(
            name = "Late Night Mix",
            description = "Exported from Lyrune",
            tracks = listOf(
                PortableTrackEntry(
                    title = "Hello, \"World\"",
                    artist = "Fairuz, Ziad",
                    album = "Live in Beirut",
                    uri = "content://media/1",
                    durationMs = 245_000L,
                    isrc = "USABC1234567",
                ),
                PortableTrackEntry(
                    title = "Neon Drive",
                    artist = "DJ Pulse",
                    album = "Night Drive",
                    uri = "content://media/2",
                    durationMs = 195_000L,
                ),
            ),
            createdAtMs = 1_750_000_000_000L,
        )

        // 1. Exportify CSV round-trip with commas and quotes
        val csv = engine.exportCsv(bundle)
        assertTrue(csv.startsWith("Track URI,Track Name,Artist Name(s),Album Name,Duration (ms)"))
        val fromCsv = engine.importAuto(csv, playlistName = "CSV Restored")
        assertEquals(2, fromCsv.tracks.size)
        assertEquals("Hello, \"World\"", fromCsv.tracks[0].title)
        assertEquals("Fairuz, Ziad", fromCsv.tracks[0].artist)
        assertEquals(245_000L, fromCsv.tracks[0].durationMs)

        // 2. JSON backup + settings round-trip
        val settingsBlob = """{"selectedExperience":"bitchord","appearance":"DARK"}"""
        val backupJson = engine.exportJsonBackup(listOf(bundle), settingsJson = settingsBlob)
        val (restoredBundles, restoredSettings) = engine.importJsonBackup(backupJson)
        assertEquals(1, restoredBundles.size)
        assertEquals("Late Night Mix", restoredBundles[0].name)
        assertEquals(2, restoredBundles[0].tracks.size)
        assertEquals(settingsBlob, restoredSettings)

        // 3. M3U round-trip
        val m3u = engine.exportM3u(bundle)
        assertTrue(m3u.contains("#EXTM3U"))
        val fromM3u = engine.importAuto(m3u)
        assertEquals("Late Night Mix", fromM3u.name)
        assertEquals(2, fromM3u.tracks.size)
        assertEquals("content://media/1", fromM3u.tracks[0].uri)

        // 4. CShare LYRUNE-PL1:... round-trip
        val cshare = engine.encodeCShare(bundle)
        assertTrue(cshare.startsWith(StatsAndDiscoveryEngine.CSHARE_PREFIX))
        val fromCShare = engine.importAuto(cshare)
        assertEquals("Late Night Mix", fromCShare.name)
        assertEquals(2, fromCShare.tracks.size)
        assertEquals("USABC1234567", fromCShare.tracks[0].isrc)

        // 5. Library matching
        val matched = engine.matchImportedTracksToLibrary(fromCShare, sampleTracks())
        assertEquals(2, matched.size)
        assertEquals("content://media/1", matched[0].uri)
    }

    @Test(expected = IllegalArgumentException::class)
    fun decodeCShare_rejectsInvalidPrefix() {
        val engine = StatsAndDiscoveryEngine(File(tempFolder.root, "invalid.json"))
        engine.decodeCShare("INVALID-CODE:abc123")
    }
}
