package dev.auralis.studio.lyrics

import dev.auralis.studio.core.model.LyricsLine
import dev.auralis.studio.core.model.LyricsSource
import dev.auralis.studio.core.model.SyncedLyrics
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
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

    @Test
    fun parseCaptionsPayload_parsesWebVttInlineWordTimestamps() {
        val client = YouTubeCaptionsClient()
        try {
            val vtt = """
                WEBVTT

                00:00:04.200 --> 00:00:07.000
                Hello<00:00:04.700><c> world</c><00:00:05.200><c> today</c>
            """.trimIndent()

            val lines = client.parseCaptionsPayload(vtt)
            assertEquals(1, lines.size)
            assertEquals(4200L, lines[0].timeMs)
            assertEquals("Hello world today", lines[0].text)
            assertTrue(lines[0].hasWordTiming)
            val words = lines[0].words!!
            assertEquals(3, words.size)
            assertEquals("Hello ", words[0].text)
            assertEquals(4200L, words[0].startTimeMs)
            assertEquals("world ", words[1].text)
            assertEquals(4700L, words[1].startTimeMs)
            assertEquals("today", words[2].text)
            assertEquals(5200L, words[2].startTimeMs)
        } finally {
            client.close()
        }
    }

    @Test
    fun fetchTranscript_fetchesVideoIdCaptionsWithoutTranslationByDefault() = runTest {
        val mockClient = HttpClient(MockEngine) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true; isLenient = true })
            }
            engine {
                addHandler { request ->
                    val url = request.url.toString()
                    when {
                        url.contains("/youtubei/v1/player") -> respond(
                            content = """
                                {
                                  "captions": {
                                    "playerCaptionsTracklistRenderer": {
                                      "captionTracks": [
                                        { "baseUrl": "https://example.com/timedtext?v=dQw4w9WgXcQ", "languageCode": "en" }
                                      ]
                                    }
                                  }
                                }
                            """.trimIndent(),
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                        url.contains("example.com/timedtext") -> respond(
                            content = """
                                {
                                  "events": [
                                    { "tStartMs": 1000, "segs": [ { "utf8": "Welcome", "tOffsetMs": 0 }, { "utf8": " listeners", "tOffsetMs": 400 } ] },
                                    { "tStartMs": 3000, "segs": [ { "utf8": "To the podcast" } ] }
                                  ]
                                }
                            """.trimIndent(),
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                        else -> respond("", HttpStatusCode.NotFound)
                    }
                }
            }
        }

        val client = YouTubeCaptionsClient(httpClient = mockClient)
        try {
            val result = client.fetchTranscript("dQw4w9WgXcQ")
            assertNotNull(result)
            assertEquals("dQw4w9WgXcQ", result!!.videoId)
            assertTrue(result.lyrics.synced)
            assertEquals(2, result.lyrics.lines.size)
            assertEquals("Welcome listeners", result.lyrics.lines[0].text)
            assertTrue(result.lyrics.lines[0].hasWordTiming)
            assertEquals("To the podcast", result.lyrics.lines[1].text)
            // Opt-in: no translation unless targetLang is requested
            assertEquals(null, result.lyrics.lines[0].translation)
        } finally {
            client.close()
        }
    }

    @Test
    fun parseYouTubeMusicLyricsJson_handlesTimedAndPlainLyrics() {
        val client = YouTubeCaptionsClient()
        try {
            val plainTimedModel = """
                {
                  "contents": {
                    "elementRenderer": {
                      "newElement": {
                        "type": {
                          "componentType": {
                            "model": {
                              "timedLyricsModel": {
                                "lyricsData": {
                                  "timedLyricsData": [
                                    { "lyricLine": "تملي معاك" },
                                    { "lyricLine": "ولو حتى بعيد عني في قلبي هواك" },
                                    { "lyricLine": "تملي في بالي وفي قلبي ولا بنساك" }
                                  ]
                                }
                              }
                            }
                          }
                        }
                      }
                    }
                  }
                }
            """.trimIndent()
            val plainRes = client.parseYouTubeMusicLyricsJson(plainTimedModel)
            assertNotNull(plainRes)
            assertFalse(plainRes!!.synced)
            assertEquals(3, plainRes.lines.size)
            assertEquals(-1L, plainRes.lines[0].timeMs)

            val syncedModel = """
                {
                  "timedLyricsData": [
                    { "lyricLine": "Line 1", "cueRange": { "startTimeMilliseconds": "1000" } },
                    { "lyricLine": "Line 2", "cueRange": { "startTimeMilliseconds": "4500" } },
                    { "lyricLine": "Line 3", "cueRange": { "startTimeMilliseconds": "8000" } }
                  ]
                }
            """.trimIndent()
            val syncedRes = client.parseYouTubeMusicLyricsJson(syncedModel)
            assertNotNull(syncedRes)
            assertTrue(syncedRes!!.synced)
            assertEquals(4500L, syncedRes.lines[1].timeMs)
        } finally {
            client.close()
        }
    }

    @Test
    fun fetchTranscript_fallsBackToYtDlpWhenInnertubeReturnsEmptyBody() = runTest {
        var ytDlpCalled = false
        val mockClient = HttpClient(MockEngine) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true; isLenient = true })
            }
            engine {
                addHandler { request ->
                    val url = request.url.toString()
                    when {
                        url.contains("/youtubei/v1/player") -> respond(
                            content = """
                                {
                                  "captions": {
                                    "playerCaptionsTracklistRenderer": {
                                      "captionTracks": [
                                        { "baseUrl": "https://example.com/empty", "languageCode": "en" }
                                      ]
                                    }
                                  }
                                }
                            """.trimIndent(),
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                        url.contains("example.com/empty") -> respond("", HttpStatusCode.OK)
                        url.contains("example.com/ytdlp_sub") -> respond(
                            content = """<timedtext format="3"><body><p t="2000">Recovered from yt-dlp</p></body></timedtext>""",
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "application/xml"),
                        )
                        else -> respond("", HttpStatusCode.NotFound)
                    }
                }
            }
        }

        val client = YouTubeCaptionsClient(httpClient = mockClient)
        try {
            val result = client.fetchTranscript(
                videoId = "abc12345678",
                ytDlpCaptionFallback = {
                    ytDlpCalled = true
                    listOf(YouTubeCaptionsClient.CaptionTrackInfo("https://example.com/ytdlp_sub", "en", isArabic = false))
                },
            )
            assertTrue("Expected ytDlpCaptionFallback to run when Innertube body is empty", ytDlpCalled)
            assertNotNull(result)
            assertEquals("Recovered from yt-dlp", result!!.lyrics.lines.first().text)
        } finally {
            client.close()
        }
    }

    @Test
    fun fetchTranscript_prefersYouTubeMusicStudioLyricsOverGarbledAsrWhenEnabled() = runTest {
        val mockClient = HttpClient(MockEngine) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true; isLenient = true })
            }
            engine {
                addHandler { request ->
                    val url = request.url.toString()
                    when {
                        url.contains("/youtubei/v1/player") -> respond(
                            content = """
                                {
                                  "captions": {
                                    "playerCaptionsTracklistRenderer": {
                                      "captionTracks": [
                                        { "baseUrl": "https://example.com/asr", "languageCode": "ar", "kind": "asr" }
                                      ]
                                    }
                                  }
                                }
                            """.trimIndent(),
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                        url.contains("music.youtube.com/youtubei/v1/next") -> respond(
                            content = """
                                {
                                  "contents": {
                                    "singleColumnMusicWatchNextResultsRenderer": {
                                      "tabbedRenderer": {
                                        "watchNextTabbedResultsRenderer": {
                                          "tabs": [
                                            { "tabRenderer": { "title": "Lyrics", "endpoint": { "browseEndpoint": { "browseId": "MPLYt_test" } } } }
                                          ]
                                        }
                                      }
                                    }
                                  }
                                }
                            """.trimIndent(),
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                        url.contains("music.youtube.com/youtubei/v1/browse") -> respond(
                            content = """
                                {
                                  "timedLyricsData": [
                                    { "lyricLine": "ماتت بمحراب عينيكِ ابتهالاتي" },
                                    { "lyricLine": "واستسلمت لرياح اليأس راياتي" },
                                    { "lyricLine": "جفت على بابك الموصود أزمنتي" }
                                  ]
                                }
                            """.trimIndent(),
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                        else -> respond("", HttpStatusCode.NotFound)
                    }
                }
            }
        }

        val client = YouTubeCaptionsClient(httpClient = mockClient)
        try {
            val result = client.fetchTranscript(videoId = "kx7Go4qRnIw", preferArabic = true, preferMusicLyrics = true)
            assertNotNull(result)
            assertEquals("ماتت بمحراب عينيكِ ابتهالاتي", result!!.lyrics.lines.first().text)
        } finally {
            client.close()
        }
    }

    @Test
    fun parseCaptionsPayload_preservesFirstWordWhenSrv3OrJson3OmitsInitialOffset() {
        val client = YouTubeCaptionsClient()
        try {
            val srv3Arabic = """
                <timedtext format="3">
                  <body>
                    <p t="48740" d="8600" w="1"><s>ولو</s><s t="680"> حتى</s><s t="1560"> بعيد</s></p>
                    <p t="18800" d="7160" w="1"><s ac="0">We&#39;re</s><s t="239" ac="0"> no</s><s t="559" ac="0"> strangers</s></p>
                  </body>
                </timedtext>
            """.trimIndent()
            val srv3Lines = client.parseCaptionsPayload(srv3Arabic)
            assertEquals(2, srv3Lines.size)
            assertTrue(srv3Lines[0].hasWordTiming)
            assertEquals(3, srv3Lines[0].words!!.size)
            assertEquals("ولو ", srv3Lines[0].words!![0].text)
            assertEquals(48740L, srv3Lines[0].words!![0].startTimeMs)
            assertEquals("حتى ", srv3Lines[0].words!![1].text)
            assertEquals(49420L, srv3Lines[0].words!![1].startTimeMs)
            assertEquals("بعيد", srv3Lines[0].words!![2].text)

            assertTrue(srv3Lines[1].hasWordTiming)
            assertEquals(3, srv3Lines[1].words!!.size)
            assertEquals("We're ", srv3Lines[1].words!![0].text)
            assertEquals(18800L, srv3Lines[1].words!![0].startTimeMs)
            assertEquals("no ", srv3Lines[1].words!![1].text)
            assertEquals(19039L, srv3Lines[1].words!![1].startTimeMs)

            val json3 = """
                {
                  "events": [
                    { "tStartMs": 12000, "segs": [
                      { "utf8": "Hold" },
                      { "utf8": " on", "tOffsetMs": 300 },
                      { "utf8": " baby", "tOffsetMs": 650 }
                    ] }
                  ]
                }
            """.trimIndent()
            val json3Lines = client.parseCaptionsPayload(json3)
            assertEquals(1, json3Lines.size)
            assertTrue(json3Lines[0].hasWordTiming)
            assertEquals(3, json3Lines[0].words!!.size)
            assertEquals("Hold ", json3Lines[0].words!![0].text)
            assertEquals(12000L, json3Lines[0].words!![0].startTimeMs)
            assertEquals("on ", json3Lines[0].words!![1].text)
            assertEquals(12300L, json3Lines[0].words!![1].startTimeMs)
            assertEquals("baby", json3Lines[0].words!![2].text)
        } finally {
            client.close()
        }
    }
}
