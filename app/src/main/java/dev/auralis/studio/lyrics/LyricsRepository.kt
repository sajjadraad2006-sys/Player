package dev.auralis.studio.lyrics

import android.content.Context
import android.net.Uri
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.Log
import dev.auralis.studio.core.database.LyricsCacheEntity
import dev.auralis.studio.core.database.LyricsDao
import dev.auralis.studio.core.model.LyricsSource
import dev.auralis.studio.core.model.SyncedLyrics
import dev.auralis.studio.core.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import java.io.File

private const val TAG = "LyricsRepository"

/**
 * Unified lyrics resolution pipeline.
 *
 * Resolution order (Embedded first, network last):
 * 1. Embedded metadata lyrics (LYRICS or UNSYNCEDLYRICS tags)
 * 2. User-selected / imported local .lrc (manualSelection = true in cache)
 * 3. Auto-matched local .lrc file alongside audio
 * 4. Valid cached online lyrics (from previous network fetch)
 * 5. LRCLIB online lookup
 *
 * All network access is optional. Steps 1–4 work fully offline.
 */
class LyricsRepository(
    private val context: Context,
    private val dao: LyricsDao,
    private val lrclib: LrclibClient,
    private val networkMonitor: dev.auralis.studio.core.NetworkMonitor? = null,
    private val youtubeCaptions: YouTubeCaptionsClient = YouTubeCaptionsClient(),
    private val ytDlpCaptionFallback: (suspend (String) -> List<YouTubeCaptionsClient.CaptionTrackInfo>)? = null,
    private val offlineTranscriptLoader: (suspend (String) -> SyncedLyrics?)? = null,
) {
    private data class RegisteredYouTubeMedia(
        val videoId: String,
        val isLongFormOrPodcast: Boolean,
    )

    private val registeredVideoIds = java.util.concurrent.ConcurrentHashMap<String, RegisteredYouTubeMedia>()

    fun registerYouTubeVideoId(
        trackUri: String,
        videoId: String,
        isLongFormOrPodcast: Boolean = false,
    ) {
        if (trackUri.isBlank() || videoId.isBlank()) return
        if (registeredVideoIds.size > 128) registeredVideoIds.clear()
        registeredVideoIds[trackUri] = RegisteredYouTubeMedia(videoId.trim(), isLongFormOrPodcast)
    }

    private fun resolveVideoMeta(track: Track): RegisteredYouTubeMedia? {
        registeredVideoIds[track.uri]?.let { return it }
        val uri = track.uri
        val id = Regex("[?&]v=([A-Za-z0-9_-]{11})").find(uri)?.groupValues?.getOrNull(1)
            ?: Regex("youtu\\.be/([A-Za-z0-9_-]{11})").find(uri)?.groupValues?.getOrNull(1)
            ?: Regex("(?:ytimg\\.com/vi/|youtube\\.com/vi/)([A-Za-z0-9_-]{11})")
                .find((track.customArtworkUri ?: track.artworkUri).orEmpty())?.groupValues?.getOrNull(1)
            ?: return null
        return RegisteredYouTubeMedia(id, isLongFormOrPodcast = track.durationMs > 12 * 60_000L)
    }
    private val negativeCache = context.getSharedPreferences("lyrics_negative_cache", Context.MODE_PRIVATE)
    private val offsetStore = context.getSharedPreferences("lyrics_timing_offsets", Context.MODE_PRIVATE)
    private val translationCache = LyricsTranslationCache(File(context.filesDir, "lyrics_translations"))

    /**
     * Matching-algorithm version. Bump when candidate scoring materially changes so
     * stale low-confidence auto-matched cache entries are re-evaluated instead of
     * being served forever. Manual selections and imports are never invalidated.
     *
     * v1 (pre-fix): matched against preview-duration metadata (29 s bug) which
     * poisoned LRCLIB exact lookups. Current version requires full-track metadata.
     */
    private companion object {
        const val NEGATIVE_CACHE_MS = 90L * 1_000L
        const val MATCHER_VERSION = 2
        /** Local durations below this are previews/incomplete — never used for lyric matching. */
        const val MIN_FULL_TRACK_MS_FOR_MATCHING = 45_000L
        const val MATCHER_EPOCH_MS = 0L
    }

    fun lyricsIdentityKey(track: Track): String {
        val cleanArtist = LyricsMetadataNormalizer.artist(track.artist).trim().lowercase()
        val cleanTitle = LyricsMetadataNormalizer.title(track.title).trim().lowercase()
        return "identity:$cleanArtist - $cleanTitle"
    }

    fun translationCacheKey(track: Track): String =
        translationCacheKeys(track).firstOrNull() ?: lyricsIdentityKey(track)

    /**
     * Stable persistence keys for translated lyrics, ordered from strongest to broadest.
     * Excludes ephemeral `http`/`https` signed stream URLs (e.g. `googlevideo.com`) so
     * translations survive URL rotation, app restarts, and downloading a streamed track.
     */
    fun translationCacheKeys(track: Track): List<String> = buildList {
        resolveVideoMeta(track)?.videoId?.takeIf { it.isNotBlank() }?.let { add("yt:$it") }
        val cleanArtist = LyricsMetadataNormalizer.artist(track.artist).trim().lowercase()
        val cleanTitle = LyricsMetadataNormalizer.title(track.title).trim().lowercase()
        if (cleanArtist.isNotBlank() || cleanTitle.isNotBlank()) {
            add("identity:$cleanArtist - $cleanTitle")
        }
        if (track.id > 0L) {
            add("track:${track.id}")
        }
        if (track.uri.isNotBlank() && !track.uri.startsWith("http", ignoreCase = true)) {
            add(track.uri)
        }
    }.distinct()

    /**
     * Restores previously saved translations from local disk/memory cache with ZERO network calls.
     */
    fun applyCachedTranslation(
        track: Track,
        lyrics: SyncedLyrics,
        targetLang: String = "ar",
    ): SyncedLyrics {
        if (lyrics.lines.isEmpty()) return lyrics
        if (lyrics.lines.all { !it.translation.isNullOrBlank() }) return lyrics
        val keys = translationCacheKeys(track)
        val cachedLines = translationCache.getFirst(keys, targetLang, lyrics.lines) ?: return lyrics
        return lyrics.copy(lines = cachedLines)
    }

    /**
     * Resolves lyrics for [track], following the offline-first pipeline.
     * Returns [SyncedLyrics.EMPTY] if nothing is available.
     */
    suspend fun resolve(track: Track, forceRefresh: Boolean = false, translateToArabic: Boolean = false): SyncedLyrics = withContext(Dispatchers.IO) {
        suspend fun postProcess(result: SyncedLyrics): SyncedLyrics {
            val withKaraoke = applyStoredOffset(track, result).withSynthesizedWordTimings()
            // Always restore previously saved translations offline (zero network calls)
            val withSavedTranslation = applyCachedTranslation(track, withKaraoke, "ar")
            return if (translateToArabic && withSavedTranslation.lines.isNotEmpty() && isNetworkAvailable()) {
                translateLyricsForTrack(track, withSavedTranslation, "ar")
            } else {
                withSavedTranslation
            }
        }

        // ── Step 1: Embedded metadata ──────────────────────────────────────
        val embedded = readEmbeddedLyrics(track)
        if (embedded != null) {
            Log.d(TAG, "Using embedded lyrics for ${track.title}")
            return@withContext postProcess(embedded)
        }

        // ── Step 2 & 3: Local .lrc — manual first, then auto ──────────────
        val identityKey = lyricsIdentityKey(track)
        val cachedManual = (dao.getLyrics(track.uri) ?: dao.getLyrics(identityKey))?.takeIf { it.manualSelection }
        if (cachedManual != null) {
            Log.d(TAG, "Using manually selected local/cache lyrics for ${track.title}")
            return@withContext postProcess(parseCachedEntity(cachedManual))
        }

        val localLrc = findLocalLrc(track)
        if (localLrc != null) {
            Log.d(TAG, "Using local .lrc file for ${track.title}")
            return@withContext postProcess(localLrc)
        }

        // ── Step 4: Valid online cache ─────────────────────────────────────
        // Cache entries fetched under an older matching algorithm (or against
        // preview-duration metadata) are treated as stale and re-evaluated.
        // Manual selections and imports never reach this branch (returned above).
        // When forceRefresh is true (user tapped Retry or Manual Search), bypass auto-cache.
        if (!forceRefresh) {
            val cached = dao.getLyrics(track.uri) ?: dao.getLyrics(identityKey)
            if (cached != null && isCacheValid(cached)) {
                val staleFromOldMatcher = cached.lastValidatedAt < MATCHER_EPOCH_MS ||
                    (cached.trackDurationMs > 0 && cached.trackDurationMs < MIN_FULL_TRACK_MS_FOR_MATCHING)
                if (!staleFromOldMatcher) {
                    Log.d(TAG, "Using cached lyrics for ${track.title}")
                    return@withContext postProcess(parseCachedEntity(cached))
                }
                Log.d(TAG, "Discarding stale low-confidence lyrics cache for ${track.title}")
                dao.clearAutoCache(track.uri)
            }
        }

        val missKey = track.uri.ifBlank { "${track.title}|${track.artist}|${track.durationMs}" }
        if (forceRefresh) {
            negativeCache.edit().remove(missKey).remove(identityKey).apply()
        } else {
            val lastMiss = negativeCache.getLong(missKey, 0L)
            if (System.currentTimeMillis() - lastMiss < NEGATIVE_CACHE_MS) {
                return@withContext SyncedLyrics.EMPTY
            }
        }

        val videoMeta = resolveVideoMeta(track)
        if (videoMeta != null && offlineTranscriptLoader != null) {
            val offlineTranscript = runCatching { offlineTranscriptLoader.invoke("yt:${videoMeta.videoId}") }.getOrNull()
            if (offlineTranscript != null && offlineTranscript.lines.isNotEmpty()) {
                Log.d(TAG, "Using saved offline transcript for ${track.title} (${videoMeta.videoId})")
                return@withContext postProcess(offlineTranscript)
            }
        }

        // Local/cache resolution is complete. Do not touch the network while offline.
        if (!isNetworkAvailable()) return@withContext SyncedLyrics.EMPTY

        // ── Step 5: Network lookup via LRCLIB (skip for Podcasts/Audiobooks/Long-form) ──
        if (videoMeta?.isLongFormOrPodcast != true) {
            val lookupDurationMs = if (track.durationMs in 1 until MIN_FULL_TRACK_MS_FOR_MATCHING) 0L else track.durationMs
            val lookupArtist = LyricsMetadataNormalizer.artist(track.artist)
                .takeUnless { it.isBlank() || it.equals("Music", true) || it.equals("Lyrune", true) }
                .orEmpty()
            val lookupAlbum = sanitizeAlbum(track.album)
            try {
                var result = lrclib.resolve(
                    title      = track.title,
                    artist     = lookupArtist,
                    album      = lookupAlbum,
                    durationMs = lookupDurationMs,
                )
                if (result == null && lookupArtist.isNotBlank() && lookupDurationMs > 0 && !lrclib.lastLookupWasRateLimited) {
                    val cleanTitle = LyricsMetadataNormalizer.normalize(track.title, lookupArtist).title
                    if (cleanTitle.length >= 3) {
                        result = lrclib.search(
                            title = cleanTitle,
                            artist = "",
                            album = "",
                            durationMs = lookupDurationMs,
                        )
                    }
                }
                if (result != null) {
                    val entity = LyricsCacheEntity(
                        trackUri       = track.uri,
                        source         = LyricsSource.LRCLIB.name,
                        providerItemId = result.id.toString(),
                        plainLyrics    = result.plainLyrics.orEmpty(),
                        syncedLyrics   = result.syncedLyrics.orEmpty(),
                        lyricsfile     = result.lyricsfile.orEmpty(),
                        trackDurationMs = track.durationMs,
                        fetchedAt      = System.currentTimeMillis(),
                        lastValidatedAt = System.currentTimeMillis(),
                    )
                    dao.clearAutoCache(track.uri)
                    dao.upsertLyrics(entity)
                    negativeCache.edit().remove(missKey).remove(identityKey).apply()
                    return@withContext postProcess(parseCachedEntity(entity))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "LRCLIB lookup failed: ${e.message}")
            }
        }

        // ── Step 6: Synced Captions / YT Music Lyrics / Transcript extraction ──
        try {
            val isArabicTrack = translateToArabic ||
                LyricsMetadataNormalizer.isArabic(track.title) ||
                LyricsMetadataNormalizer.isArabic(track.artist)
            val ytCaptions = if (videoMeta != null) {
                youtubeCaptions.fetchTranscript(
                    videoId = videoMeta.videoId,
                    preferArabic = isArabicTrack,
                    targetLang = if (translateToArabic) "ar" else null,
                    ytDlpCaptionFallback = ytDlpCaptionFallback,
                    preferMusicLyrics = !videoMeta.isLongFormOrPodcast,
                )
            } else {
                youtubeCaptions.resolve(
                    track = track,
                    translateToArabic = translateToArabic,
                    ytDlpCaptionFallback = ytDlpCaptionFallback,
                )
            }
            if (ytCaptions != null) {
                val entity = LyricsCacheEntity(
                    trackUri       = track.uri,
                    source         = LyricsSource.YOUTUBE_CAPTIONS.name,
                    providerItemId = ytCaptions.videoId,
                    plainLyrics    = ytCaptions.plainText,
                    syncedLyrics   = ytCaptions.lrcText,
                    lyricsfile     = "",
                    trackDurationMs = track.durationMs,
                    fetchedAt      = System.currentTimeMillis(),
                    lastValidatedAt = System.currentTimeMillis(),
                )
                dao.clearAutoCache(track.uri)
                dao.upsertLyrics(entity)
                negativeCache.edit().remove(missKey).apply()
                return@withContext postProcess(ytCaptions.lyrics)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "YouTube captions fallback failed: ${e.message}")
        }

        if (!lrclib.lastLookupWasRateLimited && lrclib.lastLookupError == null) {
            negativeCache.edit().putLong(missKey, System.currentTimeMillis()).apply()
        }
        SyncedLyrics.EMPTY
    }

    /**
     * Translates lines of [lyrics] into [targetLang], preserving timestamps and word timings.
     * Checks disk/memory cache across all stable keys for [track] first (instant offline reload),
     * translates only missing lines when online, and saves permanently under all stable keys.
     */
    suspend fun translateLyricsForTrack(
        track: Track,
        lyrics: SyncedLyrics,
        targetLang: String = "ar",
        forceRefresh: Boolean = false,
    ): SyncedLyrics = withContext(Dispatchers.IO) {
        if (lyrics.lines.isEmpty()) return@withContext lyrics
        val keys = translationCacheKeys(track)

        val baseLyrics = if (!forceRefresh) {
            translationCache.getFirst(keys, targetLang, lyrics.lines)?.let { cachedLines ->
                lyrics.copy(lines = cachedLines)
            } ?: lyrics
        } else {
            lyrics.copy(lines = lyrics.lines.map { it.copy(translation = null) })
        }

        val hasMissingTranslatable = baseLyrics.lines.any { line ->
            line.translation.isNullOrBlank() &&
                line.text.isNotBlank() &&
                !(line.text.startsWith("[") && line.text.endsWith("]")) &&
                !(targetLang.equals("ar", ignoreCase = true) && LyricsMetadataNormalizer.isArabic(line.text))
        }
        if (!hasMissingTranslatable || !isNetworkAvailable()) {
            return@withContext baseLyrics
        }

        val translatedLines = LyricsTranslator.translateLines(
            lines = baseLyrics.lines,
            targetLang = targetLang,
            trackTitle = track.title,
            trackArtist = track.artist,
        )
        translationCache.putAll(keys, targetLang, translatedLines)
        baseLyrics.copy(lines = translatedLines)
    }

    /**
     * Low-priority background prefetch for the upcoming track so lyrics and saved/fresh
     * translations are ready instantaneously when playback advances.
     */
    suspend fun prefetchLyricsAndTranslation(
        track: Track,
        targetLang: String = "ar",
        translateIfOnline: Boolean = false,
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val resolved = resolve(track, forceRefresh = false, translateToArabic = false)
            if (resolved.lines.isEmpty()) return@runCatching
            val withCache = applyCachedTranslation(track, resolved, targetLang)
            if (translateIfOnline && isNetworkAvailable() && withCache.lines.any { it.translation.isNullOrBlank() }) {
                translateLyricsForTrack(track, withCache, targetLang = targetLang, forceRefresh = false)
            }
        }
    }

    /**
     * Translates lines of [lyrics] into [targetLang], preserving timestamps and word timings.
     * When [cacheKey] is provided, checks in-memory + disk JSON cache first for instant (0ms) reload.
     */
    suspend fun translateLyrics(
        lyrics: SyncedLyrics,
        targetLang: String = "ar",
        cacheKey: String? = null,
    ): SyncedLyrics = withContext(Dispatchers.IO) {
        if (lyrics.lines.isEmpty()) return@withContext lyrics
        if (lyrics.lines.all { !it.translation.isNullOrBlank() }) return@withContext lyrics

        if (!cacheKey.isNullOrBlank()) {
            translationCache.get(cacheKey, targetLang, lyrics.lines)?.let { cachedLines ->
                val allDone = cachedLines.none { line ->
                    line.translation.isNullOrBlank() &&
                        line.text.isNotBlank() &&
                        !(line.text.startsWith("[") && line.text.endsWith("]")) &&
                        !(targetLang.equals("ar", ignoreCase = true) && LyricsMetadataNormalizer.isArabic(line.text))
                }
                if (allDone || !isNetworkAvailable()) {
                    return@withContext lyrics.copy(lines = cachedLines)
                }
            }
        }

        val translatedLines = LyricsTranslator.translateLines(lyrics.lines, targetLang)
        if (!cacheKey.isNullOrBlank()) {
            translationCache.put(cacheKey, targetLang, translatedLines)
        }
        lyrics.copy(lines = translatedLines)
    }

    /**
     * Parses a [LyricsCacheEntity] into [SyncedLyrics].
     *
     * Source priority for one record:
     *   1. Lyricsfile with genuine WORD timing
     *   2. Lyricsfile with LINE timing
     *   3. Legacy synced LRC (`syncedLyrics`, incl. Enhanced LRC word tags)
     *   4. Plain lyrics
     *
     * A Lyricsfile whose word timing is absent/invalid falls back to its line
     * timing inside the parser — never to fabricated word timestamps.
     */
    private fun parseCachedEntity(entity: LyricsCacheEntity): SyncedLyrics {
        val source = runCatching { LyricsSource.valueOf(entity.source) }.getOrDefault(LyricsSource.CACHE)
        val offset = entity.offsetMs

        if (entity.lyricsfile.isNotBlank()) {
            val fromLyricsfile = LyricsfileParser.parse(entity.lyricsfile, source)
            if (fromLyricsfile != null) return fromLyricsfile.copy(offsetMs = offset)
            // Malformed document → fall through to legacy representations.
        }
        return when {
            entity.syncedLyrics.isNotBlank() -> LrcParser.parse(entity.syncedLyrics, source).copy(offsetMs = offset)
            entity.plainLyrics.isNotBlank()  -> LrcParser.parse(entity.plainLyrics, source).copy(offsetMs = offset)
            else -> SyncedLyrics.EMPTY
        }
    }

    /** Reads embedded LYRICS/UNSYNCEDLYRICS tag from audio file metadata. */
    private suspend fun readEmbeddedLyrics(track: Track): SyncedLyrics? {
        return try {
            val uri = Uri.parse(track.uri)
            if (uri.scheme !in setOf("content", "file")) return null
            EmbeddedLyricsReader.read(context, uri)
                ?.let { text -> LrcParser.parse(text, LyricsSource.EMBEDDED) }
        } catch (e: Exception) {
            Log.d(TAG, "No embedded lyrics in ${track.title}: ${e.message}")
            null
        }
    }

    /**
     * Searches for a sidecar .lrc file in the same directory as the audio.
     * Checks: same name with .lrc extension, case-insensitive.
     */
    private fun findLocalLrc(track: Track): SyncedLyrics? {
        return try {
            val uri = Uri.parse(track.uri)
            val baseName = track.displayName.substringBeforeLast('.', track.title).ifBlank { track.title }
            val content = when (uri.scheme) {
                "file" -> readFileSidecar(File(uri.path ?: return null), baseName)
                "content" -> readMediaStoreSidecar(uri, baseName) ?: readDocumentSidecar(uri, baseName)
                else -> null
            } ?: return null
            LrcParser.parse(content, LyricsSource.LOCAL_LRC)
        } catch (e: Exception) {
            null
        }
    }

    private fun readFileSidecar(audioFile: File, baseName: String): String? {
        val parent = audioFile.parentFile ?: return null
        val sidecar = parent.listFiles()?.firstOrNull {
            it.isFile && it.extension.equals("lrc", true) &&
                (it.nameWithoutExtension.equals(audioFile.nameWithoutExtension, true) || it.nameWithoutExtension.equals(baseName, true))
        } ?: return null
        return sidecar.readText(Charsets.UTF_8)
    }

    @Suppress("DEPRECATION")
    private fun readMediaStoreSidecar(uri: Uri, baseName: String): String? {
        val path = runCatching {
            context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull() ?: return null
        return readFileSidecar(File(path), baseName)
    }

    private fun readDocumentSidecar(uri: Uri, baseName: String): String? {
        if (!DocumentsContract.isDocumentUri(context, uri)) return null
        val documentId = DocumentsContract.getDocumentId(uri)
        val parentId = documentId.substringBeforeLast('/', missingDelimiterValue = "")
        if (parentId.isBlank()) return null
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(uri, parentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        )
        val matchId = context.contentResolver.query(children, projection, null, null, null)?.use { cursor ->
            var found: String? = null
            while (cursor.moveToNext() && found == null) {
                val name = cursor.getString(1).orEmpty()
                if (name.substringBeforeLast('.', name).equals(baseName, true) && name.endsWith(".lrc", true)) {
                    found = cursor.getString(0)
                }
            }
            found
        } ?: return null
        val lrcUri = DocumentsContract.buildDocumentUriUsingTree(uri, matchId)
        return context.contentResolver.openInputStream(lrcUri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
    }

    /** Cache is considered valid if it was fetched within 30 days. */
    private fun isCacheValid(entity: LyricsCacheEntity): Boolean {
        val maxAgeMs = 30L * 24 * 60 * 60 * 1000
        return (System.currentTimeMillis() - entity.fetchedAt) < maxAgeMs &&
               (entity.syncedLyrics.isNotBlank() || entity.plainLyrics.isNotBlank())
    }

    /** User-initiated: import a local .lrc file as a manual selection. */
    suspend fun importLrc(track: Track, lrcContent: String) {
        val parsed = LrcParser.parse(lrcContent, LyricsSource.LOCAL_LRC)
        val entity = LyricsCacheEntity(
            trackUri        = track.uri,
            source          = LyricsSource.LOCAL_LRC.name,
            syncedLyrics    = if (parsed.synced) lrcContent else "",
            plainLyrics     = if (!parsed.synced) lrcContent else "",
            trackDurationMs = track.durationMs,
            manualSelection = true,   // never overwritten automatically
        )
        dao.clearAutoCache(track.uri)
        dao.upsertLyrics(entity)
        val identityKey = lyricsIdentityKey(track)
        if (identityKey.isNotBlank()) {
            dao.upsertLyrics(entity.copy(id = 0, trackUri = identityKey))
        }
    }

    /** Searches for candidate lyrics from online provider for manual selection. */
    suspend fun searchCandidates(track: Track): List<LrclibTrack> = withContext(Dispatchers.IO) {
        if (!isNetworkAvailable()) return@withContext emptyList()
        val norm = LyricsMetadataNormalizer.normalize(track.title, track.artist)
        val lookupDurationMs = if (track.durationMs in 1 until MIN_FULL_TRACK_MS_FOR_MATCHING) 0L else track.durationMs
        val lookupAlbum = sanitizeAlbum(track.album)
        val lrclibList = lrclib.searchCandidates(norm.title, norm.artist, lookupAlbum, lookupDurationMs)
        val resultList = mutableListOf<LrclibTrack>()
        resultList.addAll(lrclibList)

        // If candidates are sparse or track is in Arabic, add YouTube Captions candidate (never auto-translated)
        if (resultList.size < 5 || LyricsMetadataNormalizer.isArabic(track.title)) {
            try {
                val yt = youtubeCaptions.resolve(
                    track = track,
                    translateToArabic = false,
                    ytDlpCaptionFallback = ytDlpCaptionFallback,
                )
                if (yt != null) {
                    val candidate = LrclibTrack(
                        id = -999L,
                        trackName = track.title,
                        artistName = if (track.artist.isNotBlank()) "${track.artist} (YouTube Captions)" else "YouTube Captions",
                        albumName = if (yt.lyrics.synced) "YouTube Synced" else "YouTube Description",
                        duration = track.durationMs / 1000.0,
                        syncedLyrics = yt.lrcText,
                        plainLyrics = yt.plainText,
                    )
                    resultList.add(0, candidate)
                }
            } catch (_: Exception) {}
        }
        resultList
    }

    /** User-initiated: manually select a candidate version from the candidates list. */
    suspend fun selectCandidate(track: Track, candidate: LrclibTrack): SyncedLyrics = withContext(Dispatchers.IO) {
        val sourceName = if (candidate.id < 0) LyricsSource.YOUTUBE_CAPTIONS.name else LyricsSource.LRCLIB.name
        val entity = LyricsCacheEntity(
            trackUri        = track.uri,
            source          = sourceName,
            providerItemId  = candidate.id.toString(),
            plainLyrics     = candidate.plainLyrics.orEmpty(),
            syncedLyrics    = candidate.syncedLyrics.orEmpty(),
            lyricsfile      = candidate.lyricsfile.orEmpty(),
            trackDurationMs = track.durationMs,
            manualSelection = true, // never overwritten automatically
            fetchedAt       = System.currentTimeMillis(),
            lastValidatedAt = System.currentTimeMillis(),
        )
        dao.clearAutoCache(track.uri)
        dao.upsertLyrics(entity)
        val identityKey = lyricsIdentityKey(track)
        if (identityKey.isNotBlank()) {
            dao.upsertLyrics(entity.copy(id = 0, trackUri = identityKey))
        }
        val missKey = track.uri.ifBlank { "${track.title}|${track.artist}|${track.durationMs}" }
        negativeCache.edit().remove(missKey).apply()
        negativeCache.edit().remove(identityKey).apply()
        applyStoredOffset(track, parseCachedEntity(entity)).withSynthesizedWordTimings()
    }

    /** Persists playback correction separately from downloaded/embedded source text. */
    suspend fun updateOffset(track: Track, offsetMs: Long) {
        val safeOffset = offsetMs.coerceIn(SyncedLyrics.MIN_OFFSET_MS, SyncedLyrics.MAX_OFFSET_MS)
        offsetStore.edit().putLong(offsetKey(track), safeOffset).apply()
        dao.getLyrics(track.uri)?.let { dao.updateOffset(it.id, safeOffset) }
    }

    private fun applyStoredOffset(track: Track, lyrics: SyncedLyrics): SyncedLyrics =
        lyrics.copy(
            offsetMs = offsetStore.getLong(offsetKey(track), lyrics.offsetMs)
                .coerceIn(SyncedLyrics.MIN_OFFSET_MS, SyncedLyrics.MAX_OFFSET_MS),
        )

    private fun sanitizeAlbum(album: String): String {
        val trimmed = album.trim()
        if (trimmed.isBlank()) return ""
        val ignored = setOf("youtube", "youtube music", "unknown", "unknown album", "<unknown>", "download", "downloads", "music", "lyrune", "single")
        return if (trimmed.lowercase() in ignored) "" else trimmed
    }

    private fun offsetKey(track: Track): String =
        if (track.uri.isNotBlank() && !track.uri.startsWith("http")) track.uri
        else lyricsIdentityKey(track)

    /** Clears all cache (including manual and translations) — user-initiated reset. */
    suspend fun clearAll(track: Track) {
        dao.clearAllLyrics(track.uri)
        dao.clearAllLyrics(lyricsIdentityKey(track))
        translationCacheKeys(track).forEach { translationCache.clear(it) }
        translationCache.clear(lyricsIdentityKey(track))
    }

    fun isNetworkAvailable(): Boolean {
        if (networkMonitor != null) return networkMonitor.currentOnline
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    val lastLookupWasRateLimited: Boolean get() = lrclib.lastLookupWasRateLimited
    val lastLookupError: String? get() = lrclib.lastLookupError

}
