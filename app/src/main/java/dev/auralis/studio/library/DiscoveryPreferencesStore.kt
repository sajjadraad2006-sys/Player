package dev.auralis.studio.library

import android.content.Context
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.online.CanonicalRecording
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Persists the last generated [DiscoveryFeed] to disk (instant cold-start & offline rendering)
 * plus user-dismissed ("Not Interested") artists and tracks so mixes steadily match taste.
 */
class DiscoveryPreferencesStore(
    private val context: Context? = null,
    private val cacheFileOverride: File? = null,
) {
    private val prefs by lazy {
        context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    private val cacheFile: File?
        get() = cacheFileOverride ?: context?.let { File(it.filesDir, CACHE_FILE_NAME) }

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val memoryHiddenArtists = mutableSetOf<String>()
    private val memoryHiddenTracks = mutableSetOf<String>()

    private val _hiddenArtistKeys = MutableStateFlow(loadHiddenArtists())
    val hiddenArtistKeys: StateFlow<Set<String>> = _hiddenArtistKeys.asStateFlow()

    private val _hiddenTrackKeys = MutableStateFlow(loadHiddenTracks())
    val hiddenTrackKeys: StateFlow<Set<String>> = _hiddenTrackKeys.asStateFlow()

    private fun loadHiddenArtists(): Set<String> =
        prefs?.getStringSet(KEY_HIDDEN_ARTISTS, emptySet())?.toSet() ?: memoryHiddenArtists.toSet()

    private fun loadHiddenTracks(): Set<String> =
        prefs?.getStringSet(KEY_HIDDEN_TRACKS, emptySet())?.toSet() ?: memoryHiddenTracks.toSet()

    fun hideArtist(rawArtist: String) {
        val norm = SmartRecommendationEngine.normalizeArtistKey(rawArtist)
        if (norm.isBlank()) return
        val next = _hiddenArtistKeys.value + norm
        memoryHiddenArtists.add(norm)
        prefs?.edit()?.putStringSet(KEY_HIDDEN_ARTISTS, next)?.apply()
        _hiddenArtistKeys.value = next
    }

    fun hideTrack(item: DiscoveryMixItem) {
        val keys = buildSet {
            add(item.id)
            val normS = SmartRecommendationEngine.normalizeSongKey(item.title)
            val normA = SmartRecommendationEngine.normalizeArtistKey(item.artist)
            if (normS.isNotBlank()) add("$normA|$normS")
        }
        val next = _hiddenTrackKeys.value + keys
        memoryHiddenTracks.addAll(keys)
        prefs?.edit()?.putStringSet(KEY_HIDDEN_TRACKS, next)?.apply()
        _hiddenTrackKeys.value = next
    }

    fun isHidden(title: String, artist: String, itemId: String? = null): Boolean {
        val normA = SmartRecommendationEngine.normalizeArtistKey(artist)
        if (normA.isNotBlank() && normA in _hiddenArtistKeys.value) return true
        if (!itemId.isNullOrBlank() && itemId in _hiddenTrackKeys.value) return true
        val normS = SmartRecommendationEngine.normalizeSongKey(title)
        if (normS.isNotBlank() && "$normA|$normS" in _hiddenTrackKeys.value) return true
        return false
    }

    fun clearHidden() {
        memoryHiddenArtists.clear()
        memoryHiddenTracks.clear()
        prefs?.edit()?.remove(KEY_HIDDEN_ARTISTS)?.remove(KEY_HIDDEN_TRACKS)?.apply()
        _hiddenArtistKeys.value = emptySet()
        _hiddenTrackKeys.value = emptySet()
    }

    fun saveFeed(feed: DiscoveryFeed) {
        val file = cacheFile ?: return
        runCatching {
            val dto = CachedDiscoveryFeed(
                savedAtMs = System.currentTimeMillis(),
                dailyMixes = feed.dailyMixes.map { it.toDto() },
                discoverWeekly = feed.discoverWeekly?.toDto(),
                freshFinds = feed.freshFinds?.toDto(),
                becauseYouListenedShelves = feed.becauseYouListenedShelves.map { it.toDto() },
            )
            file.parentFile?.mkdirs()
            file.writeText(json.encodeToString(dto), Charsets.UTF_8)
        }
    }

    fun loadFeed(localTracksByUri: Map<String, Track> = emptyMap()): DiscoveryFeed? {
        val file = cacheFile ?: return null
        if (!file.exists() || file.length() < 16L) return null
        return runCatching {
            val dto = json.decodeFromString<CachedDiscoveryFeed>(file.readText(Charsets.UTF_8))
            DiscoveryFeed(
                dailyMixes = dto.dailyMixes.map { it.toModel(localTracksByUri) }.filter { it.items.isNotEmpty() },
                discoverWeekly = dto.discoverWeekly?.toModel(localTracksByUri)?.takeIf { it.items.isNotEmpty() },
                freshFinds = dto.freshFinds?.toModel(localTracksByUri)?.takeIf { it.items.isNotEmpty() },
                becauseYouListenedShelves = dto.becauseYouListenedShelves.map { it.toModel(localTracksByUri) }.filter { it.items.isNotEmpty() },
            ).takeIf { it.dailyMixes.isNotEmpty() || it.discoverWeekly != null || it.freshFinds != null }
        }.getOrNull()
    }

    fun exportHiddenSnapshot(): Pair<Set<String>, Set<String>> = _hiddenArtistKeys.value to _hiddenTrackKeys.value

    fun restoreHiddenSnapshot(artists: Set<String>, tracks: Set<String>) {
        val nextA = _hiddenArtistKeys.value + artists
        val nextT = _hiddenTrackKeys.value + tracks
        memoryHiddenArtists.addAll(nextA)
        memoryHiddenTracks.addAll(nextT)
        prefs?.edit()
            ?.putStringSet(KEY_HIDDEN_ARTISTS, nextA)
            ?.putStringSet(KEY_HIDDEN_TRACKS, nextT)
            ?.apply()
        _hiddenArtistKeys.value = nextA
        _hiddenTrackKeys.value = nextT
    }

    private fun DiscoveryMix.toDto() = CachedDiscoveryMix(
        id = id,
        kind = kind.name,
        title = title,
        subtitle = subtitle,
        anchorLabel = anchorLabel,
        accentHex = accentHex,
        secondaryHex = secondaryHex,
        artworkUrl = artworkUrl,
        items = items.map { item ->
            val onlineSrc = item.onlineRecording?.onlineSources?.firstOrNull()
            val ytId = onlineSrc?.id?.takeIf { it.isNotBlank() }
                ?: extractYouTubeVideoId(item.onlineRecording?.recordingIdentity.orEmpty()).orEmpty()
            CachedDiscoveryMixItem(
                id = item.id,
                title = item.title,
                artist = item.artist,
                album = item.album,
                durationMs = item.durationMs,
                artworkUrl = item.artworkUrl,
                localUri = item.localTrack?.uri,
                youtubeVideoId = ytId.takeIf { item.onlineRecording != null && it.isNotBlank() },
            )
        },
    )

    private fun CachedDiscoveryMix.toModel(localByUri: Map<String, Track>): DiscoveryMix {
        val resolvedKind = runCatching { DiscoveryMixKind.valueOf(kind) }.getOrDefault(DiscoveryMixKind.DAILY_MIX)
        val modelItems = items.mapNotNull { dto ->
            val local = dto.localUri?.let { localByUri[it] }
            val online: CanonicalRecording? = dto.youtubeVideoId?.takeIf { it.isNotBlank() }?.let { ytId ->
                SavedPlaylistTrackMeta(
                    uri = "https://www.youtube.com/watch?v=$ytId",
                    title = dto.title,
                    artist = dto.artist,
                    album = dto.album,
                    durationMs = dto.durationMs,
                    artworkUrl = dto.artworkUrl,
                    provider = "youtube",
                    providerTrackId = ytId,
                ).toCanonicalRecording()
            }
            if (local == null && online == null) return@mapNotNull null
            DiscoveryMixItem(
                id = dto.id,
                title = dto.title,
                artist = dto.artist,
                album = dto.album,
                durationMs = dto.durationMs,
                artworkUrl = dto.artworkUrl,
                localTrack = local,
                onlineRecording = online,
            )
        }
        return DiscoveryMix(
            id = id,
            kind = resolvedKind,
            title = title,
            subtitle = subtitle,
            anchorLabel = anchorLabel,
            accentHex = accentHex,
            secondaryHex = secondaryHex,
            artworkUrl = artworkUrl,
            items = modelItems,
        )
    }

    @Serializable
    private data class CachedDiscoveryFeed(
        val savedAtMs: Long = 0L,
        val dailyMixes: List<CachedDiscoveryMix> = emptyList(),
        val discoverWeekly: CachedDiscoveryMix? = null,
        val freshFinds: CachedDiscoveryMix? = null,
        val becauseYouListenedShelves: List<CachedDiscoveryMix> = emptyList(),
    )

    @Serializable
    private data class CachedDiscoveryMix(
        val id: String,
        val kind: String,
        val title: String,
        val subtitle: String,
        val anchorLabel: String? = null,
        val accentHex: String = "#1DB954",
        val secondaryHex: String = "#121212",
        val artworkUrl: String? = null,
        val items: List<CachedDiscoveryMixItem> = emptyList(),
    )

    @Serializable
    private data class CachedDiscoveryMixItem(
        val id: String,
        val title: String,
        val artist: String,
        val album: String = "",
        val durationMs: Long = 0L,
        val artworkUrl: String = "",
        val localUri: String? = null,
        val youtubeVideoId: String? = null,
    )

    companion object {
        private const val PREFS_NAME = "lyrune_discovery_prefs"
        private const val KEY_HIDDEN_ARTISTS = "hidden_artist_keys"
        private const val KEY_HIDDEN_TRACKS = "hidden_track_keys"
        private const val CACHE_FILE_NAME = "discovery_cache.json"
    }
}
