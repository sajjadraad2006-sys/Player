package dev.auralis.studio.library

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.online.ProviderResult
import dev.auralis.studio.online.YouTubeCatalogProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Manages persistent cover art storage (embedded inside `.m4a`/`.mp3`, plus MediaStore
 * `Pictures/Lyrune` backup for non-embeddable containers) and on-demand refetching from
 * high-resolution YouTube thumbnails or iTunes Search API (600x600 square art).
 */
object CoverArtManager {

    private const val PREFS_NAME = "lyrune_restored_covers"

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val ytThumbRegex = Regex("""(?:i\.ytimg\.com|img\.youtube\.com)/vi/([A-Za-z0-9_-]{11})/([^/?#]+)""")

    /** Returns the YouTube video ID if [url] is a YouTube thumbnail or watch URL. */
    fun extractYouTubeIdFromUrl(url: String?): String? {
        if (url.isNullOrBlank()) return null
        ytThumbRegex.find(url)?.groupValues?.getOrNull(1)?.let { return it }
        return extractYouTubeVideoId(url)
    }

    /** True for 4:3 YouTube thumbnails that include baked-in black letterbox bars top/bottom. */
    fun isLetterboxedYouTubeThumbnail(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val match = ytThumbRegex.find(url) ?: return false
        val fileName = match.groupValues.getOrNull(2)?.lowercase().orEmpty()
        return fileName == "hqdefault.jpg" || fileName == "sddefault.jpg" || fileName == "default.jpg"
    }

    /**
     * Upgrades low-res 4:3 letterboxed YouTube thumbnails (`hqdefault.jpg`, `sddefault.jpg`)
     * to crisp 16:9 `maxresdefault.jpg` (zero black bars), leaving non-YouTube URLs untouched.
     */
    fun upgradeYouTubeThumbnailUrl(url: String): String {
        val match = ytThumbRegex.find(url) ?: return url
        val videoId = match.groupValues[1]
        val fileName = match.groupValues[2].lowercase()
        return if (fileName == "hqdefault.jpg" || fileName == "sddefault.jpg" || fileName == "default.jpg") {
            "https://i.ytimg.com/vi/$videoId/maxresdefault.jpg"
        } else {
            url
        }
    }

    /** Returns ordered thumbnail URL candidates for a YouTube video (clean 16:9 first). */
    fun youTubeThumbnailCandidates(videoId: String): List<String> = listOf(
        "https://i.ytimg.com/vi/$videoId/maxresdefault.jpg",
        "https://i.ytimg.com/vi/$videoId/mqdefault.jpg",
        "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
    )

    fun saveRestoredCoverMapping(context: Context, trackUri: String, displayName: String, coverUri: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        if (trackUri.isNotBlank()) editor.putString("uri:$trackUri", coverUri)
        val stem = displayName.substringBeforeLast('.').trim().lowercase()
        if (stem.isNotBlank()) editor.putString("stem:$stem", coverUri)
        editor.apply()
    }

    fun getRestoredCoverMapping(context: Context, trackUri: String, displayName: String): String? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val uriHit = prefs.getString("uri:$trackUri", null)?.takeIf(::isReadableCoverUri)
        if (uriHit != null) return uriHit
        val stem = displayName.substringBeforeLast('.').trim().lowercase()
        if (stem.isNotBlank()) {
            val stemHit = prefs.getString("stem:$stem", null)?.takeIf(::isReadableCoverUri)
            if (stemHit != null) return stemHit
        }
        return null
    }

    private fun isReadableCoverUri(uriString: String): Boolean {
        return when {
            uriString.startsWith("file://") -> {
                val path = Uri.parse(uriString).path ?: return false
                File(path).let { it.exists() && it.length() > 64L }
            }
            uriString.startsWith("/") -> File(uriString).let { it.exists() && it.length() > 64L }
            uriString.startsWith("http://") || uriString.startsWith("https://") -> true
            uriString.startsWith("content://") -> true
            else -> false
        }
    }

    /**
     * Persists [artBytes] via Scoped-Storage `MediaStore.Images.Media` (`Pictures/Lyrune`)
     * so non-embeddable audio formats (e.g., `.webm`/`.ogg`) still keep a user-readable cover
     * outside app-private storage.
     */
    fun savePublicMediaStoreCover(context: Context, baseName: String, artBytes: ByteArray): String? {
        if (!EmbeddedArtworkWriter.isValidImage(artBytes)) return null
        val safeBase = baseName.replace(Regex("""[\\/:*?"<>|\x00-\x1F]"""), "_").trim().take(80).ifBlank { "cover" }
        val isPng = EmbeddedArtworkWriter.isPng(artBytes)
        val ext = if (isPng) "png" else "jpg"
        val mime = if (isPng) "image/png" else "image/jpeg"
        val fileName = "$safeBase.cover.$ext"

        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val existingUri = resolver.query(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    arrayOf(MediaStore.Images.Media._ID),
                    "${MediaStore.Images.Media.DISPLAY_NAME} = ?",
                    arrayOf(fileName),
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        android.content.ContentUris.withAppendedId(
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                            cursor.getLong(0),
                        )
                    } else null
                }
                if (existingUri != null) {
                    resolver.openOutputStream(existingUri, "wt")?.use { it.write(artBytes) }
                    return@runCatching existingUri.toString()
                }
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, mime)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Lyrune")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val inserted = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching null
                resolver.openOutputStream(inserted)?.use { it.write(artBytes) }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(inserted, values, null, null)
                inserted.toString()
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Lyrune")
                    .apply { if (!exists()) mkdirs() }
                val target = File(dir, fileName)
                target.writeBytes(artBytes)
                Uri.fromFile(target).toString()
            }
        }.getOrNull()
    }

    /** Downloads image bytes from a URL, checking JPEG/PNG magic bytes. */
    suspend fun fetchImageBytes(url: String): ByteArray? = withContext(Dispatchers.IO) {
        if (url.isBlank() || (!url.startsWith("http://") && !url.startsWith("https://"))) return@withContext null
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val bytes = resp.body?.bytes() ?: return@use null
                bytes.takeIf(EmbeddedArtworkWriter::isValidImage)
            }
        }.getOrNull()
    }

    /**
     * Fetches the best high-res square/clean cover art for [track] using:
     * 1. iTunes Search API (`600x600bb.jpg` — square album art, zero black bars, no key needed)
     * 2. Existing YouTube video ID (`maxresdefault` -> `mqdefault` -> `hqdefault`)
     * 3. YouTube catalog search match thumbnail
     */
    suspend fun refetchCoverForTrack(
        context: Context,
        track: Track,
        knownArtworkUrl: String? = null,
        youtubeProvider: YouTubeCatalogProvider? = null,
    ): String? = withContext(Dispatchers.IO) {
        val (parsedArtist, parsedTitle) = SmartRecommendationEngine.splitArtistAndTitle(track.artist, track.title)
        val cleanTitle = cleanQueryText(parsedTitle)
        val cleanArtist = cleanQueryText(parsedArtist)

        var artBytes: ByteArray? = null

        // 1. iTunes Search API (best square 600x600 album art)
        val itunesQuery = listOf(cleanArtist, cleanTitle).filter { it.isNotBlank() }.joinToString(" ").trim()
        if (itunesQuery.isNotBlank()) {
            val itunesUrl = fetchItunesArtworkUrl(itunesQuery)
            if (itunesUrl != null) {
                artBytes = fetchImageBytes(itunesUrl)
            }
        }

        // 2. Known YouTube video ID / URL
        if (artBytes == null) {
            val ytId = extractYouTubeIdFromUrl(knownArtworkUrl) ?: extractYouTubeIdFromUrl(track.uri)
            if (!ytId.isNullOrBlank()) {
                for (candidate in youTubeThumbnailCandidates(ytId)) {
                    artBytes = fetchImageBytes(candidate)
                    if (artBytes != null) break
                }
            }
        }

        // 3. YouTube catalog search fallback
        if (artBytes == null && youtubeProvider != null && itunesQuery.isNotBlank()) {
            val res = youtubeProvider.search(itunesQuery, page = 0)
            if (res is ProviderResult.Success) {
                val firstId = res.data.firstOrNull { SmartRecommendationEngine.isMusicSongCandidate(it.title, it.durationMs) }?.id
                    ?: res.data.firstOrNull()?.id
                if (!firstId.isNullOrBlank()) {
                    for (candidate in youTubeThumbnailCandidates(firstId)) {
                        artBytes = fetchImageBytes(candidate)
                        if (artBytes != null) break
                    }
                }
            }
        }

        val finalBytes = artBytes ?: return@withContext null

        // Persist in app cache for instant local Coil loading
        val coversDir = File(context.filesDir, "covers").apply { if (!exists()) mkdirs() }
        val keyHash = sha256Hex(track.uri).take(16)
        val ext = if (EmbeddedArtworkWriter.isPng(finalBytes)) "png" else "jpg"
        val coverFile = File(coversDir, "restored_$keyHash.$ext")
        runCatching { coverFile.writeBytes(finalBytes) }

        // Embed directly inside .m4a / .mp3 so it survives future uninstalls!
        runCatching {
            val trackUri = Uri.parse(track.uri)
            if (trackUri.scheme == "content" || trackUri.scheme == "file") {
                EmbeddedArtworkWriter.embedCoverArt(context, trackUri, finalBytes)
            }
        }

        // Also save to MediaStore Pictures/Lyrune as Scoped-Storage backup
        val baseName = track.displayName.substringBeforeLast('.').ifBlank { track.title }
        val publicUri = savePublicMediaStoreCover(context, baseName, finalBytes)

        val preferredUri = if (coverFile.exists() && coverFile.length() > 64L) {
            Uri.fromFile(coverFile).toString()
        } else {
            publicUri ?: return@withContext null
        }

        saveRestoredCoverMapping(context, track.uri, track.displayName, preferredUri)
        preferredUri
    }

    private fun fetchItunesArtworkUrl(query: String): String? = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val req = Request.Builder()
            .url("https://itunes.apple.com/search?term=$encoded&entity=song&limit=3")
            .header("User-Agent", "LyruneMusicPlayer/1.0")
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val body = resp.body?.string().orEmpty()
            val root = json.parseToJsonElement(body).jsonObject
            val results = root["results"]?.jsonArray ?: return@use null
            val art100 = results.firstOrNull()?.jsonObject?.get("artworkUrl100")?.jsonPrimitive?.contentOrNull
                ?: return@use null
            art100.replace("100x100bb", "600x600bb")
        }
    }.getOrNull()

    private fun cleanQueryText(raw: String): String =
        raw.replace(Regex("""[\(\[\{][^)\]}]*(?:official|video|audio|lyrics?|hd|4k|mv|visualizer|clip|كلمات|فيديو|حصريا|حصرياً)[^)\]}]*[\)\]\}]""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""\s*-\s*Topic$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+"""), " ")
            .trim()

    private fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
