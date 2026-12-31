package dev.auralis.studio.library

import android.content.Context
import dev.auralis.studio.core.model.PortableTrackEntry
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.online.CanonicalRecording
import dev.auralis.studio.online.OnlineTrack
import dev.auralis.studio.online.UnifiedTrackMerger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.math.abs

@Serializable
data class SavedPlaylistTrackMeta(
    val uri: String,
    val title: String,
    val artist: String = "",
    val album: String = "",
    val durationMs: Long = 0L,
    val artworkUrl: String = "",
    val provider: String = "",
    val providerTrackId: String = "",
    val savedAtMs: Long = System.currentTimeMillis(),
) {
    fun toTrack(): Track {
        val stableId = -((abs(uri.hashCode().toLong()) % 1_000_000_000L) + 10L)
        return Track(
            id = stableId,
            uri = uri,
            title = title.ifBlank { extractFallbackTitle(uri) },
            artist = artist.ifBlank { if (isYouTubeWatchUri(uri)) "YouTube" else "Online" },
            album = album,
            albumId = null,
            durationMs = durationMs,
            dateAddedSeconds = savedAtMs / 1000L,
            displayName = title.ifBlank { extractFallbackTitle(uri) },
            mimeType = null,
            sizeBytes = 0L,
            customArtworkUri = artworkUrl.takeIf { it.isNotBlank() }
                ?: extractYouTubeVideoId(uri)?.let { "https://i.ytimg.com/vi/$it/maxresdefault.jpg" },
        )
    }

    fun toCanonicalRecording(): CanonicalRecording? {
        val ytId = providerTrackId.takeIf { provider.equals("youtube", true) && it.isNotBlank() }
            ?: extractYouTubeVideoId(uri)
            ?: return null
        val online = OnlineTrack(
            provider = "youtube",
            id = ytId,
            title = title.ifBlank { extractFallbackTitle(uri) },
            artist = artist.ifBlank { "YouTube" },
            album = album,
            durationMs = durationMs,
            artworkUrl = artworkUrl.ifBlank { "https://i.ytimg.com/vi/$ytId/maxresdefault.jpg" },
            sourceUrl = "https://www.youtube.com/watch?v=$ytId",
            streamAllowed = false,
            downloadAllowed = true,
        )
        return UnifiedTrackMerger.merge(listOf(online)).firstOrNull()
    }

    companion object {
        fun fromTrack(track: Track): SavedPlaylistTrackMeta {
            val ytId = extractYouTubeVideoId(track.uri)
            val art = (track.customArtworkUri ?: track.artworkUri).orEmpty()
                .ifBlank { ytId?.let { "https://i.ytimg.com/vi/$it/maxresdefault.jpg" }.orEmpty() }
            return SavedPlaylistTrackMeta(
                uri = track.uri,
                title = track.title.ifBlank { track.displayName },
                artist = track.artist,
                album = track.album,
                durationMs = track.durationMs,
                artworkUrl = art,
                provider = if (ytId != null) "youtube" else "",
                providerTrackId = ytId.orEmpty(),
            )
        }

        fun fromPortableEntry(entry: PortableTrackEntry): SavedPlaylistTrackMeta {
            val ytId = entry.providerTrackId.takeIf { it.isNotBlank() } ?: extractYouTubeVideoId(entry.uri)
            val art = entry.artworkUrl.ifBlank {
                ytId?.let { "https://i.ytimg.com/vi/$it/maxresdefault.jpg" }.orEmpty()
            }
            return SavedPlaylistTrackMeta(
                uri = entry.uri,
                title = entry.title.ifBlank { extractFallbackTitle(entry.uri) },
                artist = entry.artist,
                album = entry.album,
                durationMs = entry.durationMs,
                artworkUrl = art,
                provider = entry.provider.ifBlank { if (ytId != null) "youtube" else "" },
                providerTrackId = ytId.orEmpty(),
            )
        }
    }
}

@Serializable
private data class PersistedPlaylistMetaFile(
    val schemaVersion: Int = 1,
    val tracks: Map<String, SavedPlaylistTrackMeta> = emptyMap(),
)

/**
 * Atomic JSON sidecar persisting metadata for online tracks saved inside Room playlists.
 * Keeps Room DB schema unchanged while ensuring online tracks survive restarts, render
 * in every UI experience, export with full metadata, and resolve cleanly on playback.
 */
class PlaylistOnlineTrackStore(
    private val storageFile: File,
) {
    constructor(context: Context) : this(File(context.filesDir, "playlist_online_tracks_v1.json"))

    private val mutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }
    private val _metadata = MutableStateFlow<Map<String, SavedPlaylistTrackMeta>>(loadFromDiskSafe())
    val metadata: StateFlow<Map<String, SavedPlaylistTrackMeta>> = _metadata.asStateFlow()

    suspend fun putAll(entries: Collection<SavedPlaylistTrackMeta>) = withContext(Dispatchers.IO) {
        val valid = entries.filter { it.uri.isNotBlank() }
        if (valid.isEmpty()) return@withContext
        mutex.withLock {
            val updated = _metadata.value.toMutableMap()
            var changed = false
            for (entry in valid) {
                val prev = updated[entry.uri]
                if (prev == null ||
                    prev.title != entry.title ||
                    prev.artist != entry.artist ||
                    prev.artworkUrl.isBlank() && entry.artworkUrl.isNotBlank() ||
                    prev.durationMs <= 0L && entry.durationMs > 0L
                ) {
                    updated[entry.uri] = entry.copy(
                        artworkUrl = entry.artworkUrl.ifBlank { prev?.artworkUrl.orEmpty() },
                        album = entry.album.ifBlank { prev?.album.orEmpty() },
                        durationMs = if (entry.durationMs > 0L) entry.durationMs else (prev?.durationMs ?: 0L),
                    )
                    changed = true
                }
            }
            if (changed) {
                val frozen = updated.toMap()
                _metadata.value = frozen
                persistLocked(frozen)
            }
        }
    }

    fun get(uri: String): SavedPlaylistTrackMeta? = _metadata.value[uri]

    fun snapshot(): Map<String, SavedPlaylistTrackMeta> = _metadata.value

    private fun loadFromDiskSafe(): Map<String, SavedPlaylistTrackMeta> {
        if (!storageFile.isFile || storageFile.length() == 0L) return emptyMap()
        return runCatching {
            val parsed = json.decodeFromString<PersistedPlaylistMetaFile>(storageFile.readText(Charsets.UTF_8))
            parsed.tracks
        }.getOrDefault(emptyMap())
    }

    private fun persistLocked(map: Map<String, SavedPlaylistTrackMeta>) {
        storageFile.parentFile?.mkdirs()
        val tmp = File(storageFile.parentFile ?: File("."), "${storageFile.name}.tmp")
        tmp.writeText(json.encodeToString(PersistedPlaylistMetaFile(tracks = map)), Charsets.UTF_8)
        try {
            Files.move(
                tmp.toPath(),
                storageFile.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: Exception) {
            if (!tmp.renameTo(storageFile)) {
                tmp.copyTo(storageFile, overwrite = true)
                tmp.delete()
            }
        }
    }
}

data class ResolvedPlaylistEntry(
    val uri: String,
    val meta: SavedPlaylistTrackMeta?,
)

/**
 * Merges imported playlist entries with local library matches while preserving BOTH
 * offline matched tracks and online/unmatched tracks in exact original order.
 */
fun mergeImportedPlaylistEntries(
    entries: List<PortableTrackEntry>,
    libraryTracks: List<Track>,
): List<ResolvedPlaylistEntry> {
    if (entries.isEmpty()) return emptyList()
    val byUri = libraryTracks.associateBy { it.uri }
    val byTitleArtist = libraryTracks.associateBy {
        "${it.title.trim().lowercase()}|${it.artist.trim().lowercase()}"
    }
    val byTitle = libraryTracks.groupBy { it.title.trim().lowercase() }

    val seen = mutableSetOf<String>()
    val result = mutableListOf<ResolvedPlaylistEntry>()
    for (entry in entries) {
        val localMatch = byUri[entry.uri]
            ?: byTitleArtist["${entry.title.trim().lowercase()}|${entry.artist.trim().lowercase()}"]
            ?: entry.title.trim().takeIf { it.isNotBlank() }?.let { byTitle[it.lowercase()]?.firstOrNull() }

        if (localMatch != null && seen.add(localMatch.uri)) {
            result.add(ResolvedPlaylistEntry(uri = localMatch.uri, meta = null))
        } else if (entry.uri.isNotBlank() && seen.add(entry.uri)) {
            val isRemote = entry.uri.startsWith("http://", true) ||
                entry.uri.startsWith("https://", true) ||
                entry.uri.startsWith("lyrune://", true)
            result.add(
                ResolvedPlaylistEntry(
                    uri = entry.uri,
                    meta = if (isRemote) SavedPlaylistTrackMeta.fromPortableEntry(entry) else SavedPlaylistTrackMeta.fromPortableEntry(entry),
                ),
            )
        }
    }
    return result
}

fun isYouTubeWatchUri(uri: String): Boolean {
    val lower = uri.lowercase()
    return (lower.contains("youtube.com/watch") ||
        lower.contains("youtu.be/") ||
        lower.contains("youtube.com/shorts/")) &&
        !lower.contains("googlevideo.com")
}

fun isOnlinePlaylistUri(uri: String): Boolean {
    val trimmed = uri.trim()
    return trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)
}

fun isOnlinePlaceholderUri(uri: String): Boolean {
    if (isYouTubeWatchUri(uri)) return true
    return uri.startsWith("lyrune://search/", true)
}

fun extractYouTubeVideoId(uri: String): String? {
    val trimmed = uri.trim()
    if (trimmed.isBlank()) return null
    Regex("""[?&]v=([a-zA-Z0-9_-]{11})""").find(trimmed)?.let { return it.groupValues[1] }
    Regex("""youtu\.be/([a-zA-Z0-9_-]{11})""").find(trimmed)?.let { return it.groupValues[1] }
    Regex("""youtube\.com/shorts/([a-zA-Z0-9_-]{11})""").find(trimmed)?.let { return it.groupValues[1] }
    return null
}

private fun extractFallbackTitle(uri: String): String {
    val ytId = extractYouTubeVideoId(uri)
    if (ytId != null) return "YouTube ($ytId)"
    return uri.substringAfterLast('/').substringBefore('?').ifBlank { uri }
}
