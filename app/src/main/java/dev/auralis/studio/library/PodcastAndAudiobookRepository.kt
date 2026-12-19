package dev.auralis.studio.library

import android.content.Context
import dev.auralis.studio.core.model.LyricsLine
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.lyrics.LyricsTranslator
import dev.auralis.studio.lyrics.YouTubeCaptionsClient
import dev.auralis.studio.online.CanonicalRecording
import dev.auralis.studio.online.OnlineTrack
import dev.auralis.studio.online.ProviderResult
import dev.auralis.studio.online.UnifiedTrackMerger
import dev.auralis.studio.online.YouTubeCatalogProvider
import dev.auralis.studio.resolver.engine.ChaquopyYtDlpEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

enum class PodcastKind {
    PODCAST,
    VIDEO_PODCAST,
    LECTURE,
    AUDIOBOOK,
}

enum class PodcastPlaybackMode {
    AUDIO_ONLY,
    VIDEO,
}

enum class PodcastCategory(
    val id: String,
    val displayName: String,
    val query: String,
    val kind: PodcastKind,
    val isAudiobook: Boolean = false,
) {
    TECHNOLOGY("technology", "Technology", "technology podcast full episode", PodcastKind.VIDEO_PODCAST, false),
    HISTORY("history", "History", "history documentary podcast full episode", PodcastKind.PODCAST, false),
    STORYTELLING("storytelling", "Storytelling", "storytelling podcast full episode", PodcastKind.PODCAST, false),
    SELF_GROWTH("self_growth", "Self-Growth", "self improvement lecture podcast", PodcastKind.LECTURE, false),
    ARABIC_PODCASTS("arabic_podcasts", "Arabic Podcasts", "بودكاست عربي حلقة كاملة", PodcastKind.VIDEO_PODCAST, false),
    ENGLISH_AUDIOBOOKS("english_audiobooks", "English Audiobooks", "full audiobook english", PodcastKind.AUDIOBOOK, true),
    ARABIC_AUDIOBOOKS("arabic_audiobooks", "Arabic Audiobooks", "كتاب صوتي كامل عربي", PodcastKind.AUDIOBOOK, true),
    CLASSIC_AUDIOBOOKS("classic_audiobooks", "Classics & Fiction", "classic literature full audiobook", PodcastKind.AUDIOBOOK, true);

    companion object {
        val podcastCategories: List<PodcastCategory> get() = entries.filter { !it.isAudiobook }
        val audiobookCategories: List<PodcastCategory> get() = entries.filter { it.isAudiobook }
    }
}

@Serializable
data class PodcastChapter(
    val title: String,
    val startMs: Long,
)

@Serializable
data class EpisodePlaybackState(
    val episodeId: String,
    val positionMs: Long,
    val durationMs: Long,
    val completed: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

data class OfflineEpisodeTranscript(
    val mediaId: String,
    val videoId: String,
    val language: String = "en",
    val targetLang: String? = null,
    val lines: List<LyricsLine> = emptyList(),
    val plainText: String = "",
    val translatedPlainText: String? = null,
    val savedAtMs: Long = System.currentTimeMillis(),
    val localAudioPath: String? = null,
)

@Serializable
private data class PersistedTranscriptLine(
    val timeMs: Long,
    val text: String,
    val translation: String? = null,
)

@Serializable
private data class PersistedTranscriptFile(
    val mediaId: String,
    val videoId: String,
    val language: String = "en",
    val targetLang: String? = null,
    val lines: List<PersistedTranscriptLine> = emptyList(),
    val plainText: String = "",
    val translatedPlainText: String? = null,
    val savedAtMs: Long = System.currentTimeMillis(),
    val localAudioPath: String? = null,
)

data class PodcastEpisode(
    val id: String,
    val videoId: String,
    val title: String,
    val author: String,
    val description: String = "",
    val durationMs: Long = 0L,
    val artworkUrl: String = "",
    val sourceUrl: String = "",
    val category: PodcastCategory = PodcastCategory.TECHNOLOGY,
    val kind: PodcastKind = category.kind,
    val isVideoAvailable: Boolean = true,
    val chapters: List<PodcastChapter> = emptyList(),
    val resumePositionMs: Long = 0L,
    val hasOfflineTranscript: Boolean = false,
    val hasTranslatedTranscript: Boolean = false,
    val localAudioPath: String? = null,
    val canonicalRecording: CanonicalRecording? = null,
)

@Serializable
private data class ResumePositionsStore(
    val items: Map<String, EpisodePlaybackState> = emptyMap(),
)

@Serializable
private data class ChaptersStore(
    val items: Map<String, List<PodcastChapter>> = emptyMap(),
)

/**
 * Repository for curated & personalized Podcasts, Video Podcasts, Lectures, and Audiobooks.
 *
 * Persists episode resume positions, chapters, and downloaded transcripts + translations
 * atomically in [storageDir] so they remain available offline across app restarts.
 */
class PodcastAndAudiobookRepository(
    private val storageDir: File,
    private val youtubeCatalog: YouTubeCatalogProvider? = null,
    private val captionsFetcher: suspend (Track, Boolean) -> YouTubeCaptionsClient.CaptionsResult? = { track, translateToArabic ->
        val vid = extractYouTubeIdFromUri(track.uri)
        if (vid.isNotBlank()) {
            YouTubeCaptionsClient().fetchTranscript(
                videoId = vid,
                preferArabic = translateToArabic,
                targetLang = if (translateToArabic) "ar" else null,
            )
        } else {
            YouTubeCaptionsClient().resolve(track, translateToArabic = translateToArabic)
        }
    },
    private val translator: suspend (List<LyricsLine>, String) -> List<LyricsLine> = { lines, targetLang ->
        LyricsTranslator.translateLines(lines, targetLang)
    },
) {
    constructor(
        context: Context,
        youtubeCatalog: YouTubeCatalogProvider?,
    ) : this(
        storageDir = File(context.filesDir, "podcasts"),
        youtubeCatalog = youtubeCatalog,
        captionsFetcher = { track, translateToArabic ->
            val vid = extractYouTubeIdFromUri(track.uri)
            val ytClient = YouTubeCaptionsClient()
            if (vid.isNotBlank()) {
                ytClient.fetchTranscript(
                    videoId = vid,
                    preferArabic = translateToArabic,
                    targetLang = if (translateToArabic) "ar" else null,
                    ytDlpCaptionFallback = { id ->
                        extractCaptionsViaYtDlp(context, id)
                    },
                )
            } else {
                ytClient.resolve(track, translateToArabic = translateToArabic)
            }
        },
    )

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    private val stateMutex = Mutex()
    private val transcriptsDir = File(storageDir, "transcripts")
    private val resumeFile = File(storageDir, "resume_positions.json")
    private val chaptersFile = File(storageDir, "chapters.json")

    @Volatile
    private var resumeCache: MutableMap<String, EpisodePlaybackState>? = null

    @Volatile
    private var chaptersCache: MutableMap<String, List<PodcastChapter>>? = null

    private val refreshCounter = java.util.concurrent.atomic.AtomicInteger(0)

    suspend fun fetchCategoryEpisodes(
        category: PodcastCategory,
        page: Int = 0,
        limit: Int = 20,
        forceRefresh: Boolean = false,
    ): List<PodcastEpisode> = withContext(Dispatchers.IO) {
        val catalog = youtubeCatalog ?: return@withContext emptyList()
        val queries = rotatedQueriesFor(category, forceRefresh)
        val collected = mutableListOf<PodcastEpisode>()
        val seenIds = mutableSetOf<String>()
        for (q in queries) {
            if (collected.size >= limit) break
            val result = catalog.search(q, page)
            if (result is ProviderResult.Success) {
                val enriched = enrichEpisodes(result.data, category, category.kind)
                for (ep in enriched) {
                    if (seenIds.add(ep.videoId)) {
                        collected.add(ep)
                        if (collected.size >= limit) break
                    }
                }
            }
        }
        collected
    }

    private fun rotatedQueriesFor(category: PodcastCategory, forceRefresh: Boolean): List<String> {
        val tick = if (forceRefresh) refreshCounter.incrementAndGet() else refreshCounter.get()
        val variants = when (category) {
            PodcastCategory.TECHNOLOGY -> listOf(
                "technology podcast full episode 2026",
                "latest tech AI podcast episode",
                "software engineering podcast interview",
            )
            PodcastCategory.HISTORY -> listOf(
                "history documentary podcast full episode",
                "world history podcast new episode",
                "ancient history storytelling podcast",
            )
            PodcastCategory.STORYTELLING -> listOf(
                "storytelling podcast full episode",
                "true stories documentary podcast 2026",
                "mystery storytelling podcast episode",
            )
            PodcastCategory.SELF_GROWTH -> listOf(
                "self improvement podcast full episode 2026",
                "psychology mindset podcast interview",
                "productivity habits lecture podcast",
            )
            PodcastCategory.ARABIC_PODCASTS -> listOf(
                "بودكاست عربي حلقة جديدة 2026",
                "بودكاست عربي حوار كامل",
                "أفضل بودكاست عربي ثقافي وتقني",
            )
            PodcastCategory.ENGLISH_AUDIOBOOKS -> listOf(
                "full audiobook english unabridged",
                "bestselling audiobook full length",
                "philosophy psychology full audiobook",
            )
            PodcastCategory.ARABIC_AUDIOBOOKS -> listOf(
                "كتاب صوتي كامل عربي",
                "رواية صوتية كاملة باللغة العربية",
                "ملخص وكتاب صوتي عربي كامل",
            )
            PodcastCategory.CLASSIC_AUDIOBOOKS -> listOf(
                "classic literature full audiobook",
                "sherlock holmes full audiobook",
                "classic fiction audiobook unabridged",
            )
        }
        val primary = if (tick == 0) category.query else variants[kotlin.math.abs(tick) % variants.size]
        val secondary = if (tick == 0) variants[0] else category.query
        return listOf(primary, secondary).distinct()
    }

    suspend fun fetchPersonalizedRecommendations(
        recentTopics: List<String> = emptyList(),
        historyTitles: List<String> = emptyList(),
        limit: Int = 20,
    ): List<PodcastEpisode> = withContext(Dispatchers.IO) {
        val catalog = youtubeCatalog ?: return@withContext emptyList()
        val tick = refreshCounter.incrementAndGet()
        val freshSeeds = listOf(
            "latest podcast episode 2026",
            "بودكاست عربي جديد 2026",
            "trending science tech podcast full",
            "popular audiobook full english",
        )
        val rotatedFresh = freshSeeds[kotlin.math.abs(tick) % freshSeeds.size]
        val queries = buildList {
            recentTopics.filter { it.isNotBlank() }.take(3).forEach { topic ->
                add("$topic podcast latest")
            }
            historyTitles.filter { it.isNotBlank() }.take(2).forEach { title ->
                add("$title podcast episode")
            }
            add(rotatedFresh)
            if (size < 2) {
                add(PodcastCategory.TECHNOLOGY.query)
                add(PodcastCategory.ARABIC_PODCASTS.query)
            }
        }.distinct()

        val collected = mutableListOf<PodcastEpisode>()
        val seenVideoIds = mutableSetOf<String>()
        for (query in queries) {
            if (collected.size >= limit) break
            val result = catalog.search(query, page = 0)
            if (result is ProviderResult.Success) {
                val category = inferCategoryFromQuery(query)
                val enriched = enrichEpisodes(result.data, category, category.kind)
                for (ep in enriched) {
                    if (seenVideoIds.add(ep.videoId)) {
                        collected.add(ep)
                        if (collected.size >= limit) break
                    }
                }
            }
        }
        collected
    }

    suspend fun searchEpisodes(
        query: String,
        category: PodcastCategory? = null,
        page: Int = 0,
        limit: Int = 25,
    ): List<PodcastEpisode> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            return@withContext if (category != null) fetchCategoryEpisodes(category, page, limit) else emptyList()
        }
        val catalog = youtubeCatalog ?: return@withContext emptyList()
        val effectiveCategory = category ?: inferCategoryFromQuery(trimmed)
        val searchQuery = when {
            category == PodcastCategory.ENGLISH_AUDIOBOOKS && !trimmed.contains("audiobook", ignoreCase = true) ->
                "$trimmed audiobook"
            category == PodcastCategory.ARABIC_PODCASTS && !trimmed.contains("بودكاست") ->
                "$trimmed بودكاست"
            category != null && !trimmed.contains("podcast", ignoreCase = true) && !trimmed.contains("lecture", ignoreCase = true) ->
                "$trimmed podcast"
            else -> trimmed
        }
        val result = catalog.search(searchQuery, page)
        if (result !is ProviderResult.Success) return@withContext emptyList()
        enrichEpisodes(result.data.take(limit), effectiveCategory, effectiveCategory.kind)
    }

    suspend fun saveResumePosition(
        episodeId: String,
        positionMs: Long,
        durationMs: Long,
        completed: Boolean = false,
    ) = withContext(Dispatchers.IO) {
        if (episodeId.isBlank()) return@withContext
        stateMutex.withLock {
            val map = loadResumeCacheLocked()
            map[episodeId] = EpisodePlaybackState(
                episodeId = episodeId,
                positionMs = positionMs.coerceAtLeast(0L),
                durationMs = durationMs.coerceAtLeast(0L),
                completed = completed,
                updatedAtMs = System.currentTimeMillis(),
            )
            writeAtomicJson(resumeFile, json.encodeToString(ResumePositionsStore(map.toMap())))
        }
    }

    suspend fun getResumePosition(episodeId: String): EpisodePlaybackState? = withContext(Dispatchers.IO) {
        if (episodeId.isBlank()) return@withContext null
        stateMutex.withLock {
            loadResumeCacheLocked()[episodeId]
        }
    }

    suspend fun getAllResumePositions(): Map<String, EpisodePlaybackState> = withContext(Dispatchers.IO) {
        stateMutex.withLock {
            loadResumeCacheLocked().toMap()
        }
    }

    suspend fun saveChapters(
        episodeId: String,
        chapters: List<PodcastChapter>,
    ) = withContext(Dispatchers.IO) {
        if (episodeId.isBlank()) return@withContext
        stateMutex.withLock {
            val map = loadChaptersCacheLocked()
            map[episodeId] = chapters.sortedBy { it.startMs }
            writeAtomicJson(chaptersFile, json.encodeToString(ChaptersStore(map.toMap())))
        }
    }

    suspend fun getChapters(episodeId: String): List<PodcastChapter> = withContext(Dispatchers.IO) {
        if (episodeId.isBlank()) return@withContext emptyList()
        stateMutex.withLock {
            loadChaptersCacheLocked()[episodeId].orEmpty()
        }
    }

    /**
     * Fetches YouTube captions/subtitles for [episode], optionally translates them into
     * [translateToLang], and persists the result permanently on disk linked to [episode.id]
     * and optional [localAudioPath] so it remains 100% available offline across restarts.
     */
    suspend fun downloadAndPersistTranscript(
        episode: PodcastEpisode,
        translateToLang: String? = null,
        localAudioPath: String? = episode.localAudioPath,
    ): OfflineEpisodeTranscript? = withContext(Dispatchers.IO) {
        val watchUrl = episode.sourceUrl.ifBlank {
            "https://www.youtube.com/watch?v=${episode.videoId}"
        }
        val probeTrack = Track(
            id = -1L,
            uri = watchUrl,
            title = episode.title,
            artist = episode.author,
            durationMs = episode.durationMs,
        )

        val wantArabicInline = translateToLang.equals("ar", ignoreCase = true)
        val captions = captionsFetcher(probeTrack, wantArabicInline)
        val rawLines = captions?.lyrics?.lines.orEmpty()
        if (rawLines.isEmpty()) return@withContext null

        val finalLines = if (!translateToLang.isNullOrBlank() && rawLines.any { it.translation.isNullOrBlank() }) {
            translator(rawLines, translateToLang)
        } else {
            rawLines
        }

        val plainText = captions?.plainText?.takeIf { it.isNotBlank() }
            ?: finalLines.joinToString("\n") { it.text }
        val translatedPlain = finalLines
            .mapNotNull { it.translation?.takeIf(String::isNotBlank) }
            .takeIf { it.isNotEmpty() }
            ?.joinToString("\n")

        val transcript = OfflineEpisodeTranscript(
            mediaId = episode.id,
            videoId = episode.videoId,
            language = "auto",
            targetLang = translateToLang?.takeIf { it.isNotBlank() },
            lines = finalLines,
            plainText = plainText,
            translatedPlainText = translatedPlain,
            savedAtMs = System.currentTimeMillis(),
            localAudioPath = localAudioPath,
        )

        persistTranscriptToDisk(transcript)
        transcript
    }

    suspend fun loadOfflineTranscript(mediaId: String): OfflineEpisodeTranscript? = withContext(Dispatchers.IO) {
        if (mediaId.isBlank()) return@withContext null
        val file = transcriptFileFor(mediaId)
        if (!file.exists()) return@withContext null
        runCatching {
            val dto = json.decodeFromString<PersistedTranscriptFile>(file.readText())
            OfflineEpisodeTranscript(
                mediaId = dto.mediaId,
                videoId = dto.videoId,
                language = dto.language,
                targetLang = dto.targetLang,
                lines = dto.lines.map { LyricsLine(timeMs = it.timeMs, text = it.text, translation = it.translation) },
                plainText = dto.plainText,
                translatedPlainText = dto.translatedPlainText,
                savedAtMs = dto.savedAtMs,
                localAudioPath = dto.localAudioPath,
            )
        }.getOrNull()
    }

    suspend fun linkTranscriptToLocalFile(
        mediaId: String,
        localAudioPath: String,
    ): OfflineEpisodeTranscript? = withContext(Dispatchers.IO) {
        val existing = loadOfflineTranscript(mediaId) ?: return@withContext null
        val updated = existing.copy(localAudioPath = localAudioPath)
        persistTranscriptToDisk(updated)
        updated
    }

    fun buildLongFormDownloadRequest(
        episode: PodcastEpisode,
        directUrl: String,
        headers: Map<String, String> = emptyMap(),
        formatExtension: String? = null,
    ): DownloadIngestionRequest {
        return DownloadIngestionRequest(
            provider = "youtube_podcast",
            providerTrackId = episode.videoId,
            downloadUrl = directUrl,
            title = episode.title,
            artist = episode.author.takeIf { it.isNotBlank() },
            album = episode.category.displayName,
            artworkUrl = episode.artworkUrl.takeIf { it.isNotBlank() },
            durationMs = episode.durationMs,
            recordingIdentity = DownloadIngestionRequest.deriveRecordingIdentity(episode.author, episode.title),
            httpHeaders = headers,
            expectedFormat = formatExtension,
            qualityLabel = episode.kind.name,
            allowLongForm = true,
            isPodcastOrAudiobook = true,
        )
    }

    private suspend fun enrichEpisodes(
        tracks: List<OnlineTrack>,
        category: PodcastCategory,
        kind: PodcastKind,
    ): List<PodcastEpisode> {
        val merged = UnifiedTrackMerger.merge(tracks)
        val resumeMap = stateMutex.withLock { loadResumeCacheLocked().toMap() }
        val chaptersMap = stateMutex.withLock { loadChaptersCacheLocked().toMap() }

        return tracks.mapIndexed { idx, onlineTrack ->
            val episodeId = "yt:${onlineTrack.id}"
            val transcript = loadOfflineTranscript(episodeId)
            val resume = resumeMap[episodeId]
            val chapters = chaptersMap[episodeId].orEmpty()
            val canonical = merged.firstOrNull { rec ->
                rec.sources.any { it.providerTrackId == onlineTrack.id }
            } ?: merged.getOrNull(idx)

            PodcastEpisode(
                id = episodeId,
                videoId = onlineTrack.id,
                title = onlineTrack.title,
                author = onlineTrack.artist,
                description = onlineTrack.album,
                durationMs = onlineTrack.durationMs,
                artworkUrl = onlineTrack.artworkUrl,
                sourceUrl = onlineTrack.sourceUrl.ifBlank {
                    "https://www.youtube.com/watch?v=${onlineTrack.id}"
                },
                category = category,
                kind = kind,
                isVideoAvailable = true,
                chapters = chapters,
                resumePositionMs = resume?.positionMs ?: 0L,
                hasOfflineTranscript = transcript != null,
                hasTranslatedTranscript = !transcript?.translatedPlainText.isNullOrBlank(),
                localAudioPath = transcript?.localAudioPath,
                canonicalRecording = canonical,
            )
        }
    }

    private suspend fun persistTranscriptToDisk(transcript: OfflineEpisodeTranscript) {
        stateMutex.withLock {
            val dto = PersistedTranscriptFile(
                mediaId = transcript.mediaId,
                videoId = transcript.videoId,
                language = transcript.language,
                targetLang = transcript.targetLang,
                lines = transcript.lines.map {
                    PersistedTranscriptLine(timeMs = it.timeMs, text = it.text, translation = it.translation)
                },
                plainText = transcript.plainText,
                translatedPlainText = transcript.translatedPlainText,
                savedAtMs = transcript.savedAtMs,
                localAudioPath = transcript.localAudioPath,
            )
            writeAtomicJson(transcriptFileFor(transcript.mediaId), json.encodeToString(dto))
        }
    }

    private fun transcriptFileFor(mediaId: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(mediaId.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(24)
        return File(transcriptsDir, "$digest.json")
    }

    private fun loadResumeCacheLocked(): MutableMap<String, EpisodePlaybackState> {
        resumeCache?.let { return it }
        val loaded = if (resumeFile.exists()) {
            runCatching {
                json.decodeFromString<ResumePositionsStore>(resumeFile.readText()).items.toMutableMap()
            }.getOrElse { mutableMapOf() }
        } else {
            mutableMapOf()
        }
        resumeCache = loaded
        return loaded
    }

    private fun loadChaptersCacheLocked(): MutableMap<String, List<PodcastChapter>> {
        chaptersCache?.let { return it }
        val loaded = if (chaptersFile.exists()) {
            runCatching {
                json.decodeFromString<ChaptersStore>(chaptersFile.readText()).items.toMutableMap()
            }.getOrElse { mutableMapOf() }
        } else {
            mutableMapOf()
        }
        chaptersCache = loaded
        return loaded
    }

    private fun writeAtomicJson(target: File, content: String) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        runCatching {
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        }.onFailure {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    private fun inferCategoryFromQuery(query: String): PodcastCategory {
        val q = query.lowercase()
        return when {
            q.any { it in '\u0600'..'\u06FF' } && (q.contains("كتاب") || q.contains("audiobook")) -> PodcastCategory.ARABIC_AUDIOBOOKS
            q.contains("audiobook") || q.contains("book") || q.contains("كتاب") -> PodcastCategory.ENGLISH_AUDIOBOOKS
            q.any { it in '\u0600'..'\u06FF' } || q.contains("arabic") -> PodcastCategory.ARABIC_PODCASTS
            q.contains("history") -> PodcastCategory.HISTORY
            q.contains("story") -> PodcastCategory.STORYTELLING
            q.contains("growth") || q.contains("self") || q.contains("lecture") -> PodcastCategory.SELF_GROWTH
            else -> PodcastCategory.TECHNOLOGY
        }
    }

    companion object {
        internal fun extractYouTubeIdFromUri(uri: String): String {
            val trimmed = uri.trim()
            if (trimmed.isBlank()) return ""
            val vParam = Regex("[?&]v=([A-Za-z0-9_-]{6,})").find(trimmed)?.groupValues?.getOrNull(1)
            if (!vParam.isNullOrBlank()) return vParam
            val shortLink = Regex("youtu\\.be/([A-Za-z0-9_-]{6,})").find(trimmed)?.groupValues?.getOrNull(1)
            if (!shortLink.isNullOrBlank()) return shortLink
            if (!trimmed.contains("://") && !trimmed.contains("/")) return trimmed
            return ""
        }

        @Volatile
        private var cachedYtDlpEngine: ChaquopyYtDlpEngine? = null

        fun extractCaptionsViaYtDlp(
            context: Context,
            videoId: String,
        ): List<YouTubeCaptionsClient.CaptionTrackInfo> {
            return runCatching {
                val engine = cachedYtDlpEngine ?: synchronized(this) {
                    cachedYtDlpEngine ?: ChaquopyYtDlpEngine(context.applicationContext).also {
                        cachedYtDlpEngine = it
                    }
                }
                val rawJson = engine.extractSubtitlesJson("https://www.youtube.com/watch?v=$videoId")
                val root = Json { ignoreUnknownKeys = true; isLenient = true }.parseToJsonElement(rawJson).jsonObject
                val ok = root["success"]?.jsonPrimitive?.contentOrNull == "true"
                if (!ok) return emptyList()
                val arr = root["tracks"]?.jsonArray ?: return emptyList()
                arr.mapNotNull { el ->
                    val obj = el.jsonObject
                    val url = obj["url"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                    val lang = obj["lang"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    YouTubeCaptionsClient.CaptionTrackInfo(
                        baseUrl = url,
                        lang = lang,
                        isArabic = lang.startsWith("ar", ignoreCase = true),
                        isAsr = obj["isAuto"]?.jsonPrimitive?.contentOrNull == "true",
                    )
                }
            }.getOrElse { emptyList() }
        }
    }
}
