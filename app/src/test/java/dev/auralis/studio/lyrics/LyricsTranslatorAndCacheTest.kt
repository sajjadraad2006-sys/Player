package dev.auralis.studio.lyrics

import dev.auralis.studio.core.model.LyricsLine
import dev.auralis.studio.core.model.LyricsSource
import dev.auralis.studio.core.model.SyncedLyrics
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger

class LyricsTranslatorAndCacheTest {

    @Test
    fun translateLines_parallelizesBatchesAndPreservesOrder() = runTest {
        val activeConcurrent = AtomicInteger(0)
        val maxConcurrent = AtomicInteger(0)
        val callCount = AtomicInteger(0)

        val mockClient = HttpClient(MockEngine) {
            engine {
                addHandler { request ->
                    callCount.incrementAndGet()
                    val now = activeConcurrent.incrementAndGet()
                    maxConcurrent.updateAndGet { prev -> maxOf(prev, now) }
                    try {
                        delay(40)
                        val query = request.url.parameters["q"].orEmpty()
                        val translated = query.lines().joinToString("\n") { "AR:$it" }
                        val escaped = translated.replace("\"", "\\\"").replace("\n", "\\n")
                        respond(
                            content = """[[["$escaped","src",null,null,10]],null,"en"]""",
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    } finally {
                        activeConcurrent.decrementAndGet()
                    }
                }
            }
        }

        val lines = (1..65).map { idx ->
            LyricsLine(timeMs = idx * 1000L, text = "Line $idx")
        }

        try {
            val result = LyricsTranslator.translateLines(lines, targetLang = "ar", clientOverride = mockClient)
            assertEquals(65, result.size)
            assertEquals(3, callCount.get()) // 30 + 30 + 5 = 3 batches
            assertTrue("Expected parallel batch execution, maxConcurrent=${maxConcurrent.get()}", maxConcurrent.get() >= 2)
            assertEquals("AR:Line 1", result[0].translation)
            assertEquals("AR:Line 31", result[30].translation)
            assertEquals("AR:Line 65", result[64].translation)
        } finally {
            mockClient.close()
        }
    }

    @Test
    fun translateTexts_translatesListAndHandlesPartialRateLimit() = runTest {
        val mockClient = HttpClient(MockEngine) {
            engine {
                addHandler { request ->
                    val query = request.url.parameters["q"].orEmpty()
                    if (query.contains("FAIL_BATCH")) {
                        respond(
                            content = "Rate limited",
                            status = HttpStatusCode.TooManyRequests,
                            headers = headersOf(HttpHeaders.ContentType, "text/plain"),
                        )
                    } else {
                        val translated = query.lines().joinToString("\n") { "TR:$it" }
                        val escaped = translated.replace("\"", "\\\"").replace("\n", "\\n")
                        respond(
                            content = """[[["$escaped","src",null,null,10]],null,"en"]""",
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    }
                }
            }
        }

        try {
            val texts = (1..30).map { "First $it" } + listOf("FAIL_BATCH")
            val result = LyricsTranslator.translateTexts(texts, targetLang = "ar", clientOverride = mockClient)
            assertEquals(31, result.size)
            assertEquals("TR:First 1", result[0])
            assertNull(result[30])
        } finally {
            mockClient.close()
        }
    }

    @Test
    fun translationCache_persistsToDiskAndReloadsInstantlyWithoutNetwork() {
        val tempDir = Files.createTempDirectory("lyrics_trans_cache_test").toFile()
        try {
            val sourceLyrics = SyncedLyrics(
                lines = listOf(
                    LyricsLine(1_000L, "Hello world"),
                    LyricsLine(2_000L, "Second line"),
                ),
                synced = true,
                source = LyricsSource.LRCLIB,
            )
            val translated = sourceLyrics.copy(
                lines = listOf(
                    sourceLyrics.lines[0].copy(translation = "مرحبا بالعالم"),
                    sourceLyrics.lines[1].copy(translation = "السطر الثاني"),
                ),
            )

            val cache1 = LyricsTranslationCache(tempDir)
            assertNull(cache1.get("track-123", "ar", sourceLyrics.lines))

            cache1.put("track-123", "ar", translated.lines)

            // Same instance: in-memory hit
            val memHit = cache1.get("track-123", "ar", sourceLyrics.lines)
            assertNotNull(memHit)
            assertEquals("مرحبا بالعالم", memHit!![0].translation)
            assertEquals("السطر الثاني", memHit[1].translation)

            // Fresh instance (simulates app restart): disk hit with zero network
            val cache2 = LyricsTranslationCache(tempDir)
            val diskHit = cache2.get("track-123", "ar", sourceLyrics.lines)
            assertNotNull(diskHit)
            assertEquals("مرحبا بالعالم", diskHit!![0].translation)
            assertEquals("السطر الثاني", diskHit[1].translation)

            // Different language or changed source text misses cleanly
            assertNull(cache2.get("track-123", "fr", sourceLyrics.lines))
            assertNull(cache2.get("track-123", "ar", listOf(LyricsLine(1_000L, "Changed"))))

            // Clear removes both memory and disk entries
            cache2.clear("track-123")
            assertNull(cache2.get("track-123", "ar", sourceLyrics.lines))
            assertFalse(tempDir.listFiles()?.any { it.isFile } == true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun translateLines_subdividesWhenGoogleMergesNewlines() = runTest {
        val mockClient = HttpClient(MockEngine) {
            engine {
                addHandler { request ->
                    val q = request.url.parameters["q"].orEmpty()
                    val inputLines = q.lines()
                    val bodyText = if (inputLines.size > 1) {
                        // Simulate Google dropping a newline inside multi-line batch
                        "MERGED_BAD_LINE"
                    } else {
                        "OK:${inputLines.first()}"
                    }
                    respond(
                        content = """[[["$bodyText","src",null,null,10]],null,"en"]""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            }
        }
        try {
            val lines = listOf(
                LyricsLine(1000L, "One"),
                LyricsLine(2000L, "Two"),
                LyricsLine(3000L, "Three"),
            )
            val result = LyricsTranslator.translateLines(lines, targetLang = "ar", clientOverride = mockClient)
            assertEquals("OK:One", result[0].translation)
            assertEquals("OK:Two", result[1].translation)
            assertEquals("OK:Three", result[2].translation)
        } finally {
            mockClient.close()
        }
    }

    @Test
    fun translateLines_usesGeminiPoeticJsonWhenApiKeyConfigured() = runTest {
        var sawGeminiHeader = false
        val mockClient = HttpClient(MockEngine) {
            engine {
                addHandler { request ->
                    sawGeminiHeader = request.headers["x-goog-api-key"] == "test-key"
                    respond(
                        content = """{"candidates":[{"content":{"parts":[{"text":"[{\"i\":0,\"t\":\"تجعلني أجنّ\"},{\"i\":1,\"t\":\"ينفد منا الوقت\"}]"}]}}]}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            }
        }
        try {
            val lines = listOf(
                LyricsLine(1000L, "You drive me crazy"),
                LyricsLine(2000L, "We're running out of time"),
            )
            val res = LyricsTranslator.translateLines(
                lines = lines,
                targetLang = "ar",
                clientOverride = mockClient,
                trackTitle = "Sample",
                trackArtist = "Artist",
                geminiApiKeyOverride = "test-key",
            )
            assertTrue(sawGeminiHeader)
            assertEquals("تجعلني أجنّ", res[0].translation)
            assertEquals("ينفد منا الوقت", res[1].translation)
        } finally {
            mockClient.close()
        }
    }

    @Test
    fun polishLiteralArabic_andMultiKeyCachePersistence() {
        assertEquals(
            "ينفد منا الوقت",
            LyricsTranslator.polishLiteralArabic("We're running out of time", "نحن نفاد الوقت"),
        )
        assertEquals(
            "تجعلني أجنّ",
            LyricsTranslator.polishLiteralArabic("You drive me crazy", "أنت تقودني إلى الجنون"),
        )

        val tempDir = Files.createTempDirectory("lyrics_trans_multikey_test").toFile()
        try {
            val lines = listOf(LyricsLine(1000L, "Hello world  ", translation = "مرحباً بالعالم"))
            val cache1 = LyricsTranslationCache(tempDir)
            cache1.putAll(listOf("yt:abc12345678", "identity:artist - title"), "ar", lines)

            val cache2 = LyricsTranslationCache(tempDir)
            // Hit using identity key even if stream URL changed and trailing whitespace differed
            val hit = cache2.getFirst(
                listOf("yt:different99", "identity:artist - title"),
                "ar",
                listOf(LyricsLine(1000L, "Hello world")),
            )
            assertNotNull(hit)
            assertEquals("مرحباً بالعالم", hit!![0].translation)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
