package dev.auralis.studio.lyrics

import android.util.Log
import dev.auralis.studio.core.model.LyricsLine
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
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
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.ConnectionPool
import java.util.concurrent.TimeUnit

/**
 * Universal lyrics & transcript translator engine.
 *
 * Strategy:
 * 1. If a Gemini API key is configured, translates the whole song/transcript in context
 *    using `gemini-3.5-flash-lite` for natural, poetic, idiomatic output with strict JSON
 *    index alignment.
 * 2. Otherwise (or on fallback), detects the dominant source language once across the whole
 *    track, uses Google Translate with strict 1:1 line-alignment verification (recursively
 *    subdividing on newline count mismatch so lines never shift or disappear), and cleans up
 *    well-known broken literal NMT Arabic lyric idioms.
 */
object LyricsTranslator {
    private const val TAG = "LyricsTranslator"
    private const val DEFAULT_CHUNK_SIZE = 30
    private const val GEMINI_CHUNK_SIZE = 80
    private const val MAX_CONCURRENT_REQUESTS = 4
    private const val GEMINI_ENDPOINT =
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"

    @Volatile
    var configuredGeminiApiKey: String = ""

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
                requestTimeoutMillis = 20_000L
                connectTimeoutMillis = 5_000L
                socketTimeoutMillis = 20_000L
            }
        }
    }

    suspend fun translateText(
        text: String,
        targetLang: String = "ar",
        clientOverride: HttpClient? = null,
        sourceLang: String = "auto",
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
                        parameter("sl", sourceLang.ifBlank { "auto" })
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
     * Translates [lines] in context while preserving exact order, count, and timestamps.
     * Uses Gemini poetic translation when an API key is configured, falling back seamlessly
     * to language-locked, alignment-verified Google Translate.
     */
    suspend fun translateLines(
        lines: List<LyricsLine>,
        targetLang: String = "ar",
        clientOverride: HttpClient? = null,
        trackTitle: String? = null,
        trackArtist: String? = null,
        geminiApiKeyOverride: String? = null,
    ): List<LyricsLine> = withContext(Dispatchers.IO) {
        if (lines.isEmpty()) return@withContext emptyList()

        val apiKey = (geminiApiKeyOverride ?: configuredGeminiApiKey).trim()
        val withGemini = if (apiKey.isNotBlank()) {
            translateWithGemini(
                lines = lines,
                targetLang = targetLang,
                apiKey = apiKey,
                trackTitle = trackTitle,
                trackArtist = trackArtist,
                clientOverride = clientOverride,
            )
        } else {
            null
        }

        if (withGemini != null && withGemini.any { !it.translation.isNullOrBlank() }) {
            // Fill any single lines that Gemini skipped (rare) via fallback
            if (withGemini.none { isTranslatable(it, targetLang) }) {
                return@withContext withGemini
            }
            val sourceLang = detectDominantSourceLang(withGemini, targetLang, clientOverride)
            return@withContext translateWithGoogleAligned(withGemini, targetLang, sourceLang, clientOverride)
        }

        val sourceLang = detectDominantSourceLang(lines, targetLang, clientOverride)
        translateWithGoogleAligned(lines, targetLang, sourceLang, clientOverride)
    }

    /**
     * Translates a list of raw text cues/paragraphs in parallel batches, returning one entry per input.
     */
    suspend fun translateTexts(
        texts: List<String>,
        targetLang: String = "ar",
        clientOverride: HttpClient? = null,
        geminiApiKeyOverride: String? = null,
    ): List<String?> = withContext(Dispatchers.IO) {
        if (texts.isEmpty()) return@withContext emptyList()
        val asLines = texts.map { LyricsLine(timeMs = -1L, text = it) }
        translateLines(
            lines = asLines,
            targetLang = targetLang,
            clientOverride = clientOverride,
            geminiApiKeyOverride = geminiApiKeyOverride,
        ).map { it.translation }
    }

    private suspend fun translateWithGoogleAligned(
        lines: List<LyricsLine>,
        targetLang: String,
        sourceLang: String,
        clientOverride: HttpClient?,
    ): List<LyricsLine> {
        val chunks = lines.chunked(DEFAULT_CHUNK_SIZE)
        return coroutineScope {
            chunks.map { chunk ->
                async {
                    translateChunkAligned(chunk, targetLang, sourceLang, clientOverride)
                }
            }.awaitAll().flatten()
        }
    }

    private suspend fun translateChunkAligned(
        chunk: List<LyricsLine>,
        targetLang: String,
        sourceLang: String,
        clientOverride: HttpClient?,
    ): List<LyricsLine> {
        val untranslatedIndices = mutableListOf<Int>()
        val textsToTranslate = mutableListOf<String>()

        chunk.forEachIndexed { index, line ->
            if (isTranslatable(line, targetLang)) {
                untranslatedIndices.add(index)
                textsToTranslate.add(line.text.replace("\n", " ").trim())
            }
        }

        if (textsToTranslate.isEmpty()) return chunk

        val joinedQuery = textsToTranslate.joinToString("\n")
        val translatedBatch = translateText(joinedQuery, targetLang, clientOverride, sourceLang = sourceLang)
        val rawSplit = translatedBatch
            ?.split("\n")
            ?.map { it.trim() }
            ?: emptyList()

        // Strict 1:1 alignment check: if Google merged or split newlines, recursively subdivide
        // so translations never shift onto the wrong lyric line or get silently dropped.
        if (rawSplit.size != textsToTranslate.size && textsToTranslate.size > 1) {
            if (translatedBatch == null) {
                // Transient failure / rate limit: don't fan out into 30 single requests
                return chunk
            }
            val mid = chunk.size / 2
            if (mid in 1 until chunk.size) {
                val left = translateChunkAligned(chunk.subList(0, mid), targetLang, sourceLang, clientOverride)
                val right = translateChunkAligned(chunk.subList(mid, chunk.size), targetLang, sourceLang, clientOverride)
                return left + right
            }
        }

        val translatedLines = if (rawSplit.size == textsToTranslate.size) {
            rawSplit
        } else if (textsToTranslate.size == 1 && !translatedBatch.isNullOrBlank()) {
            listOf(translatedBatch.replace("\n", " ").trim())
        } else {
            emptyList()
        }

        return chunk.mapIndexed { idx, line ->
            val pos = untranslatedIndices.indexOf(idx)
            val candidate = if (pos >= 0 && pos in translatedLines.indices) translatedLines[pos] else ""
            if (candidate.isNotBlank()) {
                val polished = if (targetLang.equals("ar", ignoreCase = true)) {
                    polishLiteralArabic(textsToTranslate[pos], candidate)
                } else {
                    candidate
                }
                line.copy(translation = polished)
            } else {
                line
            }
        }
    }

    private suspend fun translateWithGemini(
        lines: List<LyricsLine>,
        targetLang: String,
        apiKey: String,
        trackTitle: String?,
        trackArtist: String?,
        clientOverride: HttpClient?,
    ): List<LyricsLine>? {
        val translatableEntries = lines.mapIndexedNotNull { idx, line ->
            if (isTranslatable(line, targetLang)) idx to line.text.replace("\n", " ").trim() else null
        }
        if (translatableEntries.isEmpty()) return lines

        val activeClient = clientOverride ?: client
        val results = lines.toMutableList()
        val langDisplay = if (targetLang.equals("ar", ignoreCase = true)) "Arabic" else targetLang
        val songContext = buildString {
            if (!trackTitle.isNullOrBlank()) append("Song: \"$trackTitle\"")
            if (!trackArtist.isNullOrBlank()) {
                if (isNotEmpty()) append(" — ")
                append("Artist: \"$trackArtist\"")
            }
        }

        val chunks = translatableEntries.chunked(GEMINI_CHUNK_SIZE)
        for (chunk in chunks) {
            val payloadArray = buildJsonArray {
                chunk.forEachIndexed { localIdx, (_, text) ->
                    add(
                        buildJsonObject {
                            put("i", localIdx)
                            put("s", text)
                        },
                    )
                }
            }
            val systemInstruction = buildString {
                append("You are an expert literary translator specializing in song lyrics and spoken transcripts into natural, fluent, poetic $langDisplay. ")
                append("Translate each line by MEANING, emotion, and idiom — NEVER word-for-word literal translation. ")
                if (targetLang.equals("ar", ignoreCase = true)) {
                    append("Use clear, expressive Modern Standard Arabic (فصحى معاصرة راقية وطبيعية) that feels singable and authentic, preserving consistent speaker pronouns and gender throughout the song. ")
                }
                append("Translate ALL entries strictly 1-to-1 and return ONLY a JSON array of objects with keys \"i\" (integer index matching input) and \"t\" (translated string). Do not merge, skip, or add lines.")
            }
            val userPrompt = buildString {
                if (songContext.isNotBlank()) appendLine(songContext)
                appendLine("Lines to translate:")
                append(payloadArray.toString())
            }
            val requestBody = buildJsonObject {
                putJsonObject("systemInstruction") {
                    putJsonArray("parts") {
                        add(buildJsonObject { put("text", systemInstruction) })
                    }
                }
                putJsonArray("contents") {
                    add(
                        buildJsonObject {
                            put("role", "user")
                            putJsonArray("parts") {
                                add(buildJsonObject { put("text", userPrompt) })
                            }
                        },
                    )
                }
                putJsonObject("generationConfig") {
                    put("temperature", 0.3)
                    put("responseMimeType", "application/json")
                }
            }

            try {
                val resp = requestSemaphore.withPermit {
                    activeClient.post(GEMINI_ENDPOINT) {
                        header("x-goog-api-key", apiKey)
                        contentType(ContentType.Application.Json)
                        setBody(requestBody.toString())
                    }
                }
                if (!resp.status.isSuccess()) {
                    Log.w(TAG, "Gemini translation HTTP ${resp.status.value}; falling back")
                    return null
                }
                val parsed = parseGeminiTranslationResponse(resp.bodyAsText()) ?: return null
                for ((localIdx, translatedText) in parsed) {
                    val originalEntry = chunk.getOrNull(localIdx) ?: continue
                    val trimmed = translatedText.trim()
                    if (trimmed.isNotBlank()) {
                        val originalIdx = originalEntry.first
                        results[originalIdx] = results[originalIdx].copy(translation = trimmed)
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Gemini translation failed: ${e.message}")
                return null
            }
        }
        return results
    }

    internal fun parseGeminiTranslationResponse(body: String): Map<Int, String>? {
        return try {
            val root = json.parseToJsonElement(body).jsonObject
            val candidateText = root["candidates"]?.jsonArray
                ?.firstOrNull()?.jsonObject
                ?.get("content")?.jsonObject
                ?.get("parts")?.jsonArray
                ?.firstOrNull()?.jsonObject
                ?.get("text")?.jsonPrimitive?.contentOrNull
                ?.trim()
                ?: return null

            val cleaned = candidateText
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val arr = json.parseToJsonElement(cleaned) as? JsonArray ?: return null
            val out = LinkedHashMap<Int, String>(arr.size)
            for (item in arr) {
                val obj = item as? JsonObject ?: continue
                val idx = obj["i"]?.jsonPrimitive?.intOrNull ?: continue
                val text = obj["t"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (text.isNotBlank()) {
                    out[idx] = text
                }
            }
            out.takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }

    internal fun detectDominantSourceLang(
        lines: List<LyricsLine>,
        targetLang: String,
        @Suppress("UNUSED_PARAMETER") clientOverride: HttpClient? = null,
    ): String {
        val sample = lines.asSequence()
            .filter { isTranslatable(it, targetLang) }
            .map { it.text }
            .joinToString(" ")
        if (sample.isBlank()) return "auto"

        val counts = mutableMapOf<String, Int>()
        for (ch in sample) {
            val code = ch.code
            val script = when {
                code in 0xAC00..0xD7AF || code in 0x1100..0x11FF -> "ko"
                code in 0x3040..0x30FF -> "ja"
                code in 0x4E00..0x9FFF -> "zh-CN"
                code in 0x0400..0x04FF -> "ru"
                code in 0x0600..0x06FF -> "ar"
                else -> continue
            }
            counts[script] = (counts[script] ?: 0) + 1
        }
        val dominant = counts.maxByOrNull { it.value }
        if (dominant != null && dominant.value >= 4) {
            return dominant.key
        }
        return "auto"
    }

    internal fun polishLiteralArabic(sourceText: String, translatedText: String): String {
        val src = sourceText.lowercase()
        var out = translatedText.trim()
        for ((srcCue, badAr, goodAr) in LITERAL_ARABIC_REPAIRS) {
            if (src.contains(srcCue) && out.contains(badAr)) {
                out = out.replace(badAr, goodAr)
            }
        }
        return out
    }

    private fun isTranslatable(line: LyricsLine, targetLang: String): Boolean =
        line.translation.isNullOrBlank() &&
            line.text.isNotBlank() &&
            !(line.text.startsWith("[") && line.text.endsWith("]")) &&
            !(targetLang.equals("ar", ignoreCase = true) && LyricsMetadataNormalizer.isArabic(line.text))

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

    private data class LiteralRepair(val sourceCue: String, val badArabic: String, val naturalArabic: String)

    // Narrow, exact repairs for proven ungrammatical/literal Google NMT lyric idioms.
    private val LITERAL_ARABIC_REPAIRS = listOf(
        LiteralRepair("running out of time", "نحن نفاد الوقت", "ينفد منا الوقت"),
        LiteralRepair("run out of time", "نفاد الوقت", "ينفد الوقت"),
        LiteralRepair("drive me crazy", "أنت تقودني إلى الجنون", "تجعلني أجنّ"),
        LiteralRepair("drive me crazy", "تقودني إلى الجنون", "تجعلني أجنّ"),
        LiteralRepair("drives me crazy", "يقودني إلى الجنون", "يجعلني أجنّ"),
        LiteralRepair("hold on, don't let me go", "انتظر، لا تدعني أذهب", "تماسك، لا تتركني"),
        LiteralRepair("don't let me go", "لا تدعني أذهب", "لا تتركني"),
        LiteralRepair("stop believing", "لا تتوقف عن الاعتقاد", "لا تفقد الإيمان"),
        LiteralRepair("lights down low", "أطفئ الأضواء إلى مستوى منخفض", "اخفت الأضواء"),
        LiteralRepair("broke my heart into pieces", "لقد كسرت قلبي إلى قطع", "حطّمت قلبي"),
        LiteralRepair("take it easy", "خذ الأمور ببساطة", "هوّن عليك"),
        LiteralRepair("falling for you", "أنا أقع في حبك", "أهيم بك"),
    )
}
