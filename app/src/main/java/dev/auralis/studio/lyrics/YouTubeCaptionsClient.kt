package dev.auralis.studio.lyrics

import android.util.Log
import dev.auralis.studio.core.model.LyricsLine
import dev.auralis.studio.core.model.LyricsSource
import dev.auralis.studio.core.model.LyricsWord
import dev.auralis.studio.core.model.SyncedLyrics
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.online.SearchNormalization
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.util.Locale
import kotlin.math.abs

private const val TAG = "YouTubeCaptions"

/**
 * Robust captions and timed text resolver from YouTube Innertube endpoints.
 * Serves as a high-precision, synced fallback for Arabic, regional, and non-English
 * songs when open databases like LRCLIB have no entry.
 *
 * Strategies:
 * 1. Multi-candidate search targeting official audio, lyrics, and regional queries.
 * 2. VISIONOS Innertube client for official & auto-generated timed captions (ASR).
 * 3. Video description lyrics extraction for songs without closed captions.
 * 4. Automatic Arabic translation via timedtext tlang=ar and Google Translator fallback.
 */
class YouTubeCaptionsClient(httpClient: HttpClient? = null) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val client = httpClient ?: HttpClient(OkHttp) {
        install(ContentNegotiation) {
            json(json)
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 15_000L
            connectTimeoutMillis = 8_000L
            socketTimeoutMillis = 15_000L
        }
    }

    data class CaptionsResult(
        val lyrics: SyncedLyrics,
        val lrcText: String,
        val plainText: String,
        val videoId: String,
    )

    data class CaptionTrackInfo(
        val baseUrl: String,
        val lang: String,
        val isArabic: Boolean,
    )

    /**
     * Fetches the full transcript/captions for a YouTube [videoId] with timestamps/cues.
     * Translation is strictly opt-in ([targetLang] defaults to null).
     * Suitable for Podcast/Audiobook transcript download and offline persistence.
     */
    suspend fun fetchTranscript(
        videoId: String,
        preferArabic: Boolean = false,
        targetLang: String? = null,
        ytDlpCaptionFallback: (suspend (String) -> List<CaptionTrackInfo>)? = null,
    ): CaptionsResult? = withContext(Dispatchers.IO) {
        val cleanId = videoId.trim()
        if (cleanId.isBlank()) return@withContext null

        try {
            // 1. Try timed caption tracks (VISIONOS, IOS, ANDROID_VR, TVHTML5, WEB, watch HTML)
            //    and fall back to yt-dlp subtitle extraction when Innertube/HTML yields nothing.
            val candidateTracks = mutableListOf<CaptionTrackInfo>()
            fetchCaptionTrackInfo(cleanId, preferArabic = preferArabic)?.let { candidateTracks.add(it) }
            if (candidateTracks.isEmpty() && ytDlpCaptionFallback != null) {
                val ytTracks = ytDlpCaptionFallback.invoke(cleanId)
                    .filter { it.baseUrl.isNotBlank() }
                    .sortedWith(
                        compareByDescending<CaptionTrackInfo> { !it.baseUrl.contains("tlang=") }
                            .thenByDescending { if (preferArabic) it.isArabic else it.lang.startsWith("en", true) }
                            .thenByDescending { it.isArabic || it.lang.startsWith("en", true) }
                            .thenByDescending { it.baseUrl.contains("fmt=json3") || it.baseUrl.contains("fmt=srv3") }
                    )
                candidateTracks.addAll(ytTracks.take(4))
            }

            for (trackInfo in candidateTracks) {
                val originalLines = fetchAndParseCaptions(trackInfo.baseUrl)
                if (originalLines.isNotEmpty()) {
                    val shouldTranslate = !targetLang.isNullOrBlank() &&
                        !trackInfo.lang.startsWith(targetLang, ignoreCase = true)
                    val finalLines = if (shouldTranslate) {
                        translateCaptionLines(originalLines, trackInfo.baseUrl, targetLang!!)
                    } else {
                        originalLines
                    }
                    val lrc = toLrc(finalLines)
                    val plain = finalLines.joinToString("\n") { it.text }
                    val syncedLyrics = SyncedLyrics(
                        lines = finalLines,
                        synced = true,
                        source = LyricsSource.YOUTUBE_CAPTIONS,
                    )
                    return@withContext CaptionsResult(syncedLyrics, lrc, plain, cleanId)
                }
            }

            // 2. Fallback: Extract lyrics/transcript from video description
            val descResult = fetchLyricsFromDescription(cleanId)
            if (descResult != null && descResult.lines.isNotEmpty()) {
                val isTargetAr = targetLang.equals("ar", ignoreCase = true)
                val alreadyAr = isTargetAr && LyricsMetadataNormalizer.isArabic(descResult.lines.first().text)
                val finalLines = if (!targetLang.isNullOrBlank() && !alreadyAr) {
                    LyricsTranslator.translateLines(descResult.lines, targetLang)
                } else {
                    descResult.lines
                }
                val lrc = if (descResult.synced) toLrc(finalLines) else ""
                val plain = finalLines.joinToString("\n") { it.text }
                val syncedLyrics = SyncedLyrics(
                    lines = finalLines,
                    synced = descResult.synced,
                    source = LyricsSource.YOUTUBE_CAPTIONS,
                )
                return@withContext CaptionsResult(syncedLyrics, lrc, plain, cleanId)
            }
            null
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "YouTube transcript fetch failed for $cleanId: ${e.message}")
            null
        }
    }

    private suspend fun translateCaptionLines(
        originalLines: List<LyricsLine>,
        baseUrl: String,
        targetLang: String,
    ): List<LyricsLine> {
        return try {
            val translatedUrl = if (baseUrl.contains("tlang=")) {
                baseUrl
            } else {
                val sep = if (baseUrl.contains("?")) "&" else "?"
                "${baseUrl}${sep}tlang=$targetLang"
            }
            val transLines = fetchAndParseCaptions(translatedUrl)
            if (transLines.isNotEmpty()) {
                val matched = originalLines.mapIndexed { idx, orig ->
                    val match = transLines.firstOrNull { abs(it.timeMs - orig.timeMs) < 1200L }
                        ?: transLines.getOrNull(idx)
                    if (match != null && match.text.isNotBlank() && match.text != orig.text) {
                        orig.copy(translation = match.text)
                    } else {
                        orig
                    }
                }
                if (matched.any { it.translation.isNullOrBlank() }) {
                    LyricsTranslator.translateLines(matched, targetLang)
                } else {
                    matched
                }
            } else {
                LyricsTranslator.translateLines(originalLines, targetLang)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to fetch translated captions: ${e.message}")
            LyricsTranslator.translateLines(originalLines, targetLang)
        }
    }

    /**
     * Resolves synced lyrics from YouTube captions or video description for the given track.
     * Translation is strictly opt-in ([translateToArabic] defaults to false).
     */
    suspend fun resolve(track: Track, translateToArabic: Boolean = false): CaptionsResult? = withContext(Dispatchers.IO) {
        try {
            val candidateVideoIds = collectCandidateVideoIds(track)
            if (candidateVideoIds.isEmpty()) return@withContext null
            val preferArabic = LyricsMetadataNormalizer.isArabic(track.title) ||
                LyricsMetadataNormalizer.isArabic(track.artist)
            val targetLang = if (translateToArabic) "ar" else null

            for (videoId in candidateVideoIds) {
                val result = fetchTranscript(videoId, preferArabic = preferArabic, targetLang = targetLang)
                if (result != null) return@withContext result
            }
            null
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "YouTube captions resolution failed for ${track.title}: ${e.message}")
            null
        }
    }

    private suspend fun collectCandidateVideoIds(track: Track): List<String> {
        val candidates = mutableListOf<String>()

        // 1. Exact Video ID from Track URI or Artwork URL
        val uri = track.uri.trim()
        val videoIdRegex = Regex("""^[a-zA-Z0-9_-]{11}$""")
        if (videoIdRegex.matches(uri)) candidates.add(uri)

        val ytWatchRegex = Regex("""(?:youtube\.com/watch\?v=|youtu\.be/|youtube\.com/embed/)([a-zA-Z0-9_-]{11})""")
        ytWatchRegex.find(uri)?.let { candidates.add(it.groupValues[1]) }

        val art = (track.customArtworkUri ?: track.artworkUri).orEmpty()
        val artRegex = Regex("""(?:ytimg\.com/vi/|youtube\.com/vi/)([a-zA-Z0-9_-]{11})""")
        artRegex.find(art)?.let { candidates.add(it.groupValues[1]) }

        // 2. Innertube search queries targeting official video, audio, and lyrics
        val norm = LyricsMetadataNormalizer.normalize(track.title, track.artist)
        val queries = buildList {
            if (norm.artist.isNotBlank()) add("${norm.artist} ${norm.title} official audio")
            if (norm.artist.isNotBlank()) add("${norm.artist} ${norm.title}")
            if (LyricsMetadataNormalizer.isArabic(norm.title)) {
                add("${norm.title} ${norm.artist} كلمات")
                add("${norm.title} كلمات")
            } else {
                add("${norm.artist} ${norm.title} lyrics")
            }
            add(norm.title)
        }.distinct()

        for (q in queries) {
            val vids = searchInnertubeForVideoCandidates(q, track.durationMs, norm.title)
            for (v in vids) {
                if (!candidates.contains(v)) candidates.add(v)
            }
            if (candidates.size >= 4) break
        }

        return candidates.distinct()
    }

    private suspend fun searchInnertubeForVideoCandidates(
        query: String,
        durationMs: Long,
        expectedTitle: String = "",
    ): List<String> {
        val results = mutableListOf<String>()
        try {
            val isAr = LyricsMetadataNormalizer.isArabic(query)
            val payload = buildJsonObject {
                putJsonObject("context") {
                    putJsonObject("client") {
                        put("clientName", "WEB")
                        put("clientVersion", "2.20240901.00.00")
                        put("hl", if (isAr) "ar" else "en")
                        put("gl", if (isAr) "IQ" else "US")
                    }
                }
                put("query", query)
                // Filter strictly to videos to eliminate channel cards
                put("params", "EgIQAQ==")
            }

            val resp = client.post("https://www.youtube.com/youtubei/v1/search") {
                contentType(ContentType.Application.Json)
                setBody(payload.toString())
                header("X-YouTube-Client-Name", "1")
                header("X-YouTube-Client-Version", "2.20240901.00.00")
                header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
            }

            if (!resp.status.isSuccess()) return emptyList()
            val root = json.parseToJsonElement(resp.bodyAsText()).jsonObject

            val contents = root["contents"]?.jsonObject
                ?.get("twoColumnSearchResultsRenderer")?.jsonObject
                ?.get("primaryContents")?.jsonObject
                ?.get("sectionListRenderer")?.jsonObject
                ?.get("contents")?.jsonArray ?: return emptyList()

            for (section in contents) {
                val itemSection = section.jsonObject["itemSectionRenderer"]?.jsonObject
                val items = itemSection?.get("contents")?.jsonArray ?: continue

                for (item in items) {
                    val videoRenderer = item.jsonObject["videoRenderer"]?.jsonObject ?: continue
                    val videoId = videoRenderer["videoId"]?.jsonPrimitive?.contentOrNull ?: continue
                    val videoTitle = videoRenderer["title"]?.jsonObject?.get("runs")?.jsonArray
                        ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                        ?.joinToString("")
                        ?: videoRenderer["title"]?.jsonObject?.get("simpleText")?.jsonPrimitive?.contentOrNull.orEmpty()
                    val lengthText = videoRenderer["lengthText"]?.jsonObject
                        ?.get("simpleText")?.jsonPrimitive?.contentOrNull.orEmpty()
                    val videoDurationMs = parseClock(lengthText)

                    val titleMatches = expectedTitle.isBlank() ||
                        videoTitle.isBlank() ||
                        SearchNormalization.matchRatio(videoTitle, expectedTitle) >= 0.45f
                    val durationMatches = durationMs <= 0 || videoDurationMs <= 0 || abs(durationMs - videoDurationMs) < 50_000L

                    if (titleMatches && (durationMatches || results.isEmpty())) {
                        results.add(videoId)
                        if (results.size >= 3) return results
                    }
                }
            }
        } catch (_: Exception) {}
        return results
    }

    private suspend fun fetchCaptionTrackInfo(videoId: String, preferArabic: Boolean = false): CaptionTrackInfo? {
        // Priority 1: VISIONOS client (bypasses bot checks & exposes complete caption tracks including ASR)
        // Priority 2: ANDROID_VR
        // Priority 3: WEB
        val clientConfigs = listOf(
            ClientConfig(
                name = "VISIONOS",
                version = "1.02",
                clientId = "101",
                ua = "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15",
                deviceMake = "Apple",
                deviceModel = "RealityDevice17,1",
                osName = "visionOS",
                osVersion = "26.5.23O471",
            ),
            ClientConfig(
                name = "ANDROID_VR",
                version = "1.65.10",
                clientId = "28",
                ua = "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
                deviceMake = "Oculus",
                deviceModel = "Quest 3",
                osName = "Android",
                osVersion = "12L",
            ),
            ClientConfig(
                name = "IOS",
                version = "19.29.1",
                clientId = "5",
                ua = "com.google.ios.youtube/19.29.1 (iPhone16,2; U; CPU iOS 17_5_1 like Mac OS X;)",
                deviceMake = "Apple",
                deviceModel = "iPhone16,2",
                osName = "iPhone",
                osVersion = "17.5.1.21F90",
            ),
            ClientConfig(
                name = "TVHTML5",
                version = "7.20240724.13.00",
                clientId = "7",
                ua = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
            ),
            ClientConfig(
                name = "WEB",
                version = "2.20240901.00.00",
                clientId = "1",
                ua = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
            ),
        )

        for (cfg in clientConfigs) {
            try {
                val payload = buildJsonObject {
                    put("videoId", videoId)
                    putJsonObject("context") {
                        putJsonObject("client") {
                            put("clientName", cfg.name)
                            put("clientVersion", cfg.version)
                            put("hl", if (preferArabic) "ar" else "en")
                            put("gl", if (preferArabic) "IQ" else "US")
                            cfg.deviceMake?.let { put("deviceMake", it) }
                            cfg.deviceModel?.let { put("deviceModel", it) }
                            cfg.osName?.let { put("osName", it) }
                            cfg.osVersion?.let { put("osVersion", it) }
                        }
                    }
                }

                val resp = client.post("https://www.youtube.com/youtubei/v1/player") {
                    contentType(ContentType.Application.Json)
                    setBody(payload.toString())
                    header("X-YouTube-Client-Name", cfg.clientId)
                    header("X-YouTube-Client-Version", cfg.version)
                    header("User-Agent", cfg.ua)
                }

                if (!resp.status.isSuccess()) continue
                val root = json.parseToJsonElement(resp.bodyAsText()).jsonObject
                val captions = root["captions"]?.jsonObject
                    ?.get("playerCaptionsTracklistRenderer")?.jsonObject
                    ?.get("captionTracks")?.jsonArray ?: continue

                if (captions.isEmpty()) continue

                val bestTrack = selectBestCaptionTrack(captions, preferArabic)
                if (bestTrack != null) return bestTrack
            } catch (_: Exception) {}
        }

        // Fallback: parse captionTracks directly from watch page HTML
        try {
            val watchResp = client.get("https://www.youtube.com/watch?v=$videoId&hl=en") {
                header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
                header("Accept-Language", "en-US,en;q=0.9,ar;q=0.8")
            }
            if (watchResp.status.isSuccess()) {
                val html = watchResp.bodyAsText()
                val match = Regex("\"captionTracks\"\\s*:\\s*(\\[.*?\\])").find(html)
                val rawArray = match?.groupValues?.getOrNull(1)
                if (!rawArray.isNullOrBlank()) {
                    val captions = json.parseToJsonElement(rawArray).jsonArray
                    if (captions.isNotEmpty()) {
                        val bestTrack = selectBestCaptionTrack(captions, preferArabic)
                        if (bestTrack != null) return bestTrack
                    }
                }
            }
        } catch (_: Exception) {}

        return null
    }

    internal fun selectBestCaptionTrack(captions: JsonArray, preferArabic: Boolean): CaptionTrackInfo? {
        var best: CaptionTrackInfo? = null
        var bestRank = Int.MIN_VALUE

        for (item in captions) {
            val obj = item.jsonObject
            val baseUrl = obj["baseUrl"]?.jsonPrimitive?.contentOrNull ?: continue
            val lang = obj["languageCode"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val kind = obj["kind"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val isAsr = kind.equals("asr", ignoreCase = true)
            val isAr = lang.startsWith("ar", ignoreCase = true)
            val isEn = lang.startsWith("en", ignoreCase = true)

            val rank = (if (!isAsr) 100 else 0) +
                when {
                    preferArabic && isAr -> 50
                    !preferArabic && isEn -> 30
                    isAr -> 20
                    isEn -> 10
                    else -> 0
                }
            if (rank > bestRank) {
                bestRank = rank
                best = CaptionTrackInfo(baseUrl, lang, isArabic = isAr)
            }
        }
        return best
    }

    private data class ClientConfig(
        val name: String,
        val version: String,
        val clientId: String,
        val ua: String,
        val deviceMake: String? = null,
        val deviceModel: String? = null,
        val osName: String? = null,
        val osVersion: String? = null,
    )

    private data class DescriptionLyricsResult(val lines: List<LyricsLine>, val synced: Boolean)

    private suspend fun fetchLyricsFromDescription(videoId: String): DescriptionLyricsResult? {
        return try {
            val payload = buildJsonObject {
                put("videoId", videoId)
                putJsonObject("context") {
                    putJsonObject("client") {
                        put("clientName", "WEB")
                        put("clientVersion", "2.20240901.00.00")
                        put("hl", "ar")
                        put("gl", "IQ")
                    }
                }
            }

            val resp = client.post("https://www.youtube.com/youtubei/v1/player") {
                contentType(ContentType.Application.Json)
                setBody(payload.toString())
                header("X-YouTube-Client-Name", "1")
                header("X-YouTube-Client-Version", "2.20240901.00.00")
                header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
            }

            if (!resp.status.isSuccess()) return null
            val root = json.parseToJsonElement(resp.bodyAsText()).jsonObject
            val desc = root["videoDetails"]?.jsonObject?.get("shortDescription")?.jsonPrimitive?.contentOrNull.orEmpty()
            if (desc.isBlank()) return null

            val rawLines = extractLyricsFromDescription(desc)
            if (rawLines.size < 4) return null

            // Check if description actually contains real timestamps on >= 4 lines
            val timestampRe = Regex("""^\[?(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?\]?\s+(.+)$""")
            val timedLines = rawLines.mapNotNull { line ->
                timestampRe.matchEntire(line)?.let { m ->
                    val min = m.groupValues[1].toLongOrNull() ?: return@let null
                    val sec = m.groupValues[2].toLongOrNull() ?: return@let null
                    val fracStr = m.groupValues[3]
                    val fracMs = when (fracStr.length) {
                        0 -> 0L
                        1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                        2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                        else -> fracStr.take(3).toLongOrNull() ?: 0L
                    }
                    val text = m.groupValues[4].trim()
                    if (text.isBlank() || sec >= 60L) null
                    else LyricsLine(timeMs = (min * 60L + sec) * 1000L + fracMs, text = text)
                }
            }
            if (timedLines.size >= 4) {
                return DescriptionLyricsResult(timedLines.sortedBy { it.timeMs }, synced = true)
            }

            // Plain description lyrics — keep timeMs = -1L and synced = false (never invent timestamps)
            DescriptionLyricsResult(rawLines.map { LyricsLine(timeMs = -1L, text = it) }, synced = false)
        } catch (_: Exception) {
            null
        }
    }

    internal fun extractLyricsFromDescription(description: String): List<String> {
        val creditLineRe = Regex(
            """^(?:كلمات\s*[:：]|الحان\s*[:：]|ألحان\s*[:：]|توزيع\s*[:：]|مكس|ماستر|اخراج|إخراج|غناء\s*[:：]|Directed\s+by|Produced\s+by|Written\s+by|Composed\s+by|Arranged\s+by|Mixed\s+by|Mastered\s+by)""",
            RegexOption.IGNORE_CASE,
        )
        val patterns = listOf(
            Regex("""(?:Lyrics|كلمات|الكلمات|كلمات الأغنية|كلمات اغنية|Song Lyrics)\s*[:|：|\-|–]?\s*\n+(.*?)(?=\n+\s*(?:Digital Stores|Digital Platforms|Listen & Download|Follow|للاستماع|منصة|لتحميل|اشترك|Subscribe|Connect|Produced|Directed|Social Media|Copyright|\(C\)|\xA9|http|\Z))""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)),
            Regex("""(?:Lyrics|كلمات|الكلمات|كلمات الأغنية)\s*[:|：|\-|–]?\s*\n?(.*?)(?=\n+\s*(?:Follow|اشترك|Subscribe|Copyright|\(C\)|\xA9|http|\Z))""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)),
        )
        for (pat in patterns) {
            val m = pat.find(description)
            if (m != null) {
                val raw = m.groupValues[1].trim()
                val lines = raw.lines().map { it.trim() }.filter { it.isNotBlank() }
                val valid = lines.filter { line ->
                    !line.startsWith("http", ignoreCase = true) &&
                    !line.startsWith("•") &&
                    !line.startsWith("#") &&
                    !creditLineRe.containsMatchIn(line) &&
                    line.length in 2..150
                }
                if (valid.size >= 4) return valid
            }
        }
        return emptyList()
    }

    private suspend fun fetchAndParseCaptions(captionUrl: String): List<LyricsLine> {
        val candidateUrls = buildList {
            if (captionUrl.contains("fmt=")) {
                add(captionUrl)
            } else {
                val sep = if (captionUrl.contains("?")) "&" else "?"
                add("${captionUrl}${sep}fmt=json3")
                add(captionUrl)
                add("${captionUrl}${sep}fmt=vtt")
            }
        }
        for (url in candidateUrls) {
            val resp = runCatching { client.get(url) }.getOrNull() ?: continue
            if (!resp.status.isSuccess()) continue
            val text = resp.bodyAsText()
            if (text.isBlank()) continue
            val parsed = parseCaptionsPayload(text)
            if (parsed.isNotEmpty()) return parsed
        }
        return emptyList()
    }

    internal fun parseCaptionsPayload(payload: String): List<LyricsLine> {
        val trimmed = payload.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (trimmed.startsWith("{")) {
            val jsonLines = parseJson3Captions(trimmed)
            if (jsonLines.isNotEmpty()) return jsonLines
        }
        if (trimmed.startsWith("WEBVTT", ignoreCase = true)) {
            val vttLines = parseVttCaptions(trimmed)
            if (vttLines.isNotEmpty()) return vttLines
        }
        val xmlLines = parseXmlCaptions(trimmed)
        if (xmlLines.isNotEmpty()) return xmlLines
        return parseVttCaptions(trimmed)
    }

    internal fun parseJson3Captions(jsonText: String): List<LyricsLine> {
        return try {
            val root = json.parseToJsonElement(jsonText).jsonObject
            val events = root["events"]?.jsonArray ?: return emptyList()
            val lines = mutableListOf<LyricsLine>()

            for (event in events) {
                val obj = event.jsonObject
                val timeMs = obj["tStartMs"]?.jsonPrimitive?.longOrNull ?: continue
                val segs = obj["segs"]?.jsonArray ?: continue

                val sb = StringBuilder()
                val rawWords = mutableListOf<LyricsWord>()
                var explicitOffsets = 0
                for (seg in segs) {
                    val segObj = seg.jsonObject
                    val s = segObj["utf8"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    sb.append(s)
                    val offsetMs = segObj["tOffsetMs"]?.jsonPrimitive?.longOrNull
                    val cleanedSeg = cleanCaptionLine(s)
                    if (offsetMs != null && cleanedSeg.isNotBlank()) {
                        explicitOffsets++
                        rawWords.add(LyricsWord(startTimeMs = timeMs + offsetMs, endTimeMs = -1L, text = "$cleanedSeg "))
                    }
                }

                val lineText = cleanCaptionLine(sb.toString())
                if (lineText.isNotBlank()) {
                    val prev = lines.lastOrNull()
                    if (prev != null && prev.text == lineText && abs(prev.timeMs - timeMs) < 300L) {
                        continue
                    }
                    val words = if (explicitOffsets >= 2) {
                        rawWords.mapIndexed { idx, w ->
                            if (idx == rawWords.lastIndex) w.copy(text = w.text.trimEnd()) else w
                        }
                    } else null
                    lines.add(LyricsLine(timeMs = timeMs, text = lineText, words = words))
                }
            }
            lines
        } catch (_: Exception) {
            emptyList()
        }
    }

    internal fun parseXmlCaptions(xmlText: String): List<LyricsLine> {
        val lines = mutableListOf<LyricsLine>()

        // 1. Standard timedtext XML: <text start="1.23" dur="2.0">...</text>
        val textRegex = Regex("""<text\s+[^>]*start="([\d.]+)"[^>]*>(.*?)</text>""", RegexOption.DOT_MATCHES_ALL)
        for (m in textRegex.findAll(xmlText)) {
            val startSec = m.groupValues[1].toDoubleOrNull() ?: continue
            val rawContent = m.groupValues[2].replace(Regex("<[^>]+>"), " ")
            val lineText = cleanCaptionLine(decodeXmlEntities(rawContent))
            if (lineText.isNotBlank()) {
                lines.add(LyricsLine(timeMs = (startSec * 1000).toLong(), text = lineText))
            }
        }
        if (lines.isNotEmpty()) return lines

        // 2. YouTube SRV3 timedtext XML: <p t="1234" d="2000"><s>word</s>...</p>
        val pRegex = Regex("""<p\s+[^>]*t="(\d+)"[^>]*>(.*?)</p>""", RegexOption.DOT_MATCHES_ALL)
        val sRegex = Regex("""<s(?:\s+[^>]*t="(\d+)")?[^>]*>(.*?)</s>""", RegexOption.DOT_MATCHES_ALL)
        for (m in pRegex.findAll(xmlText)) {
            val startMs = m.groupValues[1].toLongOrNull() ?: continue
            val inner = m.groupValues[2]
            val sMatches = sRegex.findAll(inner).toList()
            val words = mutableListOf<LyricsWord>()
            val lineText = if (sMatches.isNotEmpty()) {
                val sb = StringBuilder()
                for (sm in sMatches) {
                    val wordOffset = sm.groupValues[1].toLongOrNull()
                    val segDecoded = decodeXmlEntities(sm.groupValues[2].replace(Regex("<[^>]+>"), ""))
                    sb.append(segDecoded)
                    val segClean = cleanCaptionLine(segDecoded)
                    if (wordOffset != null && segClean.isNotBlank()) {
                        words.add(LyricsWord(startTimeMs = startMs + wordOffset, endTimeMs = -1L, text = "$segClean "))
                    }
                }
                cleanCaptionLine(sb.toString())
            } else {
                cleanCaptionLine(decodeXmlEntities(inner.replace(Regex("<[^>]+>"), " ")))
            }
            if (lineText.isNotBlank()) {
                val finalWords = if (words.size >= 2) {
                    words.mapIndexed { idx, w -> if (idx == words.lastIndex) w.copy(text = w.text.trimEnd()) else w }
                } else null
                lines.add(LyricsLine(timeMs = startMs, text = lineText, words = finalWords))
            }
        }
        return lines
    }

    internal fun parseVttCaptions(vttText: String): List<LyricsLine> {
        val cueTimeRe = Regex("""^(?:(\d+):)?(\d{2}):(\d{2})[.,](\d{3})\s+-->\s+.*$""")
        val inlineWordRe = Regex("""<(?:(\d+):)?(\d{2}):(\d{2})[.,](\d{3})>""")
        val lines = mutableListOf<LyricsLine>()
        var currentTimeMs = -1L
        val currentText = StringBuilder()

        fun parseInlineWords(rawCue: String, cueStartMs: Long): List<LyricsWord>? {
            val matches = inlineWordRe.findAll(rawCue).toList()
            if (matches.isEmpty()) return null
            val rawWords = mutableListOf<LyricsWord>()

            val leading = cleanCaptionLine(decodeXmlEntities(rawCue.substring(0, matches.first().range.first).replace(Regex("<[^>]+>"), "")))
            if (leading.isNotBlank()) {
                rawWords.add(LyricsWord(startTimeMs = cueStartMs, endTimeMs = -1L, text = "$leading "))
            }

            for (i in matches.indices) {
                val m = matches[i]
                val h = m.groupValues[1].toLongOrNull() ?: 0L
                val min = m.groupValues[2].toLongOrNull() ?: 0L
                val s = m.groupValues[3].toLongOrNull() ?: 0L
                val ms = m.groupValues[4].toLongOrNull() ?: 0L
                val wordStartMs = ((h * 3600L + min * 60L + s) * 1000L) + ms

                val segEnd = if (i + 1 < matches.size) matches[i + 1].range.first else rawCue.length
                val segRaw = rawCue.substring(m.range.last + 1, segEnd)
                val segClean = cleanCaptionLine(decodeXmlEntities(segRaw.replace(Regex("<[^>]+>"), "")))
                if (segClean.isNotBlank()) {
                    rawWords.add(LyricsWord(startTimeMs = wordStartMs, endTimeMs = -1L, text = "$segClean "))
                }
            }

            return if (rawWords.size >= 2) {
                rawWords.mapIndexed { idx, w -> if (idx == rawWords.lastIndex) w.copy(text = w.text.trimEnd()) else w }
            } else null
        }

        fun flushCue() {
            if (currentTimeMs >= 0L) {
                val rawCue = currentText.toString()
                val cleaned = cleanCaptionLine(decodeXmlEntities(rawCue.replace(Regex("<[^>]+>"), "")))
                if (cleaned.isNotBlank()) {
                    val prev = lines.lastOrNull()
                    if (prev == null || prev.text != cleaned) {
                        val words = parseInlineWords(rawCue, currentTimeMs)
                        lines.add(LyricsLine(timeMs = currentTimeMs, text = cleaned, words = words))
                    }
                }
            }
            currentTimeMs = -1L
            currentText.setLength(0)
        }

        for (rawLine in vttText.removePrefix("\uFEFF").lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                flushCue()
                continue
            }
            val cueMatch = cueTimeRe.matchEntire(line)
            if (cueMatch != null) {
                flushCue()
                val h = cueMatch.groupValues[1].toLongOrNull() ?: 0L
                val m = cueMatch.groupValues[2].toLongOrNull() ?: 0L
                val s = cueMatch.groupValues[3].toLongOrNull() ?: 0L
                val ms = cueMatch.groupValues[4].toLongOrNull() ?: 0L
                currentTimeMs = ((h * 3600L + m * 60L + s) * 1000L) + ms
            } else if (currentTimeMs >= 0L && !line.startsWith("NOTE", ignoreCase = true)) {
                if (currentText.isNotEmpty()) currentText.append(' ')
                currentText.append(line)
            }
        }
        flushCue()
        return lines
    }

    private fun cleanCaptionLine(raw: String): String {
        var s = raw.replace("\n", " ").trim()
        val noiseTags = listOf("[موسيقى]", "[Music]", "[موسيقي]", "♪", "♫", "[Applause]", "[تصفيق]", "(Music)", "(موسيقى)")
        for (noise in noiseTags) {
            s = s.replace(noise, "", ignoreCase = true)
        }
        return s.replace(Regex("\\s{2,}"), " ").trim()
    }

    private fun decodeXmlEntities(input: String): String {
        var out = input.replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
        out = Regex("""&#(\d+);""").replace(out) { m ->
            m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value
        }
        out = Regex("""&#x([0-9a-fA-F]+);""").replace(out) { m ->
            m.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: m.value
        }
        return out
    }

    private fun parseClock(clock: String): Long {
        if (clock.isBlank()) return 0L
        val parts = clock.trim().split(':').mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            1 -> parts[0] * 1_000L
            2 -> (parts[0] * 60L + parts[1]) * 1_000L
            3 -> (parts[0] * 3600L + parts[1] * 60L + parts[2]) * 1_000L
            else -> 0L
        }
    }

    private fun toLrc(lines: List<LyricsLine>): String {
        return lines.joinToString("\n") { line ->
            val totalSec = line.timeMs / 1000
            val min = totalSec / 60
            val sec = totalSec % 60
            val hundredths = (line.timeMs % 1000) / 10
            val timeTag = String.format(Locale.US, "[%02d:%02d.%02d]", min, sec, hundredths)
            if (!line.translation.isNullOrBlank()) {
                "$timeTag ${line.text} || ${line.translation}"
            } else {
                "$timeTag ${line.text}"
            }
        }
    }

    fun close() {
        client.close()
    }
}
