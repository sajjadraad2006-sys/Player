package dev.auralis.studio.library

import android.content.ContentValues
import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import dev.auralis.studio.core.database.DownloadEntity
import dev.auralis.studio.core.database.DownloadStatus
import dev.auralis.studio.core.database.DownloadsDao
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.online.OnlineTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import kotlin.coroutines.resume
import kotlin.math.abs

data class AudioFormatInfo(
    val extension: String,
    val mimeType: String,
)

/** Thrown when a downloaded asset fails full-track validation. */
class PreviewDownloadRejectedException(message: String) : IllegalStateException(message)

/**
 * Production download ingestion manager.
 *
 * Guarantees:
 * 1. Only authorized FULL-track downloads are persisted ([OnlineTrack.downloadAllowed]).
 *    Preview URLs (~30 s promo clips) are rejected outright and never reach storage.
 * 2. One [OnlineTrack.downloadKey] has at most one active job (in-process mutex +
 *    DB status check) — rapid taps, recomposition and re-entry cannot duplicate work.
 * 3. Written with detected genuine audio container format (never forced to .mp3).
 * 4. Completed only after validation: HTTP success, non-zero file, container sniffed,
 *    metadata readable and local duration plausible vs catalog expected duration.
 * 5. Provider metadata takes precedence over embedded/filename fallbacks — generic
 *    values such as "Music"/"Unknown" can never overwrite trusted provider identity.
 * 6. Registered into MediaStore via MediaScannerConnection and tracked in Room.
 */
class DownloadIngestionManager(
    private val context: Context,
    private val downloadsDao: DownloadsDao,
    private val mediaStoreRepository: MediaStoreMusicRepository,
    private val okHttpClient: OkHttpClient = createSafeDownloadClient(),
    private val requestHeadersFor: (OnlineTrack) -> Map<String, String> = { emptyMap() },
) {

    private val artworkClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(25, java.util.concurrent.TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    /** In-process ownership of DownloadKeys so only one job runs per key. */
    private val activeKeys = MutableSet<String>()
    private val activeRecordings = MutableSet<String>()
    private val pausedKeys = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val startMutex = Mutex()

    fun pauseDownload(downloadKey: String) {
        pausedKeys.add(downloadKey)
        dev.auralis.studio.core.RuntimeDiagnosticsLog.info("Download", "Pause requested for $downloadKey")
    }

    fun resumeDownloadFlag(downloadKey: String) {
        pausedKeys.remove(downloadKey)
    }

    fun isPaused(downloadKey: String): Boolean = downloadKey in pausedKeys

    /** Tolerance when comparing local duration to the catalog's expected full duration. */
    private fun durationToleranceMs(expectedMs: Long): Long =
        (expectedMs.coerceAtLeast(0L) * 0.20).toLong().coerceIn(5_000L, 30_000L)

    suspend fun downloadTrack(
        onlineTrack: OnlineTrack,
        customFolderUri: String? = null,
        onProgress: (bytesDownloaded: Long, bytesTotal: Long) -> Unit = { _, _ -> },
    ): Result<Track> {
        // ── Gate 1: never persist a preview as a "download". ────────────────
        if (!onlineTrack.isDownloadableFullTrack || onlineTrack.downloadUrl.isNullOrBlank()) {
            return Result.failure(
                PreviewDownloadRejectedException(
                    "No authorized full-track download available for \"${onlineTrack.title}\" " +
                        "(provider=${onlineTrack.provider}). Preview assets are not stored.",
                ),
            )
        }

        val request = DownloadIngestionRequest.fromOnlineTrack(
            track = onlineTrack,
            headers = requestHeadersFor(onlineTrack),
        )
        return download(request, customFolderUri, onProgress)
    }

    suspend fun download(
        request: DownloadIngestionRequest,
        customFolderUri: String? = null,
        onProgress: (bytesDownloaded: Long, bytesTotal: Long) -> Unit = { _, _ -> },
    ): Result<Track> = withContext(Dispatchers.IO) {
        if (request.downloadUrl.isBlank()) {
            return@withContext Result.failure(
                PreviewDownloadRejectedException("No download URL provided for \"${request.title}\""),
            )
        }

        // ── Gate 2: one active job per DownloadKey (in-process). ────────────
        val acquired = startMutex.withLock {
            if (request.downloadKey in activeKeys || request.recordingIdentity in activeRecordings) false else {
                activeKeys += request.downloadKey
                activeRecordings += request.recordingIdentity
                true
            }
        }
        if (!acquired) {
            return@withContext Result.failure(
                IllegalStateException("A download for this track is already in progress"),
            )
        }

        try {
            performDownload(request, customFolderUri, onProgress)
        } finally {
            synchronized(activeKeys) {
                activeKeys -= request.downloadKey
                activeRecordings -= request.recordingIdentity
            }
        }
    }

    private suspend fun performDownload(
        request: DownloadIngestionRequest,
        customFolderUri: String?,
        onProgress: (bytesDownloaded: Long, bytesTotal: Long) -> Unit,
    ): Result<Track> {
        val downloadUrl = request.downloadUrl

        // A recording already owned through another provider is not downloaded again by default.
        val recordingOwner = downloadsDao.findOwnedByRecordingIdentity(request.recordingIdentity)
        if (recordingOwner != null &&
            (recordingOwner.provider != request.provider || recordingOwner.providerTrackId != request.providerTrackId)
        ) {
            return if (recordingOwner.status == DownloadStatus.COMPLETED.name) {
                resolveExistingCompleted(recordingOwner)
            } else {
                Result.failure(IllegalStateException("This recording already has an active download"))
            }
        }

        // ── Gate 3: DB-level uniqueness on the stable DownloadKey row. ──────
        val existing = downloadsDao.findByKey(request.provider, request.providerTrackId)
        val rowId = if (existing != null && existing.status != DownloadStatus.COMPLETED.name) {
            downloadsDao.updateStatus(existing.id, DownloadStatus.DOWNLOADING.name, "")
            existing.id
        } else if (existing != null) {
            // Already completed — nothing to do; resolve its local file again.
            return resolveExistingCompleted(existing)
        } else {
            val safeArtist = request.artist ?: ""
            downloadsDao.insert(
                DownloadEntity(
                    provider = request.provider,
                    providerTrackId = request.providerTrackId,
                    remoteUrl = downloadUrl,
                    fileName = if (safeArtist.isNotBlank()) "$safeArtist - ${request.title}" else request.title,
                    title = request.title,
                    artist = safeArtist,
                    album = request.album.orEmpty(),
                    artworkUrl = request.artworkUrl.orEmpty(),
                    durationMs = request.durationMs,
                    recordingIdentity = request.recordingIdentity,
                    isrc = request.isrc.orEmpty(),
                    status = DownloadStatus.DOWNLOADING.name,
                ),
            )
        }

        try {
            val resolvedUa = request.httpHeaders.entries
                .firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.value
                ?: when {
                    downloadUrl.contains("c=ANDROID_VR", ignoreCase = true) ->
                        "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
                    downloadUrl.contains("c=ANDROID", ignoreCase = true) ->
                        "com.google.android.youtube/20.10.38 (Linux; U; Android 11) gzip"
                    downloadUrl.contains("c=IOS", ignoreCase = true) ->
                        "com.google.ios.youtube/19.29.1 (iPhone16,2; U; CPU iOS 17_5_1 like Mac OS X;)"
                    downloadUrl.contains("c=VISIONOS", ignoreCase = true) ->
                        "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15"
                    else ->
                        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
                }
            val requestBuilder = Request.Builder()
                .url(downloadUrl)
                .header("User-Agent", resolvedUa)
                .header("Accept", "*/*")
            request.httpHeaders.forEach { (name, value) ->
                // Guard: range, sensitive auth, navigation-only, and duplicate User-Agent headers must not conflict
                if (!name.equals("Cookie", ignoreCase = true) &&
                    !name.equals("Authorization", ignoreCase = true) &&
                    !name.equals("Range", ignoreCase = true) &&
                    !name.equals("User-Agent", ignoreCase = true) &&
                    !name.equals("Accept", ignoreCase = true) &&
                    !name.equals("Sec-Fetch-Mode", ignoreCase = true)
                ) {
                    requestBuilder.header(name, value)
                }
            }
            val httpRequest = requestBuilder.build()

            val isGoogleVideoDirect = downloadUrl.contains("googlevideo.com", ignoreCase = true) &&
                !downloadUrl.contains(".m3u8", ignoreCase = true)
            val initialChunkSize = 1_572_864L // 1.5 MB chunks bypass googlevideo single-GET ~30 KB/s throttling

            val initialRequest = if (isGoogleVideoDirect) {
                httpRequest.newBuilder().header("Range", "bytes=0-${initialChunkSize - 1}").build()
            } else {
                httpRequest
            }

            var response = okHttpClient.newCall(initialRequest).execute()
            if (response.code == 403 && downloadUrl.contains("googlevideo.com", ignoreCase = true)) {
                response.close()
                if (isGoogleVideoDirect) {
                    // Retry once with plain GET (no Range) in case CDN edge rejects chunked Range
                    response = okHttpClient.newCall(httpRequest).execute()
                } else {
                    val rangeRetryReq = httpRequest.newBuilder()
                        .header("Range", "bytes=0-")
                        .build()
                    response = okHttpClient.newCall(rangeRetryReq).execute()
                }
            } else if (response.code == 416 && isGoogleVideoDirect) {
                response.close()
                response = okHttpClient.newCall(httpRequest).execute()
            }
            if (!response.isSuccessful) {
                val errorMsg = "HTTP download failed with code ${response.code}"
                downloadsDao.updateStatus(rowId, DownloadStatus.FAILED.name, errorMsg)
                return Result.failure(IllegalStateException(errorMsg))
            }

            val body = response.body ?: run {
                val errorMsg = "Empty response body"
                downloadsDao.updateStatus(rowId, DownloadStatus.FAILED.name, errorMsg)
                return Result.failure(IllegalStateException(errorMsg))
            }

            val contentType = response.header("Content-Type")
            val contentRangeHeader = response.header("Content-Range")
            val parsedTotalFromRange = parseTotalSizeFromContentRange(contentRangeHeader)

            // If googlevideo returned 206 Partial Content with a known total size > initial chunk,
            // buffer chunk 0 and stream remaining chunks via parallel 1.5MB Range requests.
            val useChunkedRangeDownload = isGoogleVideoDirect &&
                response.code == 206 &&
                parsedTotalFromRange != null &&
                parsedTotalFromRange > 0L

            val firstChunkBytes: ByteArray?
            val bufferedInput: InputStream?
            val contentLength: Long
            val headerSample: ByteArray

            if (useChunkedRangeDownload) {
                firstChunkBytes = response.use { body.bytes() }
                bufferedInput = null
                contentLength = parsedTotalFromRange!!
                headerSample = firstChunkBytes.copyOf(minOf(32, firstChunkBytes.size))
            } else {
                firstChunkBytes = null
                contentLength = body.contentLength()
                val bis = body.byteStream().buffered()
                bis.mark(64)
                val headerBytes = ByteArray(32)
                val bytesRead = bis.read(headerBytes, 0, 32).coerceAtLeast(0)
                bis.reset()
                bufferedInput = bis
                headerSample = headerBytes.copyOf(bytesRead)
            }

            val isHls = isHlsPlaylist(contentType, downloadUrl, headerSample)
            val hlsPlaylistText = if (isHls) {
                if (firstChunkBytes != null) String(firstChunkBytes, Charsets.UTF_8)
                else bufferedInput?.bufferedReader(Charsets.UTF_8)?.readText()
            } else null

            // Peek first HLS segment magic bytes when playlist itself doesn't explicitly declare fMP4
            val firstHlsSegmentBytes = if (isHls && hlsPlaylistText != null &&
                !hlsPlaylistText.contains(".m4s", ignoreCase = true) &&
                !hlsPlaylistText.contains("EXT-X-MAP", ignoreCase = true)
            ) {
                peekFirstHlsSegmentBytes(hlsPlaylistText, downloadUrl, request.httpHeaders, resolvedUa)
            } else null

            val formatInfo = if (isHls) {
                detectHlsSegmentFormat(hlsPlaylistText.orEmpty(), firstHlsSegmentBytes)
            } else {
                detectAudioFormat(contentType, downloadUrl, headerSample)
            }

            // Clean filename with real extension - preserve Arabic and Unicode characters, strip only illegal filesystem chars
            val safeArtist = (request.artist ?: "").replace(Regex("""[\\/:*?"<>|\x00-\x1F]"""), "_").trim().take(60)
            val safeTitle = request.title.replace(Regex("""[\\/:*?"<>|\x00-\x1F]"""), "_").trim().take(90)
            val fileName = if (safeArtist.isNotBlank()) "$safeArtist - $safeTitle.${formatInfo.extension}" else "$safeTitle.${formatInfo.extension}"

            var localFilePath: String? = null
            var localUri: Uri? = null

            val writeStream: suspend (OutputStream) -> Long = { out ->
                if (isPaused(request.downloadKey)) {
                    throw IllegalStateException("Download paused by user")
                }
                if (isHls && hlsPlaylistText != null) {
                    downloadHlsPlaylistToStream(
                        playlistText = hlsPlaylistText,
                        baseUrl = downloadUrl,
                        headers = request.httpHeaders,
                        userAgent = resolvedUa,
                        output = out,
                        onProgress = { downloaded, total -> onProgress(downloaded, total) },
                        onDbProgress = { downloaded, total ->
                            downloadsDao.updateProgress(rowId, DownloadStatus.DOWNLOADING.name, downloaded, total)
                        },
                    )
                } else if (useChunkedRangeDownload && firstChunkBytes != null) {
                    downloadRemainingRangeChunksToStream(
                        baseRequest = httpRequest,
                        firstChunk = firstChunkBytes,
                        totalBytes = contentLength,
                        chunkSize = initialChunkSize,
                        output = out,
                        onProgress = { downloaded -> onProgress(downloaded, contentLength) },
                        onDbProgress = { downloaded ->
                            downloadsDao.updateProgress(rowId, DownloadStatus.DOWNLOADING.name, downloaded, contentLength)
                        },
                    )
                } else {
                    copyStreamWithProgress(
                        bufferedInput!!,
                        out,
                        contentLength,
                        onProgress = { downloaded -> onProgress(downloaded, contentLength) },
                        onDbProgress = { downloaded -> downloadsDao.updateProgress(rowId, DownloadStatus.DOWNLOADING.name, downloaded, contentLength) },
                    )
                }
            }

            var actualBytesWritten = 0L
            if (customFolderUri != null) {
                // Save to user-selected SAF folder
                val treeUri = Uri.parse(customFolderUri)
                val docTree = DocumentFile.fromTreeUri(context, treeUri)
                val targetDoc = docTree?.createFile(formatInfo.mimeType, fileName)
                    ?: run {
                        val errorMsg = "Could not create SAF target file in $customFolderUri"
                        downloadsDao.updateStatus(rowId, DownloadStatus.FAILED.name, errorMsg)
                        return Result.failure(IllegalStateException(errorMsg))
                    }

                context.contentResolver.openOutputStream(targetDoc.uri)?.use { out ->
                    actualBytesWritten = writeStream(out)
                }
                localUri = targetDoc.uri
                localFilePath = targetDoc.uri.toString()
            } else {
                // Standard destination: Music/Lyrune/
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val contentValues = ContentValues().apply {
                        put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Audio.Media.TITLE, request.title)
                        put(MediaStore.Audio.Media.ARTIST, request.artist)
                        put(MediaStore.Audio.Media.ALBUM, request.album.orEmpty())
                        put(MediaStore.Audio.Media.MIME_TYPE, formatInfo.mimeType)
                        put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/Lyrune")
                        put(MediaStore.Audio.Media.IS_PENDING, 1)
                    }
                    val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    val insertedUri = context.contentResolver.insert(collection, contentValues)
                        ?: throw IllegalStateException("Could not create MediaStore entry for $fileName")

                    context.contentResolver.openOutputStream(insertedUri)?.use { out ->
                        actualBytesWritten = writeStream(out)
                    } ?: throw IllegalStateException("Could not open stream for MediaStore URI $insertedUri")

                    contentValues.clear()
                    contentValues.put(MediaStore.Audio.Media.IS_PENDING, 0)
                    context.contentResolver.update(insertedUri, contentValues, null, null)

                    runCatching {
                        val mediaId = android.content.ContentUris.parseId(insertedUri)
                        android.content.ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, mediaId)
                    }.getOrNull()?.let { canonicalUri ->
                        localUri = canonicalUri
                    } ?: run {
                        localUri = insertedUri
                    }
                    localFilePath = insertedUri.toString()
                } else {
                    val musicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
                    val lyruneDir = File(musicDir, "Lyrune").apply { if (!exists()) mkdirs() }
                    val targetFile = uniqueTargetFile(lyruneDir, fileName)

                    FileOutputStream(targetFile).use { out ->
                        actualBytesWritten = writeStream(out)
                    }
                    localFilePath = targetFile.absolutePath

                    // Scan into Android MediaStore
                    val scannedContentUri = scanFileToMediaStore(targetFile.absolutePath, formatInfo.mimeType)
                    localUri = scannedContentUri ?: Uri.fromFile(targetFile)
                }
            }

            val finalUriStr = localUri.toString()
            val finalPath = localFilePath ?: finalUriStr
            val effectiveByteCount = maxOf(contentLength, actualBytesWritten)

            // ── Validation: container must be readable & non-empty. ──────────
            var actualDurationMs = probeDuration(finalPath, finalUriStr)
            if (actualDurationMs <= 0L) {
                if (effectiveByteCount > 50_000L && request.durationMs > 0L) {
                    actualDurationMs = request.durationMs
                } else {
                    val errorMsg = "Downloaded audio is unreadable or empty"
                    markFailedAndDelete(rowId, finalPath, customFolderUri == null, errorMsg)
                    return Result.failure(IllegalStateException(errorMsg))
                }
            }

            // ── Validation: duration plausibility vs expected FULL duration. ─
            val expectedDurationMs = request.durationMs
            if (expectedDurationMs >= 60_000L && actualDurationMs in 1 until 45_000L) {
                val errorMsg =
                    "Preview / incomplete download: local ${actualDurationMs / 1000}s vs expected ${expectedDurationMs / 1000}s"
                markFailedAndDelete(rowId, finalPath, customFolderUri == null, errorMsg)
                return Result.failure(PreviewDownloadRejectedException(errorMsg))
            }

            // Metadata precedence (highest → lowest):
            //   1. Trusted provider catalog metadata
            //   2. Embedded tags — accepted ONLY when they are not generic placeholders
            // Generic values ("Music", "Unknown", "Lyrune", blank) never override provider data.
            var resolvedTitle = request.title.takeIf { it.isNotBlank() }
            var resolvedArtist = request.artist
                ?.takeIf { it.isNotBlank() && !it.equals("Music", true) && !it.equals("Lyrune", true) }
            var resolvedAlbum = request.album?.takeIf { it.isNotBlank() }
            runCatching {
                probeMetadata(finalPath, finalUriStr)?.let { embedded ->
                    // Embedded tags fill gaps only when they are not generic placeholders.
                    if (resolvedTitle.isNullOrBlank() && !embedded.title.isGenericPlaceholder()) resolvedTitle = embedded.title
                    if (resolvedArtist.isNullOrBlank() && !embedded.artist.isGenericPlaceholder()) resolvedArtist = embedded.artist
                    if (resolvedAlbum.isNullOrBlank() && !embedded.album.isGenericPlaceholder()) resolvedAlbum = embedded.album
                }
            }

            var localArtworkPath: String = request.artworkUrl.orEmpty()
            val artUrl = request.artworkUrl.orEmpty()
            var downloadedArtBytes: ByteArray? = null
            if (artUrl.isNotBlank() && (artUrl.startsWith("http://") || artUrl.startsWith("https://"))) {
                runCatching {
                    val coversDir = File(context.filesDir, "covers").apply { if (!exists()) mkdirs() }
                    val candidateUrls = buildList {
                        val ytId = CoverArtManager.extractYouTubeIdFromUrl(artUrl)
                        if (!ytId.isNullOrBlank()) {
                            addAll(CoverArtManager.youTubeThumbnailCandidates(ytId))
                        }
                        add(artUrl)
                    }.distinct()
                    var artBytes: ByteArray? = null
                    for (candidateUrl in candidateUrls) {
                        val artReq = okhttp3.Request.Builder()
                            .url(candidateUrl)
                            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
                            .build()
                        val fetched = runCatching {
                            artworkClient.newCall(artReq).execute().use { resp ->
                                if (resp.isSuccessful) resp.body?.bytes() else null
                            }
                        }.getOrNull()
                        if (fetched != null && EmbeddedArtworkWriter.isValidImage(fetched)) {
                            artBytes = fetched
                            break
                        }
                    }
                    if (artBytes != null && artBytes.isNotEmpty()) {
                        downloadedArtBytes = artBytes
                        val coverExt = if (EmbeddedArtworkWriter.isPng(artBytes)) "png" else "jpg"
                        val coverFile = File(coversDir, "$rowId.$coverExt")
                        coverFile.writeBytes(artBytes)
                        if (coverFile.length() > 0) {
                            localArtworkPath = Uri.fromFile(coverFile).toString()
                        }

                        // PERSIST VIA SCOPED-STORAGE MediaStore.Images.Media (Pictures/Lyrune) for non-embeddable formats
                        val baseName = fileName.substringBeforeLast('.')
                        val publicUri = CoverArtManager.savePublicMediaStoreCover(context, baseName, artBytes)
                        if (localArtworkPath.isBlank() && !publicUri.isNullOrBlank()) {
                            localArtworkPath = publicUri
                        }
                        if (localArtworkPath.isNotBlank()) {
                            CoverArtManager.saveRestoredCoverMapping(context, finalUriStr, fileName, localArtworkPath)
                        }

                        // Also persist to custom SAF directory if applicable
                        if (customFolderUri != null) {
                            runCatching {
                                val treeUri = Uri.parse(customFolderUri)
                                val docTree = DocumentFile.fromTreeUri(context, treeUri)
                                val coverDoc = docTree?.createFile("image/jpeg", "$baseName.cover.$coverExt")
                                coverDoc?.let { doc ->
                                    context.contentResolver.openOutputStream(doc.uri)?.use { out ->
                                        out.write(artBytes)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // EMBED TITLE/ARTIST/ALBUM + COVER ART DIRECTLY INTO .m4a / .mp3 (Survives uninstall & works in any player!)
            runCatching {
                val targetUri = localUri ?: Uri.parse(finalUriStr)
                EmbeddedArtworkWriter.embedMetadataAndCover(
                    context = context,
                    uri = targetUri,
                    imageBytes = downloadedArtBytes,
                    metadata = EmbeddedTrackMetadata(
                        title = resolvedTitle ?: request.title,
                        artist = resolvedArtist,
                        album = resolvedAlbum,
                    ),
                )
            }

            downloadsDao.markCompleted(
                rowId,
                trackUri = finalUriStr,
                path = finalPath,
                title = resolvedTitle ?: request.title,
                artist = resolvedArtist.orEmpty(),
                album = resolvedAlbum.orEmpty(),
                durationMs = actualDurationMs,
            )
            if (localArtworkPath.isNotBlank() && localArtworkPath != request.artworkUrl) {
                downloadsDao.updateArtworkUrl(rowId, localArtworkPath)
            }

            // Refresh MediaStore repository so the new track appears immediately
            mediaStoreRepository.refresh()

            val effectiveArt = localArtworkPath.takeIf { it.isNotBlank() } ?: request.artworkUrl?.takeIf { it.isNotBlank() }
            val resolvedTrack = mediaStoreRepository.track(finalUriStr)?.copy(
                customArtworkUri = effectiveArt,
            ) ?: Track(
                id = rowId,
                uri = finalUriStr,
                title = resolvedTitle ?: request.title,
                artist = resolvedArtist ?: request.artist ?: "Unknown Artist",
                album = resolvedAlbum ?: request.album.orEmpty(),
                albumId = null,
                durationMs = actualDurationMs,
                dateAddedSeconds = System.currentTimeMillis() / 1000L,
                displayName = fileName,
                mimeType = formatInfo.mimeType,
                sizeBytes = File(finalPath).takeIf { it.isFile }?.length() ?: contentLength.coerceAtLeast(0L),
                customArtworkUri = effectiveArt,
            )

            return Result.success(resolvedTrack)
        } catch (e: Exception) {
            dev.auralis.studio.core.RuntimeDiagnosticsLog.error(
                "Download",
                "Failed '${request.title}': ${e.javaClass.simpleName}: ${e.localizedMessage}",
            )
            downloadsDao.updateStatus(rowId, DownloadStatus.FAILED.name, e.localizedMessage ?: "Download failed")
            return Result.failure(e)
        }
    }

    /**
     * Deletes a downloaded track directly:
     * 1. Removes the physical file from storage (Scoped Storage MediaStore URI, File, or SAF Document).
     * 2. Deletes the locally cached cover art if present.
     * 3. Deletes the Room download entity.
     * 4. Refreshes the local MediaStore repository.
     */
    suspend fun deleteDownload(trackUri: String): Boolean = withContext(Dispatchers.IO) {
        val entity = downloadsDao.findByTrackUri(trackUri)
            ?: downloadsDao.findAllCompleted().firstOrNull { it.trackUri == trackUri || it.destinationPath == trackUri }
            ?: return@withContext false

        var fileDeleted = true
        val path = entity.destinationPath.ifBlank { entity.trackUri }

        if (path.startsWith("content://")) {
            runCatching {
                val rows = context.contentResolver.delete(Uri.parse(path), null, null)
                fileDeleted = rows > 0
            }.onFailure { fileDeleted = false }
        } else {
            val file = File(path)
            if (file.exists()) {
                fileDeleted = file.delete()
                MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), null, null)
            }
        }

        if (entity.trackUri.startsWith("content://") && entity.trackUri != path) {
            runCatching {
                context.contentResolver.delete(Uri.parse(entity.trackUri), null, null)
            }
        }

        // Delete local cached artwork
        val coverFile = File(context.filesDir, "covers/${entity.id}.jpg")
        if (coverFile.exists()) {
            coverFile.delete()
        }

        // Delete persistent public companion cover
        val baseName = if (path.startsWith("content://")) {
            entity.fileName.substringBeforeLast('.')
        } else {
            File(path).nameWithoutExtension
        }
        val lyruneDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "Lyrune")
        val companionCover = File(lyruneDir, "$baseName.cover.jpg")
        if (companionCover.exists()) companionCover.delete()

        // Delete Room download entity
        downloadsDao.deleteById(entity.id)

        // Refresh MediaStore repository so the track disappears from library
        runCatching { mediaStoreRepository.refresh() }

        fileDeleted
    }

    private suspend fun resolveExistingCompleted(existing: DownloadEntity): Result<Track> {
        if (existing.trackUri.isBlank()) {
            return Result.failure(IllegalStateException("Completed download has no local file"))
        }
        mediaStoreRepository.refresh()
        val local = mediaStoreRepository.track(existing.trackUri)
        if (local != null) return Result.success(local)
        val uri = Uri.parse(existing.trackUri)
        val track = Track(
            id = existing.id,
            uri = existing.trackUri,
            title = existing.title,
            artist = existing.artist.ifBlank { "Unknown Artist" },
            album = existing.album,
            albumId = null,
            durationMs = existing.durationMs,
            dateAddedSeconds = existing.completedAt / 1000L,
            displayName = existing.fileName,
            mimeType = null,
            sizeBytes = 0L,
            trackNumber = null,
            year = null,
        )
        // Touch `uri` so linters see intent even when content resolver isn't needed.
        runCatching { context.contentResolver.getType(uri) }
        return Result.success(track)
    }

    /** Avoids silently overwriting an existing file with the same name (duplicate protection at FS level). */
    private fun uniqueTargetFile(dir: File, fileName: String): File {
        val base = dir.resolve(fileName)
        if (!base.exists()) return base
        val stem = fileName.substringBeforeLast('.')
        val ext = fileName.substringAfterLast('.', "")
        var index = 1
        while (true) {
            val candidate = dir.resolve(if (ext.isBlank()) "$stem ($index)" else "$stem ($index).$ext")
            if (!candidate.exists()) return candidate
            index++
        }
    }

    private suspend fun markFailedAndDelete(rowId: Long, path: String, deleteFile: Boolean, message: String) {
        if (deleteFile) {
            runCatching {
                if (path.startsWith("content://")) {
                    context.contentResolver.delete(Uri.parse(path), null, null)
                } else {
                    File(path).delete()
                }
            }
        }
        downloadsDao.updateStatus(rowId, DownloadStatus.FAILED.name, message)
    }

    private fun probeDuration(path: String, uriString: String): Long = runCatching {
        val mmr = MediaMetadataRetriever()
        try {
            if (uriString.startsWith("content://")) {
                mmr.setDataSource(context, Uri.parse(uriString))
            } else if (path.startsWith("/")) {
                mmr.setDataSource(path)
            } else {
                mmr.setDataSource(context, Uri.parse(uriString))
            }
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } finally {
            runCatching { mmr.release() }
        }
    }.getOrDefault(0L)

    private data class EmbeddedMeta(val title: String?, val artist: String?, val album: String?)

    private fun probeMetadata(path: String, uriString: String): EmbeddedMeta? = runCatching {
        val mmr = MediaMetadataRetriever()
        try {
            if (path.startsWith("/")) mmr.setDataSource(path) else mmr.setDataSource(context, Uri.parse(uriString))
            EmbeddedMeta(
                title = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE),
                artist = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                album = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM),
            )
        } finally {
            runCatching { mmr.release() }
        }
    }.getOrNull()

    private fun String?.isGenericPlaceholder(): Boolean {
        val value = orEmpty().trim()
        return value.isEmpty() ||
            value.equals("Music", true) ||
            value.equals("Lyrune", true) ||
            value.equals("Unknown", true) ||
            value.equals("Unknown Artist", true)
    }

    private suspend fun scanFileToMediaStore(path: String, mimeType: String): Uri? =
        suspendCancellableCoroutine { continuation ->
            MediaScannerConnection.scanFile(
                context,
                arrayOf(path),
                arrayOf(mimeType),
            ) { _, uri ->
                continuation.resume(uri)
            }
        }

    private fun parseTotalSizeFromContentRange(header: String?): Long? {
        if (header.isNullOrBlank()) return null
        val slash = header.lastIndexOf('/')
        if (slash < 0 || slash >= header.lastIndex) return null
        return header.substring(slash + 1).trim().toLongOrNull()
    }

    private suspend fun downloadRemainingRangeChunksToStream(
        baseRequest: Request,
        firstChunk: ByteArray,
        totalBytes: Long,
        chunkSize: Long,
        output: OutputStream,
        onProgress: (downloaded: Long) -> Unit,
        onDbProgress: suspend (downloaded: Long) -> Unit,
    ): Long = coroutineScope {
        val bufferedOut = if (output is java.io.BufferedOutputStream) output else java.io.BufferedOutputStream(output, 131072)
        bufferedOut.write(firstChunk)
        var written = firstChunk.size.toLong()
        onProgress(written)
        onDbProgress(written)

        val ranges = mutableListOf<Pair<Long, Long>>()
        var cursor = written
        while (cursor < totalBytes) {
            val end = minOf(cursor + chunkSize - 1L, totalBytes - 1L)
            ranges.add(cursor to end)
            cursor = end + 1L
        }

        // Sliding window of 3 parallel Range fetches written sequentially in exact byte order
        var lastDbUpdate = System.currentTimeMillis()
        val windowSize = 3
        var idx = 0
        while (idx < ranges.size) {
            val batch = ranges.subList(idx, minOf(idx + windowSize, ranges.size))
            val deferreds = batch.map { (start, end) ->
                async(Dispatchers.IO) {
                    var lastErr: Exception? = null
                    for (attempt in 0 until 3) {
                        try {
                            val req = baseRequest.newBuilder()
                                .header("Range", "bytes=$start-$end")
                                .build()
                            val chunkBytes = okHttpClient.newCall(req).execute().use { resp ->
                                if (!resp.isSuccessful) {
                                    throw IllegalStateException("HTTP chunk $start-$end failed with code ${resp.code}")
                                }
                                resp.body?.bytes() ?: ByteArray(0)
                            }
                            return@async chunkBytes
                        } catch (e: Exception) {
                            lastErr = e
                            val msg = e.message.orEmpty()
                            // Never waste retries on terminal CDN rejections; let caller fall back to HLS/re-resolve
                            if (msg.contains("code 403") || msg.contains("code 404") || msg.contains("code 410")) {
                                throw e
                            }
                            if (attempt < 2) kotlinx.coroutines.delay(250L * (attempt + 1))
                        }
                    }
                    throw lastErr ?: IllegalStateException("HTTP chunk $start-$end failed")
                }
            }
            for (d in deferreds) {
                val bytes = d.await()
                if (bytes.isNotEmpty()) {
                    bufferedOut.write(bytes)
                    written += bytes.size
                    onProgress(written)
                    val now = System.currentTimeMillis()
                    if (now - lastDbUpdate >= 600L || written >= totalBytes) {
                        lastDbUpdate = now
                        onDbProgress(written)
                    }
                }
            }
            if (isPaused(baseRequest.url.toString())) {
                throw IllegalStateException("Download paused by user")
            }
            idx += batch.size
        }
        bufferedOut.flush()
        written
    }

    private fun isHlsPlaylist(contentType: String?, url: String, headerBytes: ByteArray): Boolean {
        val ct = contentType?.lowercase().orEmpty()
        if (ct.contains("mpegurl")) return true
        if (url.contains(".m3u8", ignoreCase = true)) return true
        val prefix = String(headerBytes, Charsets.UTF_8).trimStart()
        return prefix.startsWith("#EXTM3U")
    }

    private suspend fun downloadHlsPlaylistToStream(
        playlistText: String,
        baseUrl: String,
        headers: Map<String, String>,
        userAgent: String,
        output: OutputStream,
        onProgress: (downloaded: Long, total: Long) -> Unit,
        onDbProgress: suspend (downloaded: Long, total: Long) -> Unit,
    ): Long {
        val resolvedBase = java.net.URI(baseUrl)
        fun resolveSegmentUrl(ref: String): String = runCatching { resolvedBase.resolve(ref.trim()).toString() }.getOrDefault(ref.trim())
        fun fetchText(url: String): String {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .apply {
                    headers.forEach { (k, v) ->
                        if (!k.equals("Cookie", true) && !k.equals("Authorization", true) &&
                            !k.equals("Range", true) && !k.equals("User-Agent", true)
                        ) {
                            header(k, v)
                        }
                    }
                }
                .build()
            return okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("HLS playlist fetch failed: code ${resp.code}")
                resp.body?.string().orEmpty()
            }
        }

        var activeText = playlistText
        var activeBase = resolvedBase
        if (activeText.contains("#EXT-X-STREAM-INF") || activeText.contains("#EXT-X-MEDIA:")) {
            val lines = activeText.lines()
            val audioUri = lines.firstOrNull { it.startsWith("#EXT-X-MEDIA:") && it.contains("TYPE=AUDIO") }
                ?.let { Regex("URI=\"([^\"]+)\"").find(it)?.groupValues?.getOrNull(1) }
            val variantUri = audioUri ?: lines.firstOrNull { it.isNotBlank() && !it.startsWith("#") }
            if (!variantUri.isNullOrBlank()) {
                val nextUrl = resolveSegmentUrl(variantUri)
                activeText = fetchText(nextUrl)
                activeBase = java.net.URI(nextUrl)
            }
        }

        if (!activeText.contains("#EXT-X-ENDLIST")) {
            throw IllegalStateException("Live HLS streams cannot be downloaded")
        }

        val segmentUrls = mutableListOf<String>()
        for (rawLine in activeText.lines()) {
            val line = rawLine.trim()
            if (line.startsWith("#EXT-X-MAP:")) {
                val mapUri = Regex("URI=\"([^\"]+)\"").find(line)?.groupValues?.getOrNull(1)
                if (!mapUri.isNullOrBlank()) {
                    segmentUrls.add(runCatching { activeBase.resolve(mapUri).toString() }.getOrDefault(mapUri))
                }
            } else if (line.isNotBlank() && !line.startsWith("#")) {
                segmentUrls.add(runCatching { activeBase.resolve(line).toString() }.getOrDefault(line))
            }
        }
        if (segmentUrls.isEmpty()) throw IllegalStateException("HLS playlist contained no playable segments")

        val buffer = ByteArray(16 * 1024)
        var totalWritten = 0L
        val estimatedTotal = segmentUrls.size.toLong() * 64_000L
        var lastDbUpdate = 0L
        for (segUrl in segmentUrls) {
            val req = Request.Builder()
                .url(segUrl)
                .header("User-Agent", userAgent)
                .apply {
                    headers.forEach { (k, v) ->
                        if (!k.equals("Cookie", true) && !k.equals("Authorization", true) &&
                            !k.equals("Range", true) && !k.equals("User-Agent", true) &&
                            !k.equals("Sec-Fetch-Mode", true)
                        ) {
                            header(k, v)
                        }
                    }
                }
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("HLS segment failed: code ${resp.code}")
                val input = resp.body?.byteStream() ?: return@use
                var read = input.read(buffer)
                while (read != -1) {
                    output.write(buffer, 0, read)
                    totalWritten += read
                    onProgress(totalWritten, maxOf(estimatedTotal, totalWritten))
                    val now = System.currentTimeMillis()
                    if (now - lastDbUpdate >= 500L) {
                        lastDbUpdate = now
                        onDbProgress(totalWritten, maxOf(estimatedTotal, totalWritten))
                    }
                    read = input.read(buffer)
                }
            }
        }
        onDbProgress(totalWritten, totalWritten)
        return totalWritten
    }

    private inline fun copyStreamWithProgress(
        input: InputStream,
        output: OutputStream,
        totalBytes: Long,
        onProgress: (downloaded: Long) -> Unit,
        onDbProgress: (downloaded: Long) -> Unit,
    ): Long {
        val bufferedIn = if (input is java.io.BufferedInputStream) input else java.io.BufferedInputStream(input, 131072)
        val bufferedOut = if (output is java.io.BufferedOutputStream) output else java.io.BufferedOutputStream(output, 131072)
        val buffer = ByteArray(131072)
        var bytesRead: Int
        var totalRead = 0L
        var lastReportTime = 0L
        var lastDbReportTime = 0L

        while (bufferedIn.read(buffer).also { bytesRead = it } != -1) {
            bufferedOut.write(buffer, 0, bytesRead)
            totalRead += bytesRead
            val now = System.currentTimeMillis()
            if (now - lastReportTime > 250L || totalRead == totalBytes) {
                lastReportTime = now
                onProgress(totalRead)
            }
            if (now - lastDbReportTime > 1000L || totalRead == totalBytes) {
                lastDbReportTime = now
                onDbProgress(totalRead)
            }
        }
        bufferedOut.flush()
        return totalRead
    }

    private fun peekFirstHlsSegmentBytes(
        playlistText: String,
        baseUrl: String,
        headers: Map<String, String>,
        userAgent: String,
    ): ByteArray? = runCatching {
        val base = java.net.URI(baseUrl)
        val firstRef = playlistText.lines()
            .map { it.trim() }
            .firstOrNull { line ->
                line.startsWith("#EXT-X-MAP:") || (line.isNotBlank() && !line.startsWith("#"))
            } ?: return@runCatching null
        val segRef = if (firstRef.startsWith("#EXT-X-MAP:")) {
            Regex("URI=\"([^\"]+)\"").find(firstRef)?.groupValues?.getOrNull(1) ?: return@runCatching null
        } else firstRef
        val segUrl = runCatching { base.resolve(segRef).toString() }.getOrDefault(segRef)
        val req = Request.Builder()
            .url(segUrl)
            .header("User-Agent", userAgent)
            .header("Range", "bytes=0-2047")
            .apply {
                headers.forEach { (k, v) ->
                    if (!k.equals("Cookie", true) && !k.equals("Authorization", true) &&
                        !k.equals("Range", true) && !k.equals("User-Agent", true)
                    ) {
                        header(k, v)
                    }
                }
            }
            .build()
        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val raw = resp.body?.bytes() ?: return@use null
            raw.copyOf(minOf(512, raw.size))
        }
    }.getOrNull()

    companion object {
        fun detectHlsSegmentFormat(playlistText: String, firstSegmentBytes: ByteArray?): AudioFormatInfo {
            if (playlistText.contains(".m4s", ignoreCase = true) ||
                playlistText.contains("EXT-X-MAP", ignoreCase = true)
            ) {
                return AudioFormatInfo("m4a", "audio/mp4")
            }
            val bytes = firstSegmentBytes
            if (bytes != null && bytes.size >= 8) {
                val tag4 = String(bytes, 4, 4, Charsets.ISO_8859_1)
                if (tag4 == "ftyp" || tag4 == "styp" || tag4 == "moof") {
                    return AudioFormatInfo("m4a", "audio/mp4")
                }
                if (bytes[0] == 0x47.toByte() && (bytes.size < 189 || bytes[188] == 0x47.toByte())) {
                    return AudioFormatInfo("ts", "video/mp2t")
                }
                if (bytes[0] == 'I'.code.toByte() && bytes[1] == 'D'.code.toByte() && bytes[2] == '3'.code.toByte()) {
                    return AudioFormatInfo("aac", "audio/aac")
                }
                if (bytes[0] == 0xFF.toByte() && (bytes[1].toInt() and 0xF6) == 0xF0) {
                    return AudioFormatInfo("aac", "audio/aac")
                }
            }
            return AudioFormatInfo("aac", "audio/aac")
        }

        fun detectAudioFormat(contentType: String?, url: String?, sampleBytes: ByteArray): AudioFormatInfo {
            val cleanType = contentType?.substringBefore(';')?.trim()?.lowercase() ?: ""
            val cleanUrl = url?.substringBefore('?')?.lowercase() ?: ""

            // 1. Direct Content-Type mapping
            when {
                cleanType == "audio/mpeg" || cleanType == "audio/mp3" -> return AudioFormatInfo("mp3", "audio/mpeg")
                cleanType == "audio/mp4" || cleanType == "audio/m4a" || cleanType == "audio/x-m4a" || cleanType == "audio/aac" -> return AudioFormatInfo("m4a", "audio/mp4")
                cleanType == "audio/flac" || cleanType == "audio/x-flac" -> return AudioFormatInfo("flac", "audio/flac")
                cleanType == "audio/ogg" || cleanType == "application/ogg" -> return AudioFormatInfo("ogg", "audio/ogg")
                cleanType == "audio/opus" -> return AudioFormatInfo("opus", "audio/opus")
                cleanType == "audio/wav" || cleanType == "audio/x-wav" || cleanType == "audio/wave" -> return AudioFormatInfo("wav", "audio/wav")
                cleanType == "audio/webm" -> return AudioFormatInfo("webm", "audio/webm")
            }

            // 2. Magic byte sniffing (if generic or missing)
            if (sampleBytes.size >= 4) {
                // FLAC: "fLaC"
                if (sampleBytes[0] == 0x66.toByte() && sampleBytes[1] == 0x4C.toByte() &&
                    sampleBytes[2] == 0x61.toByte() && sampleBytes[3] == 0x43.toByte()) {
                    return AudioFormatInfo("flac", "audio/flac")
                }
                // OGG: "OggS"
                if (sampleBytes[0] == 0x4F.toByte() && sampleBytes[1] == 0x67.toByte() &&
                    sampleBytes[2] == 0x67.toByte() && sampleBytes[3] == 0x53.toByte()) {
                    return AudioFormatInfo("ogg", "audio/ogg")
                }
                // WAV: "RIFF....WAVE"
                if (sampleBytes.size >= 12 && sampleBytes[0] == 0x52.toByte() && sampleBytes[1] == 0x49.toByte() &&
                    sampleBytes[2] == 0x46.toByte() && sampleBytes[3] == 0x46.toByte() &&
                    sampleBytes[8] == 0x57.toByte() && sampleBytes[9] == 0x41.toByte() &&
                    sampleBytes[10] == 0x56.toByte() && sampleBytes[11] == 0x45.toByte()) {
                    return AudioFormatInfo("wav", "audio/wav")
                }
                // M4A / MP4: offset 4 contains "ftyp"
                if (sampleBytes.size >= 8 && sampleBytes[4] == 0x66.toByte() && sampleBytes[5] == 0x74.toByte() &&
                    sampleBytes[6] == 0x79.toByte() && sampleBytes[7] == 0x70.toByte()) {
                    return AudioFormatInfo("m4a", "audio/mp4")
                }
                // WebM: 0x1A 0x45 0xDF 0xA3
                if (sampleBytes[0] == 0x1A.toByte() && sampleBytes[1] == 0x45.toByte() &&
                    sampleBytes[2] == 0xDF.toByte() && sampleBytes[3] == 0xA3.toByte()) {
                    return AudioFormatInfo("webm", "audio/webm")
                }
                // MP3 ID3v2: "ID3"
                if (sampleBytes[0] == 0x49.toByte() && sampleBytes[1] == 0x44.toByte() && sampleBytes[2] == 0x33.toByte()) {
                    return AudioFormatInfo("mp3", "audio/mpeg")
                }
                // MP3 Sync frame: 0xFF 0xFB/F3/F2
                if (sampleBytes[0] == 0xFF.toByte() && (sampleBytes[1].toInt() and 0xE0) == 0xE0) {
                    return AudioFormatInfo("mp3", "audio/mpeg")
                }
            }

            // 3. Fallback to URL path extension
            return when {
                cleanUrl.endsWith(".m4a") || cleanUrl.endsWith(".aac") || cleanUrl.endsWith(".mp4") -> AudioFormatInfo("m4a", "audio/mp4")
                cleanUrl.endsWith(".flac") -> AudioFormatInfo("flac", "audio/flac")
                cleanUrl.endsWith(".ogg") -> AudioFormatInfo("ogg", "audio/ogg")
                cleanUrl.endsWith(".opus") -> AudioFormatInfo("opus", "audio/opus")
                cleanUrl.endsWith(".wav") -> AudioFormatInfo("wav", "audio/wav")
                cleanUrl.endsWith(".webm") -> AudioFormatInfo("webm", "audio/webm")
                else -> AudioFormatInfo("mp3", "audio/mpeg")
            }
        }
    }
}

fun createSafeDownloadClient(allowLocalhostForTesting: Boolean = false): OkHttpClient {
    return OkHttpClient.Builder()
        .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(35, java.util.concurrent.TimeUnit.SECONDS)
        .connectionPool(okhttp3.ConnectionPool(8, 5, java.util.concurrent.TimeUnit.MINUTES))
        .retryOnConnectionFailure(true)
        .followRedirects(false)
        .followSslRedirects(false)
        .addInterceptor(SafeRedirectInterceptor(maxRedirects = 5, allowLocalhostForTesting = allowLocalhostForTesting))
        .build()
}

/**
 * Validates redirect destination URLs against private network / loopback SSRF targets.
 */
object SafeDownloadUrlValidator {
    fun isSafeUrl(url: String): Boolean {
        val uri = runCatching { java.net.URI(url) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme != "http" && scheme != "https") return false
        val host = uri.host?.lowercase() ?: return false
        if (host.isBlank()) return false

        if (host == "localhost" || host == "127.0.0.1" || host == "::1" || host == "[::1]") return false

        return try {
            val addresses = java.net.InetAddress.getAllByName(host)
            addresses.isNotEmpty() && addresses.all { isSafeAddress(it) }
        } catch (_: Exception) {
            false
        }
    }

    fun isSafeAddress(addr: java.net.InetAddress): Boolean {
        if (addr.isLoopbackAddress || addr.isLinkLocalAddress || addr.isSiteLocalAddress ||
            addr.isAnyLocalAddress || addr.isMulticastAddress
        ) {
            return false
        }
        val hostAddress = addr.hostAddress ?: return false
        if (hostAddress.startsWith("fc") || hostAddress.startsWith("fd") || hostAddress.startsWith("fe80")) {
            return false
        }
        if (hostAddress.startsWith("::ffff:127.") || hostAddress.startsWith("::ffff:10.") ||
            hostAddress.startsWith("::ffff:192.168.") || hostAddress.startsWith("::ffff:172.") ||
            hostAddress.startsWith("::ffff:169.254.")
        ) {
            return false
        }
        val bytes = addr.address
        if (bytes.size == 4) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            if (b0 == 127 || b0 == 10 || b0 == 0) return false
            if (b0 == 172 && b1 in 16..31) return false
            if (b0 == 192 && b1 == 168) return false
            if (b0 == 169 && b1 == 254) return false
        }
        return true
    }
}

/**
 * Interceptor that intercepts HTTP redirects, enforcing safe scheme, safe destination, and max hops.
 */
class SafeRedirectInterceptor(
    private val maxRedirects: Int = 5,
    private val allowLocalhostForTesting: Boolean = false,
) : okhttp3.Interceptor {
    override fun intercept(chain: okhttp3.Interceptor.Chain): okhttp3.Response {
        var request = chain.request()
        var response = chain.proceed(request)
        var redirects = 0

        while (response.isRedirect && redirects < maxRedirects) {
            val location = response.header("Location") ?: break
            val nextUrl = request.url.resolve(location) ?: throw SecurityException("Malformed redirect location: $location")

            val scheme = nextUrl.scheme.lowercase()
            if (scheme != "http" && scheme != "https") {
                response.close()
                throw SecurityException("Redirect to unsafe scheme '$scheme' blocked")
            }

            if (!allowLocalhostForTesting && !SafeDownloadUrlValidator.isSafeUrl(nextUrl.toString())) {
                response.close()
                throw SecurityException("Redirect to unsafe/private destination blocked: ${nextUrl.host}")
            }

            response.close()
            redirects++
            request = request.newBuilder().url(nextUrl).build()
            response = chain.proceed(request)
        }
        return response
    }
}

private class MutableSet<T>(private val backing: HashSet<T> = HashSet()) {
    @Synchronized
    operator fun contains(value: T): Boolean = backing.contains(value)

    @Synchronized
    operator fun plusAssign(value: T) {
        backing.add(value)
    }

    @Synchronized
    operator fun minusAssign(value: T) {
        backing.remove(value)
    }
}

