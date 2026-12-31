package dev.auralis.studio.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverArtManagerTest {

    @Test
    fun upgradeYouTubeThumbnailUrl_upgradesLetterboxedVariantsOnly() {
        assertEquals(
            "https://i.ytimg.com/vi/gset79KMmt0/maxresdefault.jpg",
            CoverArtManager.upgradeYouTubeThumbnailUrl("https://i.ytimg.com/vi/gset79KMmt0/hqdefault.jpg"),
        )
        assertEquals(
            "https://i.ytimg.com/vi/gset79KMmt0/maxresdefault.jpg",
            CoverArtManager.upgradeYouTubeThumbnailUrl("https://i.ytimg.com/vi/gset79KMmt0/sddefault.jpg"),
        )
        val nonYt = "https://is1-ssl.mzstatic.com/image/thumb/600x600bb.jpg"
        assertEquals(nonYt, CoverArtManager.upgradeYouTubeThumbnailUrl(nonYt))
    }

    @Test
    fun isLetterboxedYouTubeThumbnail_detects4x3Variants() {
        assertTrue(CoverArtManager.isLetterboxedYouTubeThumbnail("https://i.ytimg.com/vi/gset79KMmt0/hqdefault.jpg"))
        assertTrue(CoverArtManager.isLetterboxedYouTubeThumbnail("https://i.ytimg.com/vi/gset79KMmt0/sddefault.jpg"))
        assertFalse(CoverArtManager.isLetterboxedYouTubeThumbnail("https://i.ytimg.com/vi/gset79KMmt0/maxresdefault.jpg"))
        assertFalse(CoverArtManager.isLetterboxedYouTubeThumbnail("https://i.ytimg.com/vi/gset79KMmt0/mqdefault.jpg"))
    }

    @Test
    fun extractYouTubeIdFromUrl_supportsThumbAndWatchUrls() {
        assertEquals("gset79KMmt0", CoverArtManager.extractYouTubeIdFromUrl("https://i.ytimg.com/vi/gset79KMmt0/hqdefault.jpg"))
        assertEquals("gset79KMmt0", CoverArtManager.extractYouTubeIdFromUrl("https://www.youtube.com/watch?v=gset79KMmt0"))
        assertEquals(
            listOf(
                "https://i.ytimg.com/vi/gset79KMmt0/maxresdefault.jpg",
                "https://i.ytimg.com/vi/gset79KMmt0/mqdefault.jpg",
                "https://i.ytimg.com/vi/gset79KMmt0/hqdefault.jpg",
            ),
            CoverArtManager.youTubeThumbnailCandidates("gset79KMmt0"),
        )
    }
}
