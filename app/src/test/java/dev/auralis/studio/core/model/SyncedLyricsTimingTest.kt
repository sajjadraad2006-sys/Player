package dev.auralis.studio.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SyncedLyricsTimingTest {
    private val lyrics = SyncedLyrics(
        lines = listOf(LyricsLine(1_000, "one"), LyricsLine(2_000, "two"), LyricsLine(3_000, "three")),
        synced = true,
        source = LyricsSource.LOCAL_LRC,
        offsetMs = 250,
    )

    @Test fun `boundaries and offset select genuine timestamp`() {
        assertEquals(-1, lyrics.activeIndex(1_249))
        assertEquals(0, lyrics.activeIndex(1_250))
        assertEquals(1, lyrics.activeIndex(2_250))
        assertEquals(2, lyrics.activeIndex(9_000))
    }

    @Test fun `window and tap seek use separate offset`() {
        val window = lyrics.windowAt(2_250)
        assertEquals("one", window.previous?.text)
        assertEquals("two", window.current?.text)
        assertEquals("three", window.next?.text)
        assertEquals(2_250, lyrics.seekPositionFor(lyrics.lines[1]))
    }

    @Test fun `plain lyrics have no active line`() {
        val plain = lyrics.copy(synced = false)
        assertEquals(-1, plain.activeIndex(5_000))
        assertNull(plain.windowAt(5_000).current)
    }

    @Test fun `withSynthesizedWordTimings synthesizes length-weighted spans for line-only lyrics`() {
        val lineOnly = SyncedLyrics(
            lines = listOf(
                LyricsLine(1_000L, "Hi everyone"),
                LyricsLine(4_000L, "Next line"),
                LyricsLine(6_000L, "[Instrumental]"),
            ),
            synced = true,
            source = LyricsSource.LRCLIB,
        )

        val karaoke = lineOnly.withSynthesizedWordTimings()
        val firstWords = karaoke.lines[0].words
        org.junit.Assert.assertNotNull(firstWords)
        assertEquals(2, firstWords!!.size)
        assertEquals("Hi ", firstWords[0].text)
        assertEquals("everyone", firstWords[1].text)
        assertEquals(1_000L, firstWords[0].startTimeMs)
        org.junit.Assert.assertTrue(firstWords[0].endTimeMs > firstWords[0].startTimeMs)
        assertEquals(firstWords[0].endTimeMs, firstWords[1].startTimeMs)
        org.junit.Assert.assertTrue(firstWords[1].endTimeMs <= 4_000L)
        // "everyone" (8 chars) should receive a longer duration than "Hi" (2 chars)
        val dur0 = firstWords[0].endTimeMs - firstWords[0].startTimeMs
        val dur1 = firstWords[1].endTimeMs - firstWords[1].startTimeMs
        org.junit.Assert.assertTrue("Expected '$dur1' > '$dur0'", dur1 > dur0)

        // Last vocal line also gets synthesized words bounded by estimated duration
        val secondWords = karaoke.lines[1].words
        org.junit.Assert.assertNotNull(secondWords)
        assertEquals(2, secondWords!!.size)
        assertEquals(4_000L, secondWords[0].startTimeMs)
        org.junit.Assert.assertTrue(secondWords[1].endTimeMs > 4_000L)

        // Instrumental tag stays without word timings
        assertNull(karaoke.lines[2].words)
    }

    @Test fun `withSynthesizedWordTimings preserves genuine provider words and ignores plain lyrics`() {
        val genuineWords = listOf(
            LyricsWord(1_000L, 1_300L, "Exact "),
            LyricsWord(1_300L, 2_000L, "timing"),
        )
        val mixed = SyncedLyrics(
            lines = listOf(
                LyricsLine(1_000L, "Exact timing", words = genuineWords),
                LyricsLine(3_000L, "Synthesized line"),
            ),
            synced = true,
            source = LyricsSource.LRCLIB,
        )

        val result = mixed.withSynthesizedWordTimings()
        assertEquals(genuineWords, result.lines[0].words)
        org.junit.Assert.assertNotNull(result.lines[1].words)

        val plain = mixed.copy(synced = false, lines = listOf(LyricsLine(-1L, "Plain only")))
        assertNull(plain.withSynthesizedWordTimings().lines[0].words)
    }
}
