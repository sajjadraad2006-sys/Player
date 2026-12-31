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
 * Robust captions, timed text, and official YouTube Music lyrics resolver from YouTube Innertube.
 * Serves as a high-precision synced/studio fallback for Arabic, regional, and non-English
 * songs when open databases like LRCLIB have no entry.
 *
 * Strategies:
 * 1. Multi-candidate search targeting official audio, lyrics, and regional queries.
 * 2. ANDROID Innertube player client (verified reliable) with fallback to VISIONOS, ANDROID_VR,
 *    TVHTML5, WEB, watch HTML, and optional yt-dlp subtitle extraction.
 * 3. YouTube Music native lyrics tab (`WEB_REMIX` /next -> `ANDROID_MUSIC` /browse).
 * 4. Video description lyrics extraction (via ANDROID client, falling back to WEB).
 * 5. Opt-in Arabic translation via timedtext tlang=ar and Google Translator fallback.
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
        val isAsr: Boolean = false,
        val userAgent: String? = null,
    )

    /**
     * Fetches the full transcript/captions (or studio YouTube Music lyrics for music tracks)
     * for a YouTube [videoId]. Translation is strictly opt-in ([targetLang] defaults to null).
     * Suitable for both songs and Podcast/Audiobook transcript download.
     */
    suspend fun fetchTranscript(
        videoId: String,
        preferArabic: Boolean = false,
        targetLang: String? = null,
        ytDlpCaptionFallback: (suspend (String) -> List<CaptionTrackInfo>)? = null,
        preferMusicLyrics: Boolean = false,
    ): CaptionsResult? = withContext(Dispatchers.IO) {
        val cleanId = videoId.trim()
        if (cleanId.isBlank()) return@withContext null

        try {
            // 1. Collect candidate timed caption tracks across reliable Innertube clients
            //    (ANDROID first, then VISIONOS, ANDROID_VR, TVHTML5, WEB, watch HTML).
            val candidateTracks = fetchCandidateCaptionTracks(cleanId, preferArabic = preferArabic).toMutableList()

            suspend fun tryTrackList(tracks: List<CaptionTrackInfo>): CaptionsResult? {
                for (trackInfo in tracks) {
                    val originalLines = fetchAndParseCaptions(trackInfo.baseUrl, trackInfo.userAgent)
                    if (originalLines.isNotEmpty()) {
                        val shouldTranslate = !targetLang.isNullOrBlank() &&
                            !trackInfo.lang.startsWith(targetLang, ignoreCase = true)
                        val finalLines = if (shouldTranslate) {
                            translateCaptionLines(originalLines, trackInfo.baseUrl, targetLang!!, trackInfo.userAgent)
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
                        return CaptionsResult(syncedLyrics, lrc, plain, cleanId)
                    }
                }
                return null
            }

            // 1a. Try manual (human-authored) synced captions first — best quality for both songs & podcasts
            val manualTracks = candidateTracks.filterNot { it.isAsr }
            if (manualTracks.isNotEmpty()) {
                tryTrackList(manualTracks)?.let { return@withContext it }
            }

            // 1b. For music tracks, try YouTube Music official studio lyrics before falling back to noisy ASR
            val musicLyricsResult = if (preferMusicLyrics) {
                fetchYouTubeMusicLyrics(cleanId, preferArabic = preferArabic)
            } else null
            if (musicLyricsResult != null && musicLyricsResult.lines.isNotEmpty()) {
                val isTargetAr = targetLang.equals("ar", ignoreCase = true)
                val alreadyAr = isTargetAr && LyricsMetadataNormalizer.isArabic(musicLyricsResult.lines.first().text)
                val finalLines = if (!targetLang.isNullOrBlank() && !alreadyAr) {
                    LyricsTranslator.translateLines(musicLyricsResult.lines, targetLang)
                } else {
                    musicLyricsResult.lines
                }
                val lrc = if (musicLyricsResult.synced) toLrc(finalLines) else ""
                val plain = finalLines.joinToString("\n") { it.text }
                val syncedLyrics = SyncedLyrics(
                    lines = finalLines,
                    synced = musicLyricsResult.synced,
                    source = LyricsSource.YOUTUBE_CAPTIONS,
                )
                return@withContext CaptionsResult(syncedLyrics, lrc, plain, cleanId)
            }

            // 1c. Try remaining (ASR / auto-generated) Innertube caption tracks
            val asrTracks = candidateTracks.filter { it.isAsr }
            if (asrTracks.isNotEmpty()) {
                tryTrackList(asrTracks)?.let { return@withContext it }
            }

            // 1d. Always run yt-dlp subtitle fallback if Innertube tracks were empty OR all failed to fetch/parse
            if (ytDlpCaptionFallback != null) {
                val ytTracks = runCatching { ytDlpCaptionFallback.invoke(cleanId) }.getOrDefault(emptyList())
                    .filter { it.baseUrl.isNotBlank() }
                    .sortedWith(
                        compareByDescending<CaptionTrackInfo> { !it.isAsr }
                            .thenByDescending { !it.baseUrl.contains("tlang=") }
                            .thenByDescending { if (preferArabic) it.isArabic else it.lang.startsWith("en", true) }
                            .thenByDescending { it.isArabic || it.lang.startsWith("en", true) }
                            .thenByDescending { it.baseUrl.contains("fmt=json3") || it.baseUrl.contains("fmt=srv3") }
                    )
                if (ytTracks.isNotEmpty()) {
                    tryTrackList(ytTracks.take(6))?.let { return@withContext it }
                }
            }

            // 1e. If we didn't check YouTube Music lyrics earlier (non-music fallback skipped), check once only for music
            // 2. Fallback: Extract lyrics/transcript from video description (ANDROID client first, then WEB)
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
        userAgent: String? = null,
    ): List<LyricsLine> {
        return try {
            // Prefer LyricsTranslator (Gemini poetic AI when configured, or alignment-verified
            // Google Translate) over YouTube's literal auto-translated ASR timedtext (tlang=).
            val primary = LyricsTranslator.translateLines(originalLines, targetLang)
            if (primary.any { !it.translation.isNullOrBlank() }) {
                return primary
            }
            val translatedUrl = if (baseUrl.contains("tlang=")) {
                baseUrl
            } else {
                val sep = if (baseUrl.contains("?")) "&" else "?"
                "${baseUrl}${sep}tlang=$targetLang"
            }
            val transLines = fetchAndParseCaptions(translatedUrl, userAgent)
            if (transLines.isNotEmpty()) {
                originalLines.mapIndexed { idx, orig ->
                    val match = transLines.firstOrNull { abs(it.timeMs - orig.timeMs) < 1200L }
                        ?: transLines.getOrNull(idx)
                    if (match != null && match.text.isNotBlank() && match.text != orig.text) {
                        orig.copy(translation = match.text)
                    } else {
                        orig
                    }
                }
            } else {
                primary
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Failed to fetch translated captions: ${e.message}")
            LyricsTranslator.translateLines(originalLines, targetLang)
        }
    }

    /**
     * Resolves synced captions or official YouTube Music / description lyrics for the given track.
     * Translation is strictly opt-in ([translateToArabic] defaults to false).
     */
    suspend fun resolve(
        track: Track,
        translateToArabic: Boolean = false,
        ytDlpCaptionFallback: (suspend (String) -> List<CaptionTrackInfo>)? = null,
    ): CaptionsResult? = withContext(Dispatchers.IO) {
        try {
            val candidateVideoIds = collectCandidateVideoIds(track)
            if (candidateVideoIds.isEmpty()) return@withContext null
            val preferArabic = LyricsMetadataNormalizer.isArabic(track.title) ||
                LyricsMetadataNormalizer.isArabic(track.artist)
            val targetLang = if (translateToArabic) "ar" else null
            val isLongForm = track.durationMs > 12 * 60_000L

            var plainFallback: CaptionsResult? = null
            for (videoId in candidateVideoIds) {
                val result = fetchTranscript(
                    videoId = videoId,
                    preferArabic = preferArabic,
                    targetLang = targetLang,
                    ytDlpCaptionFallback = ytDlpCaptionFallback,
                    preferMusicLyrics = !isLongForm,
                )
                if (result != null) {
                    if (result.lyrics.synced) return@withContext result
                    if (plainFallback == null) plainFallback = result
                }
            }
            plainFallback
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

    private suspend fun fetchCandidateCaptionTracks(
        videoId: String,
        preferArabic: Boolean = false,
    ): List<CaptionTrackInfo> {
        // Live-verified priority order:
        // 1. ANDROID (returns status=OK + working srv3/json3 timedtext on music videos where others return LOGIN_REQUIRED)
        // 2. VISIONOS
        // 3. ANDROID_VR
        // 4. TVHTML5
        // 5. WEB
        // 6. Watch page HTML (fallback only — often returns empty timedtext without PO token)
        val clientConfigs = listOf(
            ClientConfig(
                name = "ANDROID",
                version = "20.10.38",
                clientId = "3",
                ua = ANDROID_CLIENT_UA,
                osName = "Android",
                osVersion = "11",
                androidSdkVersion = 30,
            ),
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
                name = "TVHTML5",
                version = "7.20240724.13.00",
                clientId = "7",
                ua = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
            ),
            ClientConfig(
                name = "WEB",
                version = "2.20240901.00.00",
                clientId = "1",
                ua = WEB_CLIENT_UA,
            ),
        )

        val collected = mutableListOf<CaptionTrackInfo>()
        val seenUrls = mutableSetOf<String>()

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
                            cfg.androidSdkVersion?.let { put("androidSdkVersion", it) }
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

                val ranked = rankCaptionTracks(captions, preferArabic, cfg.ua)
                for (t in ranked) {
                    if (seenUrls.add(t.baseUrl)) {
                        collected.add(t)
                    }
                }
                // Stop once we already have a strong manual track from a reliable client
                if (ranked.any { !it.isAsr } && cfg.name == "ANDROID") {
                    break
                }
            } catch (_: Exception) {}
        }

        // Fallback: parse captionTracks directly from watch page HTML
        if (collected.isEmpty()) {
            try {
                val watchResp = client.get("https://www.youtube.com/watch?v=$videoId&hl=en") {
                    header("User-Agent", WEB_CLIENT_UA)
                    header("Accept-Language", "en-US,en;q=0.9,ar;q=0.8")
                }
                if (watchResp.status.isSuccess()) {
                    val html = watchResp.bodyAsText()
                    val match = Regex("\"captionTracks\"\\s*:\\s*(\\[.*?\\])").find(html)
                    val rawArray = match?.groupValues?.getOrNull(1)
                    if (!rawArray.isNullOrBlank()) {
                        val captions = json.parseToJsonElement(rawArray).jsonArray
                        if (captions.isNotEmpty()) {
                            rankCaptionTracks(captions, preferArabic, WEB_CLIENT_UA).forEach { t ->
                                if (seenUrls.add(t.baseUrl)) collected.add(t)
                            }
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        return collected
    }

    internal fun selectBestCaptionTrack(captions: JsonArray, preferArabic: Boolean): CaptionTrackInfo? =
        rankCaptionTracks(captions, preferArabic, userAgent = null).firstOrNull()

    internal fun rankCaptionTracks(
        captions: JsonArray,
        preferArabic: Boolean,
        userAgent: String? = null,
    ): List<CaptionTrackInfo> {
        val ranked = mutableListOf<Pair<Int, CaptionTrackInfo>>()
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
            ranked.add(rank to CaptionTrackInfo(baseUrl, lang, isArabic = isAr, isAsr = isAsr, userAgent = userAgent))
        }
        return ranked.sortedByDescending { it.first }.map { it.second }
    }

    /**
     * Extracts clean studio lyrics directly from YouTube Music (`music.youtube.com/youtubei/v1/next`
     * -> `ANDROID_MUSIC` / `WEB_REMIX` `browse`). Uses real `cueRange` timestamps if provided by
     * YouTube Music; otherwise preserves `timeMs = -1L` and `synced = false`.
     */
    internal suspend fun fetchYouTubeMusicLyrics(
        videoId: String,
        preferArabic: Boolean = false,
    ): DescriptionLyricsResult? {
        return try {
            val nextPayload = buildJsonObject {
                put("videoId", videoId)
                putJsonObject("context") {
                    putJsonObject("client") {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", "1.20241120.01.00")
                        put("hl", if (preferArabic) "ar" else "en")
                        put("gl", if (preferArabic) "IQ" else "US")
                    }
                }
            }
            val nextResp = client.post("https://music.youtube.com/youtubei/v1/next") {
                contentType(ContentType.Application.Json)
                setBody(nextPayload.toString())
                header("X-YouTube-Client-Name", "67")
                header("X-YouTube-Client-Version", "1.20241120.01.00")
                header("Origin", "https://music.youtube.com")
                header("Referer", "https://music.youtube.com/")
                header("User-Agent", WEB_CLIENT_UA)
            }
            if (!nextResp.status.isSuccess()) return null
            val nextRoot = json.parseToJsonElement(nextResp.bodyAsText()).jsonObject
            val tabs = nextRoot["contents"]?.jsonObject
                ?.get("singleColumnMusicWatchNextResultsRenderer")?.jsonObject
                ?.get("tabbedRenderer")?.jsonObject
                ?.get("watchNextTabbedResultsRenderer")?.jsonObject
                ?.get("tabs")?.jsonArray ?: return null

            var browseId: String? = null
            for (tab in tabs) {
                val tr = tab.jsonObject["tabRenderer"]?.jsonObject ?: continue
                val title = tr["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val epId = tr["endpoint"]?.jsonObject
                    ?.get("browseEndpoint")?.jsonObject
                    ?.get("browseId")?.jsonPrimitive?.contentOrNull
                if (!epId.isNullOrBlank() && (title.equals("Lyrics", true) || title == "كلمات" || epId.startsWith("MPLYt"))) {
                    browseId = epId
                    break
                }
            }
            val targetBrowseId = browseId ?: return null

            // 1. Try ANDROID_MUSIC browse (returns structured timedLyricsData lines, with cueRange when available)
            val androidBrowsePayload = buildJsonObject {
                put("browseId", targetBrowseId)
                putJsonObject("context") {
                    putJsonObject("client") {
                        put("clientName", "ANDROID_MUSIC")
                        put("clientVersion", "7.27.52")
                        put("androidSdkVersion", 34)
                        put("osName", "Android")
                        put("osVersion", "14")
                        put("hl", if (preferArabic) "ar" else "en")
                        put("gl", if (preferArabic) "IQ" else "US")
                    }
                }
            }
            val amResp = runCatching {
                client.post("https://music.youtube.com/youtubei/v1/browse") {
                    contentType(ContentType.Application.Json)
                    setBody(androidBrowsePayload.toString())
                    header("X-YouTube-Client-Name", "21")
                    header("X-YouTube-Client-Version", "7.27.52")
                    header("User-Agent", ANDROID_MUSIC_UA)
                }
            }.getOrNull()
            if (amResp != null && amResp.status.isSuccess()) {
                val parsed = parseYouTubeMusicLyricsJson(amResp.bodyAsText())
                if (parsed != null && parsed.lines.isNotEmpty()) return parsed
            }

            // 2. Fallback to WEB_REMIX browse (musicDescriptionShelfRenderer)
            val webBrowsePayload = buildJsonObject {
                put("browseId", targetBrowseId)
                putJsonObject("context") {
                    putJsonObject("client") {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", "1.20241120.01.00")
                        put("hl", if (preferArabic) "ar" else "en")
                        put("gl", if (preferArabic) "IQ" else "US")
                    }
                }
            }
            val webResp = runCatching {
                client.post("https://music.youtube.com/youtubei/v1/browse") {
                    contentType(ContentType.Application.Json)
                    setBody(webBrowsePayload.toString())
                    header("X-YouTube-Client-Name", "67")
                    header("X-YouTube-Client-Version", "1.20241120.01.00")
                    header("Origin", "https://music.youtube.com")
                    header("Referer", "https://music.youtube.com/")
                    header("User-Agent", WEB_CLIENT_UA)
                }
            }.getOrNull()
            if (webResp != null && webResp.status.isSuccess()) {
                val parsed = parseYouTubeMusicLyricsJson(webResp.bodyAsText())
                if (parsed != null && parsed.lines.isNotEmpty()) return parsed
            }
            null
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        }
    }

    internal fun parseYouTubeMusicLyricsJson(rawJson: String): DescriptionLyricsResult? {
        return try {
            val root = json.parseToJsonElement(rawJson)
            val timedArray = findJsonKey(root, "timedLyricsData") as? JsonArray
            if (timedArray != null && timedArray.isNotEmpty()) {
                val lines = mutableListOf<LyricsLine>()
                var syncedCount = 0
                for (item in timedArray) {
                    val obj = item as? JsonObject ?: continue
                    val rawLine = obj["lyricLine"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    if (rawLine.isBlank()) continue
                    val startMs = obj["cueRange"]?.jsonObject
                        ?.get("startTimeMilliseconds")?.jsonPrimitive?.contentOrNull?.toLongOrNull()
                    if (startMs != null && startMs >= 0L) {
                        syncedCount++
                        lines.add(LyricsLine(timeMs = startMs, text = rawLine))
                    } else {
                        lines.add(LyricsLine(timeMs = -1L, text = rawLine))
                    }
                }
                if (lines.size >= 3) {
                    val isSynced = syncedCount >= lines.size / 2 && syncedCount >= 3
                    return DescriptionLyricsResult(
                        lines = if (isSynced) lines.filter { it.timeMs >= 0L }.sortedBy { it.timeMs } else lines.map { it.copy(timeMs = -1L) },
                        synced = isSynced,
                    )
                }
            }

            val shelf = findJsonKey(root, "musicDescriptionShelfRenderer") as? JsonObject
            val descRuns = shelf?.get("description")?.jsonObject?.get("runs")?.jsonArray
            val plainText = descRuns?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }?.joinToString("").orEmpty()
            if (plainText.isNotBlank()) {
                val cleanLines = plainText.lines()
                    .map { it.trim() }
                    .filter { it.isNotBlank() && !it.startsWith("Source:", true) }
                if (cleanLines.size >= 3) {
                    return DescriptionLyricsResult(
                        lines = cleanLines.map { LyricsLine(timeMs = -1L, text = it) },
                        synced = false,
                    )
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun findJsonKey(element: JsonElement, key: String): JsonElement? {
        return when (element) {
            is JsonObject -> {
                if (element.containsKey(key)) return element[key]
                for (value in element.values) {
                    findJsonKey(value, key)?.let { return it }
                }
                null
            }
            is JsonArray -> {
                for (item in element) {
                    findJsonKey(item, key)?.let { return it }
                }
                null
            }
            else -> null
        }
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
        val androidSdkVersion: Int? = null,
    )

    internal data class DescriptionLyricsResult(val lines: List<LyricsLine>, val synced: Boolean)

    private suspend fun fetchLyricsFromDescription(videoId: String): DescriptionLyricsResult? {
        val clients = listOf(
            ClientConfig(
                name = "ANDROID",
                version = "20.10.38",
                clientId = "3",
                ua = ANDROID_CLIENT_UA,
                osName = "Android",
                osVersion = "11",
                androidSdkVersion = 30,
            ),
            ClientConfig(
                name = "WEB",
                version = "2.20240901.00.00",
                clientId = "1",
                ua = WEB_CLIENT_UA,
            ),
        )
        for (cfg in clients) {
            val desc = runCatching {
                val payload = buildJsonObject {
                    put("videoId", videoId)
                    putJsonObject("context") {
                        putJsonObject("client") {
                            put("clientName", cfg.name)
                            put("clientVersion", cfg.version)
                            put("hl", "ar")
                            put("gl", "IQ")
                            cfg.osName?.let { put("osName", it) }
                            cfg.osVersion?.let { put("osVersion", it) }
                            cfg.androidSdkVersion?.let { put("androidSdkVersion", it) }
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
                if (!resp.status.isSuccess()) return@runCatching ""
                val root = json.parseToJsonElement(resp.bodyAsText()).jsonObject
                root["videoDetails"]?.jsonObject?.get("shortDescription")?.jsonPrimitive?.contentOrNull.orEmpty()
            }.getOrDefault("")
            if (desc.isBlank()) continue

            val rawLines = extractLyricsFromDescription(desc)
            if (rawLines.size < 4) continue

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
            return DescriptionLyricsResult(rawLines.map { LyricsLine(timeMs = -1L, text = it) }, synced = false)
        }
        return null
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

    private suspend fun fetchAndParseCaptions(captionUrl: String, userAgent: String? = null): List<LyricsLine> {
        val candidateUrls = buildList {
            if (captionUrl.contains("fmt=")) {
                add(captionUrl)
            } else {
                val sep = if (captionUrl.contains("?")) "&" else "?"
                add(captionUrl)
                add("${captionUrl}${sep}fmt=srv3")
                add("${captionUrl}${sep}fmt=json3")
                add("${captionUrl}${sep}fmt=vtt")
            }
        }.distinct()
        for (url in candidateUrls) {
            val resp = runCatching {
                client.get(url) {
                    if (!userAgent.isNullOrBlank()) {
                        header("User-Agent", userAgent)
                    }
                }
            }.getOrNull() ?: continue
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
                var hasExplicitOffset = false
                var lastOffsetMs = 0L
                for (seg in segs) {
                    val segObj = seg.jsonObject
                    val s = segObj["utf8"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    sb.append(s)
                    val offsetMs = segObj["tOffsetMs"]?.jsonPrimitive?.longOrNull
                    if (offsetMs != null) {
                        hasExplicitOffset = true
                        lastOffsetMs = offsetMs
                    }
                    val cleanedSeg = cleanCaptionLine(s)
                    if (cleanedSeg.isNotBlank()) {
                        val effectiveOffset = offsetMs ?: lastOffsetMs
                        rawWords.add(LyricsWord(startTimeMs = timeMs + effectiveOffset, endTimeMs = -1L, text = "$cleanedSeg "))
                    }
                }

                val lineText = cleanCaptionLine(sb.toString())
                if (lineText.isNotBlank()) {
                    val prev = lines.lastOrNull()
                    if (prev != null && prev.text == lineText && abs(prev.timeMs - timeMs) < 300L) {
                        continue
                    }
                    val words = if (hasExplicitOffset && rawWords.size >= 2) {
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
        val sRegex = Regex("""<s(?:\s+[^>]*\bt="(\d+)")?[^>]*>(.*?)</s>""", RegexOption.DOT_MATCHES_ALL)
        for (m in pRegex.findAll(xmlText)) {
            val startMs = m.groupValues[1].toLongOrNull() ?: continue
            val inner = m.groupValues[2]
            val sMatches = sRegex.findAll(inner).toList()
            val words = mutableListOf<LyricsWord>()
            var hasExplicitOffset = false
            var lastOffsetMs = 0L
            val lineText = if (sMatches.isNotEmpty()) {
                val sb = StringBuilder()
                for (sm in sMatches) {
                    val wordOffset = sm.groupValues[1].toLongOrNull()
                    if (wordOffset != null) {
                        hasExplicitOffset = true
                        lastOffsetMs = wordOffset
                    }
                    val segDecoded = decodeXmlEntities(sm.groupValues[2].replace(Regex("<[^>]+>"), ""))
                    sb.append(segDecoded)
                    val segClean = cleanCaptionLine(segDecoded)
                    if (segClean.isNotBlank()) {
                        val effectiveOffset = wordOffset ?: lastOffsetMs
                        words.add(LyricsWord(startTimeMs = startMs + effectiveOffset, endTimeMs = -1L, text = "$segClean "))
                    }
                }
                cleanCaptionLine(sb.toString())
            } else {
                cleanCaptionLine(decodeXmlEntities(inner.replace(Regex("<[^>]+>"), " ")))
            }
            if (lineText.isNotBlank()) {
                val finalWords = if (hasExplicitOffset && words.size >= 2) {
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
        val noiseTags = listOf(
            "[موسيقى]", "[Music]", "[موسيقي]", "[Music playing]", "[Singing]",
            "[RINGING SOUND]", "[♪♪♪]", "♪", "♫", "[Applause]", "[تصفيق]",
            "(Music)", "(موسيقى)", "[音乐开始播放]", "[음악]", "[Cheering]",
        )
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

    companion object {
        private const val ANDROID_CLIENT_UA = "com.google.android.youtube/20.10.38 (Linux; U; Android 11) gzip"
        private const val ANDROID_MUSIC_UA = "com.google.android.apps.youtube.music/7.27.52 (Linux; U; Android 14; en_US) gzip"
        private const val WEB_CLIENT_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
    }
}
