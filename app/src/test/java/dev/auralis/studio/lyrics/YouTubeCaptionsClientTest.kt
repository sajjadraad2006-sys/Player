package dev.auralis.studio.lyrics

import dev.auralis.studio.core.model.LyricsLine
import dev.auralis.studio.core.model.LyricsSource
import dev.auralis.studio.core.model.SyncedLyrics
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeCaptionsClientTest {

    @Test
    fun parseCaptionsPayload_parsesJson3WithWordOffsetsAndStripsNoise() {
        val client = YouTubeCaptionsClient()
        try {
            val payload = """
                {
                  "events": [
                    { "tStartMs": 1000, "segs": [ { "utf8": "[Music]" } ] },
                    { "tStartMs": 5000, "segs": [
                      { "utf8": "Hello", "tOffsetMs": 0 },
                      { "utf8": " world", "tOffsetMs": 450 }
                    ] },
                    { "tStartMs": 5100, "segs": [
                      { "utf8": "Hello", "tOffsetMs": 0 },
                      { "utf8": " world", "tOffsetMs": 450 }
                    ] }
                  ]
                }
            """.trimIndent()

            val lines = client.parseCaptionsPayload(payload)
            assertEquals(1, lines.size)
            assertEquals(5000L, lines[0].timeMs)
            assertEquals("Hello world", lines[0].text)
            assertTrue(lines[0].hasWordTiming)
            assertEquals(5000L, lines[0].words!![0].startTimeMs)
            assertEquals(5450L, lines[0].words!![1].startTimeMs)
        } finally {
            client.close()
        }
    }

    @Test
    fun parseCaptionsPayload_parsesSrv3XmlWithWordSegments() {
        val client = YouTubeCaptionsClient()
        try {
            val srv3 = """
                <timedtext format="3">
                  <body>
                    <p t="2500" d="3000"><s t="0">First</s><s t="400"> line</s></p>
                    <p t="6000" d="2000">Second line</p>
                  </body>
                </timedtext>
            """.trimIndent()

            val lines = client.parseCaptionsPayload(srv3)
            assertEquals(2, lines.size)
            assertEquals(2500L, lines[0].timeMs)
            assertEquals("First line", lines[0].text)
            assertTrue(lines[0].hasWordTiming)
            assertEquals(2900L, lines[0].words!![1].startTimeMs)
            assertEquals(6000L, lines[1].timeMs)
            assertEquals("Second line", lines[1].text)
        } finally {
            client.close()
        }
    }

    @Test
    fun parseCaptionsPayload_parsesWebVttAndDeduplicatesRollingLines() {
        val client = YouTubeCaptionsClient()
        try {
            val vtt = """
                WEBVTT

                00:00:04.200 --> 00:00:07.000
                <c>Line one</c>

                00:00:05.000 --> 00:00:08.000
                Line one

                00:01:02.500 --> 00:01:05.000
                Line two &#39;quoted&#39;
            """.trimIndent()

            val lines = client.parseCaptionsPayload(vtt)
            assertEquals(2, lines.size)
            assertEquals(4200L, lines[0].timeMs)
            assertEquals("Line one", lines[0].text)
            assertEquals(62500L, lines[1].timeMs)
            assertEquals("Line two 'quoted'", lines[1].text)
        } finally {
            client.close()
        }
    }

    @Test
    fun extractLyricsFromDescription_ignoresCreditsAndExtractsCleanLyrics() {
        val client = YouTubeCaptionsClient()
        try {
            val desc = """
                كلمات: الشاعر أحمد
                ألحان: الملحن سعيد
                كلمات الأغنية:
                يا غايب عن عيوني
                قلبي معاك دايما
                والشوق مالي ليلي
                واسمك على لساني
                Follow us on Instagram
            """.trimIndent()

            val lines = client.extractLyricsFromDescription(desc)
            assertEquals(4, lines.size)
            assertFalse(lines.any { it.contains("الشاعر") || it.contains("الملحن") })
            assertEquals("يا غايب عن عيوني", lines.first())
        } finally {
            client.close()
        }
    }

    @Test
    fun selectBestCaptionTrack_prefersManualOverAsrAndMatchesLanguage() {
        val client = YouTubeCaptionsClient()
        try {
            val captionsJson = """
                [
                  { "baseUrl": "https://yt/asr_ar", "languageCode": "ar", "kind": "asr" },
                  { "baseUrl": "https://yt/manual_en", "languageCode": "en" },
                  { "baseUrl": "https://yt/manual_ar", "languageCode": "ar" }
                ]
            """.trimIndent()
            val arr = Json.parseToJsonElement(captionsJson).jsonArray

            val arTrack = client.selectBestCaptionTrack(arr, preferArabic = true)
            assertNotNull(arTrack)
            assertEquals("https://yt/manual_ar", arTrack!!.baseUrl)

            val enTrack = client.selectBestCaptionTrack(arr, preferArabic = false)
            assertNotNull(enTrack)
            assertEquals("https://yt/manual_en", enTrack!!.baseUrl)
        } finally {
            client.close()
        }
    }

    @Test
    fun syncedLyricsOffsetBounds_supportWideDelayAndAdvance() {
        assertTrue(SyncedLyrics.MIN_OFFSET_MS <= -60_000L)
        assertTrue(SyncedLyrics.MAX_OFFSET_MS >= 60_000L)

        val lyrics = SyncedLyrics(
            lines = listOf(LyricsLine(70_000L, "Chorus")),
            synced = true,
            source = LyricsSource.LRCLIB,
            offsetMs = -45_000L,
        )
        assertEquals(0, lyrics.activeIndex(25_000L))
        assertEquals(25_000L, lyrics.seekPositionFor(lyrics.lines[0]))
    }
}
