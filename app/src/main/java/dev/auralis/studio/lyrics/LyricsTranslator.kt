package dev.auralis.studio.lyrics

import android.util.Log
import dev.auralis.studio.core.model.LyricsLine
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.ConnectionPool
import java.util.concurrent.TimeUnit

/**
 * Universal lyrics & transcript translator engine.
 * Provides parallelized, rate-limit-aware translation into Arabic or other target languages
 * using keep-alive HTTP connection pooling.
 */
object LyricsTranslator {
    private const val TAG = "LyricsTranslator"
    private const val DEFAULT_CHUNK_SIZE = 30
    private const val MAX_CONCURRENT_REQUESTS = 4
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val requestSemaphore = Semaphore(MAX_CONCURRENT_REQUESTS)

    private val client by lazy {
        HttpClient(OkHttp) {
            engine {
                config {
                    connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
                    retryOnConnectionFailure(true)
                }
            }
            install(HttpTimeout) {
                requestTimeoutMillis = 8_000L
                connectTimeoutMillis = 4_000L
                socketTimeoutMillis = 8_000L
            }
        }
    }

    suspend fun translateText(
        text: String,
        targetLang: String = "ar",
        clientOverride: HttpClient? = null,
    ): String? = withContext(Dispatchers.IO) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return@withContext null
        if (targetLang == "ar" && LyricsMetadataNormalizer.isArabic(trimmed)) return@withContext null
        if (trimmed.startsWith("[") && trimmed.endsWith("]")) return@withContext null

        val activeClient = clientOverride ?: client
        requestSemaphore.withPermit {
            repeat(2) { attempt ->
                try {
                    val response = activeClient.get("https://translate.googleapis.com/translate_a/single") {
                        parameter("client", "gtx")
                        parameter("sl", "auto")
                        parameter("tl", targetLang)
                        parameter("dt", "t")
                        parameter("q", trimmed)
                    }
                    if (response.status == HttpStatusCode.TooManyRequests && attempt == 0) {
                        delay(250L)
                        return@repeat
                    }
                    if (!response.status.isSuccess()) return@withContext null

                    return@withContext parseTranslationBody(response.bodyAsText())
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    if (attempt == 0) {
                        delay(150L)
                    } else {
                        Log.w(TAG, "Translation error for '${trimmed.take(40)}': ${e.message}")
                    }
                }
            }
            null
        }
    }

    /**
     * Translates [lines] in parallel batches of 30 while preserving exact order and timestamps.
     */
    suspend fun translateLines(
        lines: List<LyricsLine>,
        targetLang: String = "ar",
        clientOverride: HttpClient? = null,
    ): List<LyricsLine> = withContext(Dispatchers.IO) {
        if (lines.isEmpty()) return@withContext emptyList()

        val chunks = lines.chunked(DEFAULT_CHUNK_SIZE)
        coroutineScope {
            chunks.map { chunk ->
                async {
                    translateChunk(chunk, targetLang, clientOverride)
                }
            }.awaitAll().flatten()
        }
    }

    /**
     * Translates a list of raw text cues/paragraphs in parallel batches, returning one entry per input.
     */
    suspend fun translateTexts(
        texts: List<String>,
        targetLang: String = "ar",
        clientOverride: HttpClient? = null,
    ): List<String?> = withContext(Dispatchers.IO) {
        if (texts.isEmpty()) return@withContext emptyList()
        val asLines = texts.map { LyricsLine(timeMs = -1L, text = it) }
        translateLines(asLines, targetLang, clientOverride).map { it.translation }
    }

    private suspend fun translateChunk(
        chunk: List<LyricsLine>,
        targetLang: String,
        clientOverride: HttpClient?,
    ): List<LyricsLine> {
        val untranslatedIndices = mutableListOf<Int>()
        val textsToTranslate = mutableListOf<String>()

        chunk.forEachIndexed { index, line ->
            if (line.translation.isNullOrBlank() &&
                line.text.isNotBlank() &&
                !(line.text.startsWith("[") && line.text.endsWith("]")) &&
                !(targetLang == "ar" && LyricsMetadataNormalizer.isArabic(line.text))
            ) {
                untranslatedIndices.add(index)
                textsToTranslate.add(line.text.replace("\n", " "))
            }
        }

        if (textsToTranslate.isEmpty()) return chunk

        val joinedQuery = textsToTranslate.joinToString("\n")
        val translatedBatch = translateText(joinedQuery, targetLang, clientOverride)
        val translatedLines = if (!translatedBatch.isNullOrBlank()) {
            translatedBatch.split("\n").map { it.trim() }
        } else {
            emptyList()
        }

        return chunk.mapIndexed { idx, line ->
            val pos = untranslatedIndices.indexOf(idx)
            if (pos >= 0 && pos in translatedLines.indices && translatedLines[pos].isNotBlank()) {
                line.copy(translation = translatedLines[pos])
            } else {
                line
            }
        }
    }

    fun parseTranslationBody(body: String): String? {
        return try {
            val root = json.parseToJsonElement(body)
            if (root !is JsonArray || root.isEmpty()) return null
            val outerArray = root[0] as? JsonArray ?: return null
            val sb = StringBuilder()
            for (segment in outerArray) {
                if (segment is JsonArray && segment.isNotEmpty()) {
                    val part = segment[0].jsonPrimitive.content
                    sb.append(part)
                }
            }
            val res = sb.toString().trim()
            res.ifBlank { null }
        } catch (_: Exception) {
            null
        }
    }
}
