package dev.auralis.studio.library

import dev.auralis.studio.core.model.PortableTrackEntry
import dev.auralis.studio.core.model.Track
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PlaylistOnlinePersistenceTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun mergeImportedPlaylistEntries_keepsBothOfflineAndOnlineTracksInOrder() {
        val localTracks = listOf(
            Track(
                id = 1L,
                uri = "content://media/external/audio/1",
                title = "Offline Song",
                artist = "Local Artist",
                album = "Local Album",
                durationMs = 200_000L,
            ),
        )
        val imported = listOf(
            PortableTrackEntry(
                title = "Online Intro",
                artist = "Adele",
                uri = "https://www.youtube.com/watch?v=YQHsXMglC9A",
                durationMs = 295_000L,
                artworkUrl = "https://i.ytimg.com/vi/YQHsXMglC9A/hqdefault.jpg",
                provider = "youtube",
                providerTrackId = "YQHsXMglC9A",
            ),
            PortableTrackEntry(
                title = "Offline Song",
                artist = "Local Artist",
                uri = "old://different-uri/1",
                durationMs = 200_000L,
            ),
            PortableTrackEntry(
                title = "Tamally Maak",
                artist = "Amr Diab",
                uri = "https://www.youtube.com/watch?v=EgmXTmj62ic",
                durationMs = 269_000L,
            ),
        )

        val merged = mergeImportedPlaylistEntries(imported, localTracks)
        assertEquals(3, merged.size)
        assertEquals("https://www.youtube.com/watch?v=YQHsXMglC9A", merged[0].uri)
        assertNotNull(merged[0].meta)
        assertEquals("Adele", merged[0].meta!!.artist)

        assertEquals("content://media/external/audio/1", merged[1].uri)
        assertNull(merged[1].meta)

        assertEquals("https://www.youtube.com/watch?v=EgmXTmj62ic", merged[2].uri)
        assertNotNull(merged[2].meta)
        assertEquals("youtube", merged[2].meta!!.provider)
        assertEquals("EgmXTmj62ic", merged[2].meta!!.providerTrackId)
    }

    @Test
    fun playlistOnlineTrackStore_persistsAndReloadsMetadataAcrossRestarts() = runTest {
        val file = File(tempFolder.root, "playlist_online_tracks_v1.json")
        val store = PlaylistOnlineTrackStore(file)
        val meta = SavedPlaylistTrackMeta(
            uri = "https://www.youtube.com/watch?v=4NRXx6U8ABQ",
            title = "Blinding Lights",
            artist = "The Weeknd",
            album = "After Hours",
            durationMs = 200_000L,
            artworkUrl = "https://i.ytimg.com/vi/4NRXx6U8ABQ/hqdefault.jpg",
            provider = "youtube",
            providerTrackId = "4NRXx6U8ABQ",
        )
        store.putAll(listOf(meta))

        val reloaded = PlaylistOnlineTrackStore(file)
        val loaded = reloaded.get(meta.uri)
        assertNotNull(loaded)
        assertEquals("Blinding Lights", loaded!!.title)
        assertEquals("The Weeknd", loaded.artist)
        val canonical = loaded.toCanonicalRecording()
        assertNotNull(canonical)
        assertEquals("4NRXx6U8ABQ", canonical!!.onlineSources.first().id)
        assertTrue(isOnlinePlaceholderUri(meta.uri))
        assertTrue(isYouTubeWatchUri(meta.uri))
    }
}
