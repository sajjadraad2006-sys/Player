package dev.auralis.studio.library

import dev.auralis.studio.core.database.PlaybackHistoryEntity
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.online.CanonicalRecording
import dev.auralis.studio.online.OnlineTrack
import dev.auralis.studio.online.ProviderResult
import dev.auralis.studio.online.UnifiedTrackMerger
import dev.auralis.studio.online.YouTubeCatalogProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class DiscoveryMixKind {
    DAILY_MIX,
    DISCOVER_WEEKLY,
    FRESH_FINDS,
    BECAUSE_YOU_LISTENED,
    SMART_RADIO,
}

data class DiscoveryMixItem(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val artworkUrl: String = "",
    val localTrack: Track? = null,
    val onlineRecording: CanonicalRecording? = null,
)

data class DiscoveryMix(
    val id: String,
    val kind: DiscoveryMixKind,
    val title: String,
    val subtitle: String,
    val anchorLabel: String? = null,
    val accentHex: String = "#1DB954",
    val secondaryHex: String = "#121212",
    val artworkUrl: String? = null,
    val items: List<DiscoveryMixItem> = emptyList(),
)

data class DiscoveryFeed(
    val dailyMixes: List<DiscoveryMix> = emptyList(),
    val discoverWeekly: DiscoveryMix? = null,
    val freshFinds: DiscoveryMix? = null,
    val becauseYouListenedShelves: List<DiscoveryMix> = emptyList(),
)

/**
 * Generates Spotify-style personalized discovery mixes, shelves, and one-tap Smart Radio
 * by blending on-device listening history with live YouTube recommendations.
 */
class SpotifyStyleDiscoveryEngine(
    private val recommendationEngine: SmartRecommendationEngine,
    private val youtubeCatalog: YouTubeCatalogProvider? = null,
) {
    private val dailyPalettes = listOf(
        "#1DB954" to "#0B2916",
        "#38BDF8" to "#0F2942",
        "#F97316" to "#3B1806",
        "#A855F7" to "#2A1247",
    )

    suspend fun generateDiscoveryFeed(
        allTracks: List<Track>,
        recentHistory: List<PlaybackHistoryEntity>,
        favorites: Set<String> = emptySet(),
        includeOnline: Boolean = true,
    ): DiscoveryFeed = withContext(Dispatchers.IO) {
        val trackByUri = allTracks.associateBy { it.uri }
        val historyTracks = recentHistory.mapNotNull { entry ->
            trackByUri[entry.trackUri]?.let { it to entry }
        }
        val playedUris = recentHistory.map { it.trackUri }.toSet()

        val dailyMixes = buildDailyMixes(
            allTracks = allTracks,
            historyTracks = historyTracks,
            favorites = favorites,
            includeOnline = includeOnline,
        )

        val discoverWeekly = buildDiscoverWeekly(
            allTracks = allTracks,
            historyTracks = historyTracks,
            playedUris = playedUris,
            includeOnline = includeOnline,
        )

        val freshFinds = buildFreshFinds(
            allTracks = allTracks,
            playedUris = playedUris,
            includeOnline = includeOnline,
        )

        val becauseShelves = buildBecauseYouListenedShelves(
            allTracks = allTracks,
            historyTracks = historyTracks,
            playedUris = playedUris,
            favorites = favorites,
            includeOnline = includeOnline,
        )

        DiscoveryFeed(
            dailyMixes = dailyMixes,
            discoverWeekly = discoverWeekly,
            freshFinds = freshFinds,
            becauseYouListenedShelves = becauseShelves,
        )
    }

    suspend fun buildSmartRadio(
        seedTrack: Track? = null,
        seedRecording: CanonicalRecording? = null,
        moodQuery: String? = null,
        allTracks: List<Track> = emptyList(),
        favorites: Set<String> = emptySet(),
        limit: Int = 25,
    ): DiscoveryMix = withContext(Dispatchers.IO) {
        val effectiveSeed = seedTrack ?: seedRecording?.let { rec ->
            val videoId = rec.onlineSources.firstOrNull()?.id.orEmpty()
            Track(
                id = -1L,
                uri = if (videoId.isNotBlank()) "https://www.youtube.com/watch?v=$videoId" else rec.recordingIdentity,
                title = rec.title,
                artist = rec.artist,
                album = rec.album,
                durationMs = rec.durationMs,
                customArtworkUri = rec.artworkUrl.takeIf { it.isNotBlank() },
            )
        }

        val items = mutableListOf<DiscoveryMixItem>()
        val seenKeys = mutableSetOf<String>()

        if (effectiveSeed != null) {
            val onlineRecs = recommendationEngine.getOnlineRecommendations(effectiveSeed, limit = limit)
            for (rec in onlineRecs) {
                val item = rec.toMixItem()
                if (seenKeys.add(item.id)) items.add(item)
            }
            val offlineRecs = recommendationEngine.getOfflineRecommendations(
                currentTrack = effectiveSeed,
                allTracks = allTracks,
                favorites = favorites,
                limit = limit / 2,
            )
            for (trk in offlineRecs) {
                val item = trk.toMixItem()
                if (seenKeys.add(item.id)) items.add(item)
            }
        } else if (!moodQuery.isNullOrBlank() && youtubeCatalog != null) {
            val res = youtubeCatalog.search(moodQuery, page = 0)
            if (res is ProviderResult.Success) {
                for (rec in UnifiedTrackMerger.merge(res.data).take(limit)) {
                    val item = rec.toMixItem()
                    if (seenKeys.add(item.id)) items.add(item)
                }
            }
        }

        if (items.isEmpty() && allTracks.isNotEmpty()) {
            allTracks.shuffled().take(limit).forEach { trk ->
                val item = trk.toMixItem()
                if (seenKeys.add(item.id)) items.add(item)
            }
        }

        val label = effectiveSeed?.title?.takeIf { it.isNotBlank() }
            ?: moodQuery?.takeIf { it.isNotBlank() }
            ?: "Your Taste"

        DiscoveryMix(
            id = "smart_radio_${label.lowercase().replace(Regex("[^a-z0-9]+"), "_")}",
            kind = DiscoveryMixKind.SMART_RADIO,
            title = "$label Radio",
            subtitle = "Infinite personalized mix inspired by $label",
            anchorLabel = label,
            accentHex = "#1DB954",
            secondaryHex = "#0B2916",
            artworkUrl = effectiveSeed?.artworkUri ?: items.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl,
            items = items.take(limit),
        )
    }

    /**
     * Converts a [DiscoveryMix] into playable URIs suitable for persisting as a Room playlist.
     */
    fun toPlaylistTrackUris(mix: DiscoveryMix): List<String> {
        return mix.items.mapNotNull { item ->
            item.localTrack?.uri?.takeIf { it.isNotBlank() }
                ?: item.onlineRecording?.onlineSources?.firstOrNull()?.let { src ->
                    src.sourceUrl.takeIf { it.isNotBlank() }
                        ?: "https://www.youtube.com/watch?v=${src.id}"
                }
        }
    }

    private suspend fun buildDailyMixes(
        allTracks: List<Track>,
        historyTracks: List<Pair<Track, PlaybackHistoryEntity>>,
        favorites: Set<String>,
        includeOnline: Boolean,
    ): List<DiscoveryMix> {
        // Group favorite / top-played artists by playCount + language/vibe cluster
        val artistScores = mutableMapOf<String, Long>()
        historyTracks.forEach { (track, hist) ->
            val artist = track.artist.trim()
            if (artist.isNotBlank() && !artist.equals("unknown", true)) {
                artistScores[artist] = (artistScores[artist] ?: 0L) + hist.playCount.coerceAtLeast(1) * 10L
            }
        }
        allTracks.filter { it.uri in favorites }.forEach { track ->
            val artist = track.artist.trim()
            if (artist.isNotBlank() && !artist.equals("unknown", true)) {
                artistScores[artist] = (artistScores[artist] ?: 0L) + 15L
            }
        }
        if (artistScores.isEmpty()) {
            allTracks.groupBy { it.artist.trim() }
                .filterKeys { it.isNotBlank() && !it.equals("unknown", true) }
                .forEach { (artist, list) -> artistScores[artist] = list.size.toLong() }
        }

        val topArtists = artistScores.entries
            .sortedByDescending { it.value }
            .map { it.key }
            .take(8)

        if (topArtists.isEmpty() && !includeOnline) return emptyList()

        val arabicArtists = topArtists.filter { isArabicText(it) }
        val latinArtists = topArtists.filterNot { isArabicText(it) }

        val clusterDefinitions = mutableListOf<Pair<String, List<String>>>()
        if (arabicArtists.isNotEmpty()) {
            clusterDefinitions.add("Arabic Mix" to arabicArtists.take(3))
        }
        if (latinArtists.isNotEmpty()) {
            clusterDefinitions.add("Favorites Mix" to latinArtists.take(3))
        }
        topArtists.drop(2).chunked(2).forEach { chunk ->
            if (clusterDefinitions.size < 4 && chunk.isNotEmpty()) {
                clusterDefinitions.add("${chunk.first()} & More" to chunk)
            }
        }
        if (clusterDefinitions.isEmpty()) {
            clusterDefinitions.add("Top Hits" to listOf("Top Music Hits"))
            clusterDefinitions.add("Arabic Hits" to listOf("Arabic Music Hits"))
            clusterDefinitions.add("Chill Vibes" to listOf("Chill Indie Music"))
        }

        return clusterDefinitions.take(4).mapIndexed { index, (clusterLabel, artists) ->
            val mixNumber = index + 1
            val items = mutableListOf<DiscoveryMixItem>()
            val seen = mutableSetOf<String>()

            // Blend online music tracks + local library tracks (preserving both online & offline!)
            if (includeOnline && youtubeCatalog != null) {
                for (artist in artists.take(2)) {
                    val query = if (artist.contains("music", true) || artist.contains("hits", true)) artist else "$artist official audio song"
                    val res = youtubeCatalog.search(query, page = 0)
                    if (res is ProviderResult.Success) {
                        UnifiedTrackMerger.merge(res.data)
                            .filter { isMusicSongCandidate(it.title, it.durationMs) }
                            .take(6)
                            .forEach { rec ->
                                val item = rec.toMixItem()
                                if (seen.add(item.id)) items.add(item)
                            }
                    }
                }
            }

            // Always blend matching local offline tracks so Daily Mixes preserve both online & offline
            val localCandidates = allTracks.filter { trk ->
                artists.any { a -> trk.artist.contains(a, ignoreCase = true) } &&
                    isMusicSongCandidate(trk.title, trk.durationMs)
            }.take(6)
            localCandidates.forEach { trk ->
                val item = trk.toMixItem()
                if (seen.add(item.id)) items.add(item)
            }

            val (accent, secondary) = dailyPalettes[index % dailyPalettes.size]
            DiscoveryMix(
                id = "daily_mix_$mixNumber",
                kind = DiscoveryMixKind.DAILY_MIX,
                title = "Daily Mix $mixNumber",
                subtitle = artists.joinToString(", "),
                anchorLabel = clusterLabel,
                accentHex = accent,
                secondaryHex = secondary,
                artworkUrl = items.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl,
                items = items.take(20),
            )
        }.filter { it.items.isNotEmpty() }
    }

    private suspend fun buildDiscoverWeekly(
        allTracks: List<Track>,
        historyTracks: List<Pair<Track, PlaybackHistoryEntity>>,
        playedUris: Set<String>,
        includeOnline: Boolean,
    ): DiscoveryMix? {
        val items = mutableListOf<DiscoveryMixItem>()
        val seen = mutableSetOf<String>()

        val topArtist = historyTracks.firstOrNull()?.first?.artist

        if (includeOnline && youtubeCatalog != null) {
            val query = if (!topArtist.isNullOrBlank()) "$topArtist similar artists songs" else "discover new music songs"
            val res = youtubeCatalog.search(query, page = 0)
            if (res is ProviderResult.Success) {
                UnifiedTrackMerger.merge(res.data)
                    .filter { isMusicSongCandidate(it.title, it.durationMs) }
                    .take(15)
                    .forEach { rec ->
                        val item = rec.toMixItem()
                        if (seen.add(item.id)) items.add(item)
                    }
            }
        }

        if (!includeOnline || items.size < 6) {
            val unplayedLocal = allTracks.filter { it.uri !in playedUris && isMusicSongCandidate(it.title, it.durationMs) }
            val prioritizedLocal = if (!topArtist.isNullOrBlank()) {
                unplayedLocal.sortedByDescending { it.artist.equals(topArtist, ignoreCase = true) }
            } else {
                unplayedLocal.shuffled()
            }
            prioritizedLocal.take(8).forEach { trk ->
                val item = trk.toMixItem()
                if (seen.add(item.id)) items.add(item)
            }
        }

        if (items.isEmpty()) return null
        return DiscoveryMix(
            id = "discover_weekly",
            kind = DiscoveryMixKind.DISCOVER_WEEKLY,
            title = "Discover Weekly",
            subtitle = "Fresh picks tailored to your listening history",
            accentHex = "#22D3EE",
            secondaryHex = "#083344",
            artworkUrl = items.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl,
            items = items.take(20),
        )
    }

    private suspend fun buildFreshFinds(
        allTracks: List<Track>,
        playedUris: Set<String>,
        includeOnline: Boolean,
    ): DiscoveryMix? {
        val items = mutableListOf<DiscoveryMixItem>()
        val seen = mutableSetOf<String>()

        if (includeOnline && youtubeCatalog != null) {
            val res = youtubeCatalog.search("fresh finds new releases 2026", page = 0)
            if (res is ProviderResult.Success) {
                UnifiedTrackMerger.merge(res.data).take(12).forEach { rec ->
                    val item = rec.toMixItem()
                    if (seen.add(item.id)) items.add(item)
                }
            }
        }

        allTracks.filter { it.uri !in playedUris }.shuffled().take(8).forEach { trk ->
            val item = trk.toMixItem()
            if (seen.add(item.id)) items.add(item)
        }

        if (items.isEmpty()) return null
        return DiscoveryMix(
            id = "fresh_finds",
            kind = DiscoveryMixKind.FRESH_FINDS,
            title = "Fresh Finds",
            subtitle = "New sounds & undiscovered gems",
            accentHex = "#F43F5E",
            secondaryHex = "#4C0519",
            artworkUrl = items.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl,
            items = items.take(20),
        )
    }

    private suspend fun buildBecauseYouListenedShelves(
        allTracks: List<Track>,
        historyTracks: List<Pair<Track, PlaybackHistoryEntity>>,
        playedUris: Set<String>,
        favorites: Set<String>,
        includeOnline: Boolean,
    ): List<DiscoveryMix> {
        val seeds = historyTracks
            .sortedByDescending { it.second.lastPlayedAt }
            .map { it.first }
            .distinctBy { it.artist.lowercase().ifBlank { it.title.lowercase() } }
            .take(3)
            .ifEmpty { allTracks.filter { it.uri in favorites }.take(2) }

        return seeds.mapIndexedNotNull { idx, seed ->
            val label = seed.artist.takeIf { it.isNotBlank() && !it.equals("unknown", true) } ?: seed.title
            val items = mutableListOf<DiscoveryMixItem>()
            val seen = mutableSetOf<String>()

            if (includeOnline) {
                val online = recommendationEngine.getOnlineRecommendations(seed, limit = 15)
                online.filter { isMusicSongCandidate(it.title, it.durationMs) }.forEach { rec ->
                    val item = rec.toMixItem()
                    if (seen.add(item.id)) items.add(item)
                }
            }

            if (!includeOnline || items.size < 4) {
                val offline = recommendationEngine.getOfflineRecommendations(
                    currentTrack = seed,
                    allTracks = allTracks,
                    historyUris = playedUris.toList(),
                    favorites = favorites,
                    limit = 8,
                )
                offline.filter { isMusicSongCandidate(it.title, it.durationMs) }.forEach { trk ->
                    val item = trk.toMixItem()
                    if (seen.add(item.id)) items.add(item)
                }
            }

            if (items.isEmpty()) return@mapIndexedNotNull null
            DiscoveryMix(
                id = "because_$idx",
                kind = DiscoveryMixKind.BECAUSE_YOU_LISTENED,
                title = "Because you listened to $label",
                subtitle = "Similar tracks & artists",
                anchorLabel = label,
                accentHex = "#A78BFA",
                secondaryHex = "#1E1B4B",
                artworkUrl = seed.artworkUri ?: items.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl,
                items = items.take(15),
            )
        }
    }

    private fun Track.toMixItem(): DiscoveryMixItem = DiscoveryMixItem(
        id = "local:$uri",
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        artworkUrl = artworkUri.orEmpty(),
        localTrack = this,
    )

    private fun CanonicalRecording.toMixItem(): DiscoveryMixItem {
        val fallbackArt = artworkUrl.takeIf { it.isNotBlank() }
            ?: onlineSources.firstOrNull { it.provider.equals("youtube", true) }?.id
                ?.takeIf { it.isNotBlank() }
                ?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
            ?: ""
        return DiscoveryMixItem(
            id = "online:$recordingIdentity",
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            artworkUrl = fallbackArt,
            onlineRecording = this,
        )
    }

    private fun isArabicText(text: String): Boolean = text.any { it in '\u0600'..'\u06FF' }

    private fun isMusicSongCandidate(title: String, durationMs: Long): Boolean {
        if (durationMs > 12 * 60_000L) return false
        val lower = title.lowercase()
        val nonMusicMarkers = listOf(
            "podcast", "audiobook", "full book", "lecture", "episode",
            "بودكاست", "كتاب صوتي", "حلقة كاملة", "محاضرة",
        )
        return nonMusicMarkers.none { lower.contains(it) }
    }
}
