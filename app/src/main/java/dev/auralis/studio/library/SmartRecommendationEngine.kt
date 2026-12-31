package dev.auralis.studio.library

import dev.auralis.studio.core.model.Track
import dev.auralis.studio.online.ProviderResult
import dev.auralis.studio.online.SearchNormalization
import dev.auralis.studio.online.UnifiedSearchAggregator
import dev.auralis.studio.online.UnifiedTrack
import dev.auralis.studio.online.UnifiedTrackMerger
import dev.auralis.studio.online.YouTubeCatalogProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * Intelligent recommendation engine providing offline library discovery
 * and online radio matching based on artist affinity, mood/vibe keywords,
 * acoustic profile similarity, and listening history co-occurrence.
 */
class SmartRecommendationEngine(
    private val unifiedSearch: UnifiedSearchAggregator? = null,
    private val networkMonitor: dev.auralis.studio.core.NetworkMonitor? = null,
    private val youtubeCatalog: YouTubeCatalogProvider? = null,
) {
    private val onlineCache = ConcurrentHashMap<String, List<UnifiedTrack>>()

    @Volatile
    var currentSessionAnchorUri: String? = null
        private set

    /**
     * Re-anchors recommendation state to [newAnchorUri] when the user explicitly
     * starts a new track, preventing stale recommendations from a previous session
     * from leaking into the new queue.
     */
    fun resetSessionAnchor(newAnchorUri: String?, clearCache: Boolean = false) {
        currentSessionAnchorUri = newAnchorUri?.takeIf { it.isNotBlank() }
        if (clearCache) {
            onlineCache.clear()
        }
    }

    /**
     * Recommends tracks from the local on-device library matching the current track.
     */
    suspend fun getOfflineRecommendations(
        currentTrack: Track?,
        allTracks: List<Track>,
        historyUris: List<String> = emptyList(),
        favorites: Set<String> = emptySet(),
        limit: Int = 35,
    ): List<Track> = withContext(Dispatchers.Default) {
        if (allTracks.isEmpty()) return@withContext emptyList()
        if (currentTrack == null) {
            // Cold start: prioritize favorites, recently played, then shuffled sample
            val favList = allTracks.filter { it.uri in favorites }
            if (favList.isNotEmpty()) return@withContext favList.shuffled().take(limit)
            val historyList = historyUris.mapNotNull { uri -> allTracks.firstOrNull { it.uri == uri } }
            if (historyList.isNotEmpty()) return@withContext historyList.take(limit)
            return@withContext allTracks.shuffled().take(limit)
        }

        val currentUri = currentTrack.uri
        val (parsedCurrentArtist, parsedCurrentTitle) = splitArtistAndTitle(currentTrack.artist, currentTrack.title)
        val normCurrentArtist = normalizeArtistKey(parsedCurrentArtist)
        val normCurrentTitle = normalizeSongKey(parsedCurrentTitle)
        val normCurrentAlbum = SearchNormalization.normalize(currentTrack.album)
        val currentIsArabic = isArabicText(parsedCurrentTitle) || isArabicText(parsedCurrentArtist)
        val currentKeywords = extractVibeKeywords("${currentTrack.title} ${currentTrack.album}")
        val historyIndexMap = historyUris.mapIndexed { index, uri -> uri to index }.toMap()

        val otherTracks = allTracks.filter { it.uri != currentUri }
        if (otherTracks.isEmpty()) return@withContext emptyList()

        val scoredTracks = otherTracks.mapNotNull { track ->
            val (tArtist, tTitle) = splitArtistAndTitle(track.artist, track.title)
            val normTrackArtist = normalizeArtistKey(tArtist)
            val normTrackTitle = normalizeSongKey(tTitle)
            // Exclude duplicate uploads / identical song versions of the seed track
            if (normCurrentTitle.isNotBlank() && normTrackTitle == normCurrentTitle &&
                (normCurrentArtist.isBlank() || normTrackArtist == normCurrentArtist)
            ) {
                return@mapNotNull null
            }

            var score = 0f
            val normTrackAlbum = SearchNormalization.normalize(track.album)
            val trackIsArabic = isArabicText(tTitle) || isArabicText(tArtist)

            // 1. Artist Affinity (Highest weight, normalized for Arabic & Latin & Topic/VEVO suffixes)
            if (normCurrentArtist.isNotBlank() && normTrackArtist.isNotBlank() &&
                normCurrentArtist != "unknown" && !normCurrentArtist.contains("unknown")
            ) {
                if (normTrackArtist == normCurrentArtist) {
                    score += 48f
                } else if (normTrackArtist.contains(normCurrentArtist) || normCurrentArtist.contains(normTrackArtist)) {
                    score += 28f
                }
            }

            // 2. Album / Project Cohesion
            if (normCurrentAlbum.isNotBlank() && normTrackAlbum == normCurrentAlbum &&
                normCurrentAlbum != "unknown" && !normCurrentAlbum.contains("unknown")
            ) {
                score += 18f
            }

            // 3. Language/Script cohesion (keeps Arabic with Arabic & English with English)
            if (trackIsArabic == currentIsArabic) {
                score += 10f
            }

            // 4. Vibe / Keyword Acoustic Match ("remix", "acoustic", "live", "ريمكس", etc.)
            val trackKeywords = extractVibeKeywords("${track.title} ${track.album}")
            val sharedKeywords = currentKeywords.intersect(trackKeywords)
            score += sharedKeywords.size * 14f

            // 5. Duration similarity (+/- 35 seconds matches similar genre/track structure)
            if (currentTrack.durationMs > 0 && track.durationMs > 0) {
                val durationDiffSec = abs(currentTrack.durationMs - track.durationMs) / 1000
                if (durationDiffSec < 35) {
                    score += 8f
                } else if (durationDiffSec > 180) {
                    score -= 6f
                }
            }

            // 6. Listening History Affinity (tracks listened to in close temporal sessions)
            val historyIdx = historyIndexMap[track.uri]
            val currentHistoryIdx = historyIndexMap[currentUri]
            if (historyIdx != null && currentHistoryIdx != null) {
                val distance = abs(historyIdx - currentHistoryIdx)
                if (distance in 1..4) {
                    score += 18f
                } else if (distance in 5..12) {
                    score += 9f
                }
            } else if (historyIdx != null && historyIdx < 20) {
                score += 4f
            }

            // 7. User Favorite bonus
            if (track.uri in favorites) {
                score += 8f
            }

            Triple(track, normTrackArtist, "$normTrackArtist|$normTrackTitle") to score
        }

        // Deduplicate identical normalized songs keeping highest-scored version, then interleave by artist
        val deduped = scoredTracks
            .filter { it.second > 0f }
            .sortedByDescending { it.second }
            .distinctBy { it.first.third }

        val diversified = interleaveByArtist(deduped.map { it.first.first to it.first.second }, maxConsecutiveSameArtist = 2)

        if (diversified.size >= limit) {
            diversified.take(limit)
        } else {
            val matchedSet = diversified.map { it.uri }.toSet()
            val remainingNeeded = limit - diversified.size
            val pool = otherTracks.filter { it.uri !in matchedSet }
            val prioritizedPool = pool.sortedWith(
                compareByDescending<Track> { (isArabicText(it.title) || isArabicText(it.artist)) == currentIsArabic }
                    .thenByDescending { it.uri in favorites }
                    .thenByDescending { historyIndexMap.containsKey(it.uri) }
            )
            val filler = prioritizedPool.take(remainingNeeded * 3).shuffled().take(remainingNeeded)
            diversified + filler
        }
    }

    /**
     * Recommends online tracks using YouTube's native algorithmic "Up Next" / "Radio"
     * recommendation engine (/youtubei/v1/next), falling back to multi-query search if needed.
     */
    suspend fun getOnlineRecommendations(
        currentTrack: Track?,
        limit: Int = 30,
    ): List<UnifiedTrack> = withContext(Dispatchers.IO) {
        if (currentTrack == null) return@withContext emptyList()
        if (networkMonitor?.currentOnline == false) return@withContext emptyList()
        val cacheKey = currentTrack.uri.ifBlank { "${currentTrack.artist}#${currentTrack.title}" }

        onlineCache[cacheKey]?.let { cached ->
            if (cached.isNotEmpty()) return@withContext cached.take(limit)
        }

        // 1. Try True YouTube Algorithmic Recommendations via InnerTube /next
        if (youtubeCatalog != null) {
            val algorithmic = fetchAlgorithmicRecommendations(currentTrack, limit)
            if (algorithmic.isNotEmpty()) {
                onlineCache[cacheKey] = algorithmic
                return@withContext algorithmic
            }
        }

        // 2. Fallback to heuristic query search if InnerTube /next fails or is unavailable
        val fallback = fetchSearchBasedRecommendations(currentTrack, limit)
        if (fallback.isNotEmpty()) {
            onlineCache[cacheKey] = fallback
        }
        fallback
    }

    private suspend fun fetchAlgorithmicRecommendations(
        currentTrack: Track,
        limit: Int,
    ): List<UnifiedTrack> {
        val catalog = youtubeCatalog ?: return emptyList()

        // 1. Identify video ID from URI or metadata
        var videoId = extractYouTubeVideoId(currentTrack.uri)

        // 2. If not directly identifiable (e.g. local file), perform fast lookup for best music match
        if (videoId.isNullOrBlank()) {
            val (parsedArtist, parsedTitle) = splitArtistAndTitle(currentTrack.artist, currentTrack.title)
            val query = listOf(parsedArtist, parsedTitle)
                .filter { it.isNotBlank() && !it.contains("unknown", ignoreCase = true) }
                .joinToString(" ")
                .trim()

            if (query.isNotBlank()) {
                val searchResult = catalog.search(query)
                if (searchResult is ProviderResult.Success && searchResult.data.isNotEmpty()) {
                    val normExpectedTitle = normalizeSongKey(parsedTitle)
                    val bestSeed = searchResult.data
                        .filter { isMusicSongCandidate(it.title, it.durationMs) }
                        .maxByOrNull { cand ->
                            val titleSim = SearchNormalization.matchRatio(normalizeSongKey(cand.title), normExpectedTitle)
                            val durBonus = if (currentTrack.durationMs > 0L && cand.durationMs > 0L &&
                                abs(currentTrack.durationMs - cand.durationMs) < 35_000L
                            ) 0.3f else 0f
                            titleSim + durBonus
                        }
                        ?: searchResult.data.firstOrNull()
                    videoId = bestSeed?.id
                }
            }
        }

        val resolvedVideoId = videoId?.takeIf { it.isNotBlank() } ?: return emptyList()

        // 3. Query native YouTube "Watch Next" algorithm, filter non-music, dedupe & diversify artists
        val nextResult = catalog.fetchWatchNext(resolvedVideoId)
        if (nextResult is ProviderResult.Success && nextResult.data.isNotEmpty()) {
            val normSeedTitle = normalizeSongKey(splitArtistAndTitle(currentTrack.artist, currentTrack.title).second)
            val filtered = nextResult.data.filter {
                it.id != resolvedVideoId &&
                    isMusicSongCandidate(it.title, it.durationMs) &&
                    (normSeedTitle.isBlank() || normalizeSongKey(it.title) != normSeedTitle)
            }
            val merged = UnifiedTrackMerger.merge(filtered)
                .distinctBy { normalizeSongKey(it.title) }
            if (merged.isNotEmpty()) {
                val interleaved = interleaveByArtist(
                    merged.map { it to normalizeArtistKey(it.artist) },
                    maxConsecutiveSameArtist = 1,
                )
                return interleaved.take(limit)
            }
        }

        return emptyList()
    }

    private fun extractYouTubeVideoId(uri: String): String? {
        val trimmed = uri.trim()
        if (trimmed.isBlank()) return null

        val watchMatch = Regex("""[?&]v=([a-zA-Z0-9_-]{11})""").find(trimmed)
        if (watchMatch != null) return watchMatch.groupValues[1]

        val shortMatch = Regex("""youtu\.be/([a-zA-Z0-9_-]{11})""").find(trimmed)
        if (shortMatch != null) return shortMatch.groupValues[1]

        if (trimmed.length == 11 && trimmed.matches(Regex("^[a-zA-Z0-9_-]{11}\$"))) {
            return trimmed
        }

        return null
    }

    private suspend fun fetchSearchBasedRecommendations(
        currentTrack: Track,
        limit: Int,
    ): List<UnifiedTrack> {
        val searchAggregator = unifiedSearch ?: return emptyList()

        val rawArtist = currentTrack.artist.trim()
        val rawTitle = currentTrack.title.trim()

        val cleanTitle = SearchEngine.normalize(rawTitle)
        var detectedArtist = rawArtist.takeUnless {
            it.equals("unknown", ignoreCase = true) ||
            it.equals("<unknown>", ignoreCase = true) ||
            it.equals("unknown artist", ignoreCase = true)
        }

        // If artist is blank or unknown but title contains "Artist - Title", extract them
        val coreTitle = if (detectedArtist.isNullOrBlank() && rawTitle.contains(" - ")) {
            val parts = rawTitle.split(" - ", limit = 2)
            detectedArtist = parts[0].trim()
            SearchEngine.normalize(parts[1])
        } else {
            cleanTitle
        }

        val queries = mutableListOf<String>()
        val hasArabic = (detectedArtist ?: "").any { it in '\u0600'..'\u06FF' } || coreTitle.any { it in '\u0600'..'\u06FF' }

        if (!detectedArtist.isNullOrBlank()) {
            queries.add("$detectedArtist songs")
            if (hasArabic) {
                queries.add("$detectedArtist اغاني")
                queries.add("$detectedArtist اجمل ما غنى")
            } else {
                queries.add("$detectedArtist top tracks")
            }
        }
        if (coreTitle.isNotBlank()) {
            queries.add(if (hasArabic) "$coreTitle مكس" else "$coreTitle mix")
            if (!detectedArtist.isNullOrBlank()) {
                queries.add("$detectedArtist $coreTitle")
            }
        }

        if (queries.isEmpty()) return emptyList()

        return try {
            val aggregated = mutableListOf<UnifiedTrack>()
            val seenKeys = mutableSetOf<String>()
            val normCurrentTitle = SearchNormalization.normalize(rawTitle)
            val normCoreTitle = SearchNormalization.normalize(coreTitle)

            for (query in queries) {
                if (aggregated.size >= limit) break
                val snapshot = withTimeoutOrNull(2_500L) {
                    searchAggregator.search(query).firstOrNull { it.isComplete || it.recordings.size >= (limit - aggregated.size) }
                }

                val items = snapshot?.recordings.orEmpty()
                for (onlineTrack in items) {
                    val normOnlineTitle = SearchNormalization.normalize(onlineTrack.title)
                    if (normOnlineTitle.isNotBlank() &&
                        normOnlineTitle != normCurrentTitle &&
                        (normCoreTitle.isBlank() || normOnlineTitle != normCoreTitle) &&
                        seenKeys.add(onlineTrack.recordingIdentity)
                    ) {
                        aggregated.add(onlineTrack)
                        if (aggregated.size >= limit) break
                    }
                }
            }

            aggregated.take(limit)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun extractVibeKeywords(title: String): Set<String> {
        val normalized = SearchNormalization.normalize(title)
        val keywords = mutableSetOf<String>()
        val vibeTags = listOf(
            "remix", "acoustic", "live", "slowed", "reverb", "sped up", "instrumental",
            "lo-fi", "lofi", "chill", "ambient", "club", "mix", "extended", "cover", "edit",
            "ريمكس", "مباشر", "حفلة", "جلسة", "عود", "طرب", "مكس", "روقان", "هادئ", "مسرع", "مبطأ",
            "عراقي", "خليجي", "مصري", "شامي", "مغربي", "دبكة", "راب", "راب عربي", "شعبي", "حزين"
        )
        for (tag in vibeTags) {
            if (normalized.contains(tag)) keywords.add(tag)
        }
        return keywords
    }

    companion object {
        private val NON_MUSIC_MARKERS = listOf(
            "podcast", "audiobook", "full book", "lecture", "episode",
            "reaction", "interview", "tutorial", "review", "trailer",
            "#shorts", "shorts", "behind the scenes", "making of", "karaoke",
            "1 hour", "2 hours", "3 hours", "hour mix", "compilation", "full album",
            "top 10", "top 20", "top 50", "top 100", "mashup", "megamix", "mega mix",
            "tik tok", "tiktok", "dj mix", "dj set", "nonstop", "non-stop", "non stop",
            "medley", "playlist", "jukebox", "party hits", "viral hits", "trending hits",
            "trending music", "best of 20", "all songs", "full movie", "meme", "memes",
            "parody", "ringtone", "whatsapp status", "status video", "slowed", "sped up",
            "speed up", "nightcore", "bass boosted", "8d audio", "reverb slowed",
            "بودكاست", "كتاب صوتي", "حلقة كاملة", "محاضرة", "رد فعل",
            "مقابلة", "شرح", "تحدي", "تلاوة", "كاريوكي", "تيك توك",
            "ماش اب", "ماشاب", "كوكتيل", "ساعة كاملة", "ساعتين", "ميمز",
            "حالات واتس", "ستوري", "ريمكسات", "اجمل اغاني", "أجمل أغاني",
            "افضل اغاني", "أفضل أغاني", "بلاي ليست", "قائمة تشغيل", "اغاني ترند",
        )

        private val YEAR_COMPILATION_REGEX = Regex(
            """\b(?:songs?|hits?|mix|mashup|music|playlist|party|collection)\b.*\b202[4-9]\b|\b202[4-9]\b.*\b(?:songs?|hits?|mix|mashup|music|playlist|nonstop|mega)\b""",
            RegexOption.IGNORE_CASE,
        )

        private val TITLE_NOISE_REGEX = Regex(
            """\s*[\(\[](?:official\s*(?:music\s*)?(?:video|audio|lyric(?:s)?(?:\s*video)?|hd|4k|mv)|lyrics?|visualizer|hd|4k|hq|audio|video|full\s*audio|كلمات|فيديو\s*كليب|اغنية|أغنية|النسخة\s*الأصلية|نسخة\s*اصلية|حصرياً|حصريا)[\)\]]\s*""",
            RegexOption.IGNORE_CASE,
        )

        private val LIVE_MARKERS = listOf(
            "24/7", "live stream", "livestream", "lofi hip hop radio", "radio live", "بث مباشر",
        )

        private val GENERIC_ARTIST_NAMES = setOf(
            "", "unknown", "unknown artist", "youtube", "youtube music", "music",
            "lyrics", "official", "audio", "video", "trending", "hits", "mix", "dj",
            "various artists", "va", "channel", "studio", "tv", "fm", "radio",
        )

        fun isUsefulArtistName(rawArtist: String): Boolean {
            val key = normalizeArtistKey(rawArtist)
            return key.length >= 2 && key !in GENERIC_ARTIST_NAMES && !key.contains("unknown")
        }

        fun isMusicSongCandidate(title: String, durationMs: Long): Boolean {
            if (durationMs > 9 * 60_000L || (durationMs in 1L..59_999L)) return false
            val lower = title.lowercase()
            if (durationMs == 0L && LIVE_MARKERS.any { lower.contains(it) }) return false
            if (NON_MUSIC_MARKERS.any { lower.contains(it) }) return false
            if (YEAR_COMPILATION_REGEX.containsMatchIn(lower)) return false
            return true
        }

        fun normalizeArtistKey(rawArtist: String): String {
            var s = rawArtist.trim()
                .replace(Regex("""\s*-\s*Topic$""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""\bVEVO\b""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""\bOfficial\b""", RegexOption.IGNORE_CASE), "")
                .trim()
            if (s.equals("<unknown>", true) || s.equals("unknown", true) || s.equals("unknown artist", true)) {
                return ""
            }
            // Take primary artist before feat./ft./&/, for clustering
            s = s.split(Regex("""\s+(?:feat\.?|ft\.?|x|with)\s+|\s*[,&]\s*""", RegexOption.IGNORE_CASE))
                .firstOrNull().orEmpty()
            return SearchNormalization.normalize(s)
        }

        fun normalizeSongKey(rawTitle: String): String {
            var cleaned = TITLE_NOISE_REGEX.replace(rawTitle, " ")
            cleaned = cleaned.replace(Regex("""\|.*$"""), " ").trim()
            return SearchNormalization.normalize(cleaned)
        }

        fun splitArtistAndTitle(rawArtist: String, rawTitle: String): Pair<String, String> {
            val cleanArtist = rawArtist.trim().takeUnless {
                it.isBlank() || it.equals("unknown", true) || it.equals("<unknown>", true) || it.equals("unknown artist", true)
            }
            if (cleanArtist != null) return cleanArtist to rawTitle.trim()
            if (rawTitle.contains(" - ")) {
                val parts = rawTitle.split(" - ", limit = 2)
                return parts[0].trim() to parts[1].trim()
            }
            return "" to rawTitle.trim()
        }

        fun isArabicText(text: String): Boolean = text.any { it in '\u0600'..'\u06FF' }

        /**
         * Round-robin interleaving so consecutive tracks never cluster on the same artist
         * unless only one artist remains in the pool.
         */
        fun <T> interleaveByArtist(
            itemsWithArtist: List<Pair<T, String>>,
            maxConsecutiveSameArtist: Int = 1,
        ): List<T> {
            if (itemsWithArtist.size <= 2) return itemsWithArtist.map { it.first }
            val remaining = itemsWithArtist.toMutableList()
            val result = mutableListOf<T>()
            var lastArtist = ""
            var consecutive = 0

            while (remaining.isNotEmpty()) {
                val pickIdx = if (consecutive >= maxConsecutiveSameArtist && lastArtist.isNotBlank()) {
                    remaining.indexOfFirst { it.second != lastArtist }.takeIf { it >= 0 } ?: 0
                } else {
                    0
                }
                val (item, artist) = remaining.removeAt(pickIdx)
                result.add(item)
                if (artist.isNotBlank() && artist == lastArtist) {
                    consecutive++
                } else {
                    lastArtist = artist
                    consecutive = 1
                }
            }
            return result
        }
    }
}
