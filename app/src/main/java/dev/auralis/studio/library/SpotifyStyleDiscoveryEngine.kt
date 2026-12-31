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
    val preferencesStore: DiscoveryPreferencesStore = DiscoveryPreferencesStore(),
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

        val globalUsedIds = mutableSetOf<String>()
        val globalUsedArtUrls = mutableSetOf<String>()

        val dailyMixes = buildDailyMixes(
            allTracks = allTracks,
            historyTracks = historyTracks,
            favorites = favorites,
            includeOnline = includeOnline,
            globalUsedIds = globalUsedIds,
            globalUsedArtUrls = globalUsedArtUrls,
        )

        val discoverWeekly = buildDiscoverWeekly(
            allTracks = allTracks,
            historyTracks = historyTracks,
            playedUris = playedUris,
            includeOnline = includeOnline,
            globalUsedIds = globalUsedIds,
            globalUsedArtUrls = globalUsedArtUrls,
        )

        val freshFinds = buildFreshFinds(
            allTracks = allTracks,
            playedUris = playedUris,
            includeOnline = includeOnline,
            globalUsedIds = globalUsedIds,
            globalUsedArtUrls = globalUsedArtUrls,
        )

        val becauseShelves = buildBecauseYouListenedShelves(
            allTracks = allTracks,
            historyTracks = historyTracks,
            playedUris = playedUris,
            favorites = favorites,
            includeOnline = includeOnline,
        )

        val rawFeed = DiscoveryFeed(
            dailyMixes = dailyMixes,
            discoverWeekly = discoverWeekly,
            freshFinds = freshFinds,
            becauseYouListenedShelves = becauseShelves,
        )
        val filtered = filterHidden(rawFeed)
        preferencesStore.saveFeed(filtered)
        filtered
    }

    fun filterHidden(feed: DiscoveryFeed): DiscoveryFeed {
        fun cleanMix(mix: DiscoveryMix): DiscoveryMix = mix.copy(
            items = mix.items.filterNot { item ->
                preferencesStore.isHidden(item.title, item.artist, item.id)
            },
        )
        return DiscoveryFeed(
            dailyMixes = feed.dailyMixes.map(::cleanMix).filter { it.items.isNotEmpty() },
            discoverWeekly = feed.discoverWeekly?.let(::cleanMix)?.takeIf { it.items.isNotEmpty() },
            freshFinds = feed.freshFinds?.let(::cleanMix)?.takeIf { it.items.isNotEmpty() },
            becauseYouListenedShelves = feed.becauseYouListenedShelves.map(::cleanMix).filter { it.items.isNotEmpty() },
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
        globalUsedIds: MutableSet<String> = mutableSetOf(),
        globalUsedArtUrls: MutableSet<String> = mutableSetOf(),
    ): List<DiscoveryMix> {
        val nowMs = System.currentTimeMillis()
        val daySeed = (nowMs / 86_400_000L).toInt()

        // Weighted artist affinity: recency decay + play frequency + favorite boost + normalized artist dedup
        data class ArtistBucket(var displayName: String, var score: Double, val seeds: MutableList<Track> = mutableListOf())
        val buckets = linkedMapOf<String, ArtistBucket>()

        fun addScore(track: Track, delta: Double) {
            val (parsedArtist, _) = SmartRecommendationEngine.splitArtistAndTitle(track.artist, track.title)
            if (!SmartRecommendationEngine.isUsefulArtistName(parsedArtist)) return
            val normKey = SmartRecommendationEngine.normalizeArtistKey(parsedArtist)
            val existing = buckets[normKey]
            if (existing == null) {
                buckets[normKey] = ArtistBucket(displayName = parsedArtist.trim(), score = delta, seeds = mutableListOf(track))
            } else {
                existing.score += delta
                if (existing.seeds.size < 3 && existing.seeds.none { it.uri == track.uri }) {
                    existing.seeds.add(track)
                }
                // Prefer cleaner/shorter display name without "- Topic"
                if (parsedArtist.length in 2 until existing.displayName.length) {
                    existing.displayName = parsedArtist.trim()
                }
            }
        }

        historyTracks.forEach { (track, hist) ->
            val ageDays = ((nowMs - hist.lastPlayedAt).coerceAtLeast(0L) / 86_400_000.0)
            // Exponential-like recency decay: today = 1.0, 7d = 0.72, 30d = 0.35
            val recencyWeight = 1.0 / (1.0 + ageDays / 14.0)
            val playWeight = hist.playCount.coerceAtLeast(1) * 10.0 * recencyWeight
            addScore(track, playWeight)
        }
        allTracks.filter { it.uri in favorites }.forEach { track ->
            addScore(track, 18.0)
        }
        // Always include library artists with smaller base weight so large local libraries (e.g. 200+ songs)
        // produce rich personalized Daily Mixes even before listening history accumulates.
        if (buckets.size < 6 && allTracks.isNotEmpty()) {
            allTracks.forEach { track -> addScore(track, 2.5) }
        }

        val rankedArtists = buckets.entries
            .sortedByDescending { it.value.score }
            .map { it.value }
            .take(16)

        if (rankedArtists.isEmpty() && !includeOnline) return emptyList()

        // Partition artists into DISTINCT clusters (no duplicate artists across Daily Mixes!)
        val arabicArtists = rankedArtists.filter { isArabicText(it.displayName) }
        val latinArtists = rankedArtists.filterNot { isArabicText(it.displayName) }

        data class MixCluster(val label: String, val artists: List<ArtistBucket>, val isArabic: Boolean)
        val clusterDefinitions = mutableListOf<MixCluster>()
        val usedDisplayKeys = mutableSetOf<String>()

        fun addCluster(label: String, artists: List<ArtistBucket>, isArabic: Boolean) {
            val fresh = artists.filter { usedDisplayKeys.add(SmartRecommendationEngine.normalizeArtistKey(it.displayName)) }
            if (fresh.isNotEmpty() && clusterDefinitions.size < 4) {
                clusterDefinitions.add(MixCluster(label, fresh, isArabic))
            }
        }

        if (latinArtists.isNotEmpty()) {
            addCluster("Favorites Mix", latinArtists.take(3), false)
        }
        if (arabicArtists.isNotEmpty()) {
            addCluster("Arabic Mix", arabicArtists.take(3), true)
        }
        if (latinArtists.size > 3) {
            addCluster("${latinArtists[3].displayName} & More", latinArtists.drop(3).take(3), false)
        }
        if (arabicArtists.size > 3) {
            addCluster("Arabic Deep Cuts", arabicArtists.drop(3).take(3), true)
        }
        if (clusterDefinitions.isEmpty()) {
            if (allTracks.isNotEmpty()) {
                val seeded = allTracks.filter { isMusicSongCandidate(it.title, it.durationMs) }.take(12)
                if (seeded.isNotEmpty()) {
                    val sampleLabel = seeded.firstOrNull()?.title?.take(24) ?: "Library Mix"
                    clusterDefinitions.add(MixCluster(sampleLabel, listOf(ArtistBucket(sampleLabel, 1.0, seeded.toMutableList())), isArabicText(sampleLabel)))
                }
            }
            if (clusterDefinitions.isEmpty()) {
                clusterDefinitions.add(MixCluster("Pop Essentials", listOf(ArtistBucket("indie pop official audio", 1.0)), false))
                clusterDefinitions.add(MixCluster("Arabic Classics", listOf(ArtistBucket("arabic pop official audio", 1.0)), true))
            }
        }

        val dailySuffixPoolEn = listOf("official audio", "top songs", "essential tracks", "best songs")
        val dailySuffixPoolAr = listOf("اغاني", "اجمل اغاني", "مكس", "أفضل ما غنى")

        return clusterDefinitions.take(4).mapIndexed { index, cluster ->
            val mixNumber = index + 1
            val rawCandidates = mutableListOf<Pair<DiscoveryMixItem, String>>()
            val seenSongKeys = mutableSetOf<String>()
            val seenIds = mutableSetOf<String>()

            fun tryAdd(item: DiscoveryMixItem) {
                if (item.id in globalUsedIds) return
                val normArtist = SmartRecommendationEngine.normalizeArtistKey(item.artist)
                val normSong = SmartRecommendationEngine.normalizeSongKey(item.title)
                val dedupeKey = "$normArtist|$normSong"
                if (seenIds.add(item.id) && (normSong.isBlank() || seenSongKeys.add(dedupeKey))) {
                    rawCandidates.add(item to normArtist)
                }
            }

            // 1. Blend ~50% familiar matching local offline tracks (preserving BOTH offline & online!)
            val clusterArtistKeys = cluster.artists.map { SmartRecommendationEngine.normalizeArtistKey(it.displayName) }.toSet()
            val localCandidates = allTracks.filter { trk ->
                val (a, _) = SmartRecommendationEngine.splitArtistAndTitle(trk.artist, trk.title)
                val key = SmartRecommendationEngine.normalizeArtistKey(a)
                key in clusterArtistKeys && isMusicSongCandidate(trk.title, trk.durationMs)
            }.sortedByDescending { if (it.uri in favorites) 1 else 0 }
                .take(12)
            val rng = java.util.Random((daySeed + index * 31).toLong())
            localCandidates.shuffled(rng).take(8).forEach { tryAdd(it.toMixItem()) }

            // 2. Blend online tracks: native YouTube Watch Next radio from top seed + rotated artist queries
            if (includeOnline) {
                val seedTrack = cluster.artists.firstNotNullOfOrNull { it.seeds.firstOrNull() }
                if (seedTrack != null) {
                    val radioRecs = recommendationEngine.getOnlineRecommendations(seedTrack, limit = 10)
                    radioRecs.filter { isMusicSongCandidate(it.title, it.durationMs) }
                        .take(7)
                        .forEach { tryAdd(it.toMixItem()) }
                }
                if (youtubeCatalog != null) {
                    val suffixPool = if (cluster.isArabic) dailySuffixPoolAr else dailySuffixPoolEn
                    val suffix = suffixPool[(daySeed + index) % suffixPool.size]
                    for (artistBucket in cluster.artists.take(3)) {
                        val artist = artistBucket.displayName
                        val query = if (artist.contains("official audio", true) || artist.contains("اغاني")) {
                            artist
                        } else {
                            "$artist $suffix"
                        }
                        val res = youtubeCatalog.search(query, page = 0)
                        if (res is ProviderResult.Success) {
                            UnifiedTrackMerger.merge(res.data)
                                .filter { isMusicSongCandidate(it.title, it.durationMs) }
                                .shuffled(rng)
                                .take(5)
                                .forEach { rec -> tryAdd(rec.toMixItem()) }
                        }
                    }
                }
            }

            // 3. Interleave strictly across artists so mixes flow naturally (never 6 songs of Artist A in a row)
            val interleaved = SmartRecommendationEngine.interleaveByArtist(rawCandidates, maxConsecutiveSameArtist = 1)
                .take(22)
            interleaved.forEach { globalUsedIds.add(it.id) }
            interleaved.take(4).forEach { if (it.artworkUrl.isNotBlank()) globalUsedArtUrls.add(it.artworkUrl) }

            val (accent, secondary) = dailyPalettes[index % dailyPalettes.size]
            val cleanSubtitle = cluster.artists.joinToString(", ") { it.displayName }
            DiscoveryMix(
                id = "daily_mix_$mixNumber",
                kind = DiscoveryMixKind.DAILY_MIX,
                title = "Daily Mix $mixNumber",
                subtitle = cleanSubtitle,
                anchorLabel = cluster.label,
                accentHex = accent,
                secondaryHex = secondary,
                artworkUrl = interleaved.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl,
                items = interleaved,
            )
        }.filter { it.items.isNotEmpty() }
    }

    private suspend fun buildDiscoverWeekly(
        allTracks: List<Track>,
        historyTracks: List<Pair<Track, PlaybackHistoryEntity>>,
        playedUris: Set<String>,
        includeOnline: Boolean,
        globalUsedIds: MutableSet<String> = mutableSetOf(),
        globalUsedArtUrls: MutableSet<String> = mutableSetOf(),
    ): DiscoveryMix? {
        val rawItems = mutableListOf<Pair<DiscoveryMixItem, String>>()
        val seenIds = mutableSetOf<String>()
        val knownSongKeys = allTracks.map {
            "${SmartRecommendationEngine.normalizeArtistKey(it.artist)}|${SmartRecommendationEngine.normalizeSongKey(it.title)}"
        }.toMutableSet()

        fun tryAdd(item: DiscoveryMixItem, allowKnown: Boolean = false, allowGlobalReuse: Boolean = false) {
            if (!allowGlobalReuse && item.id in globalUsedIds) return
            if (!allowGlobalReuse && item.artworkUrl.isNotBlank() && item.artworkUrl in globalUsedArtUrls && rawItems.size < 4) return
            val normA = SmartRecommendationEngine.normalizeArtistKey(item.artist)
            val normS = SmartRecommendationEngine.normalizeSongKey(item.title)
            val songKey = "$normA|$normS"
            if (!allowKnown && normS.isNotBlank() && songKey in knownSongKeys) return
            if (seenIds.add(item.id) && (allowKnown || normS.isBlank() || knownSongKeys.add(songKey))) {
                rawItems.add(item to normA)
            }
        }

        // Seed from up to 3 distinct recently-replayed tracks via native YouTube radio (or top library tracks if no history)!
        val seedTracks = historyTracks
            .sortedByDescending { it.second.playCount * 10 + (it.second.lastPlayedAt / 3_600_000L).toInt() }
            .map { it.first }
            .distinctBy { SmartRecommendationEngine.normalizeArtistKey(it.artist) }
            .take(3)
            .ifEmpty {
                allTracks
                    .filter { isMusicSongCandidate(it.title, it.durationMs) && SmartRecommendationEngine.isUsefulArtistName(it.artist) }
                    .distinctBy { SmartRecommendationEngine.normalizeArtistKey(it.artist) }
                    .take(3)
            }

        if (includeOnline) {
            for (seed in seedTracks) {
                val radio = recommendationEngine.getOnlineRecommendations(seed, limit = 10)
                radio.filter { isMusicSongCandidate(it.title, it.durationMs) }
                    .take(7)
                    .forEach { tryAdd(it.toMixItem()) }
            }
            if (rawItems.size < 10 && youtubeCatalog != null) {
                val topArtist = seedTracks.firstOrNull()?.artist?.takeIf { SmartRecommendationEngine.isUsefulArtistName(it) }
                val query = if (!topArtist.isNullOrBlank()) "$topArtist similar artists official audio" else "indie alternative official audio"
                val res = youtubeCatalog.search(query, page = 0)
                if (res is ProviderResult.Success) {
                    UnifiedTrackMerger.merge(res.data)
                        .filter { isMusicSongCandidate(it.title, it.durationMs) }
                        .take(12)
                        .forEach { tryAdd(it.toMixItem()) }
                }
            }
        }

        if (!includeOnline || rawItems.size < 8) {
            val seedArtists = seedTracks.map { SmartRecommendationEngine.normalizeArtistKey(it.artist) }.toSet()
            val unplayedLocal = allTracks.filter { it.uri !in playedUris && isMusicSongCandidate(it.title, it.durationMs) }
            val prioritizedLocal = unplayedLocal.sortedByDescending {
                val key = SmartRecommendationEngine.normalizeArtistKey(it.artist)
                if (key in seedArtists) 2 else if (isArabicText(it.title) == seedTracks.any { s -> isArabicText(s.title) }) 1 else 0
            }
            prioritizedLocal.take(8).forEach { tryAdd(it.toMixItem(), allowKnown = true, allowGlobalReuse = false) }
            // Tiny libraries (<12 songs): fall back to unplayed local tracks even if included in a Daily Mix
            if (rawItems.isEmpty()) {
                prioritizedLocal.take(8).forEach { tryAdd(it.toMixItem(), allowKnown = true, allowGlobalReuse = true) }
            }
        }

        val items = SmartRecommendationEngine.interleaveByArtist(rawItems, maxConsecutiveSameArtist = 1).take(22)
        if (items.isEmpty()) return null
        items.forEach { globalUsedIds.add(it.id) }
        items.take(4).forEach { if (it.artworkUrl.isNotBlank()) globalUsedArtUrls.add(it.artworkUrl) }
        return DiscoveryMix(
            id = "discover_weekly",
            kind = DiscoveryMixKind.DISCOVER_WEEKLY,
            title = "Discover Weekly",
            subtitle = "Fresh picks tailored to your listening history",
            accentHex = "#22D3EE",
            secondaryHex = "#083344",
            artworkUrl = items.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl,
            items = items,
        )
    }

    private suspend fun buildFreshFinds(
        allTracks: List<Track>,
        playedUris: Set<String>,
        includeOnline: Boolean,
        globalUsedIds: MutableSet<String> = mutableSetOf(),
        globalUsedArtUrls: MutableSet<String> = mutableSetOf(),
    ): DiscoveryMix? {
        val rawItems = mutableListOf<Pair<DiscoveryMixItem, String>>()
        val seenIds = mutableSetOf<String>()
        val seenSongs = mutableSetOf<String>()

        fun tryAdd(item: DiscoveryMixItem, allowGlobalReuse: Boolean = false) {
            if (!allowGlobalReuse && item.id in globalUsedIds) return
            if (!allowGlobalReuse && item.artworkUrl.isNotBlank() && item.artworkUrl in globalUsedArtUrls && rawItems.size < 4) return
            val normA = SmartRecommendationEngine.normalizeArtistKey(item.artist)
            val normS = SmartRecommendationEngine.normalizeSongKey(item.title)
            if (seenIds.add(item.id) && (normS.isBlank() || seenSongs.add("$normA|$normS"))) {
                rawItems.add(item to normA)
            }
        }

        val arabicRatio = if (allTracks.isNotEmpty()) {
            allTracks.count { isArabicText(it.title) || isArabicText(it.artist) }.toFloat() / allTracks.size
        } else 0.5f

        if (includeOnline && youtubeCatalog != null) {
            val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
            val queries = buildList {
                if (arabicRatio <= 0.85f) add("new indie pop releases $year official audio")
                if (arabicRatio >= 0.25f) add("اغنية عربية جديدة $year official audio")
            }
            for (q in queries) {
                val res = youtubeCatalog.search(q, page = 0)
                if (res is ProviderResult.Success) {
                    UnifiedTrackMerger.merge(res.data)
                        .filter { isMusicSongCandidate(it.title, it.durationMs) }
                        .take(10)
                        .forEach { tryAdd(it.toMixItem()) }
                }
            }
        }

        val unplayedCandidates = allTracks.filter { it.uri !in playedUris && isMusicSongCandidate(it.title, it.durationMs) }.shuffled()
        unplayedCandidates.take(10).forEach { tryAdd(it.toMixItem(), allowGlobalReuse = false) }
        if (rawItems.isEmpty()) {
            unplayedCandidates.take(10).forEach { tryAdd(it.toMixItem(), allowGlobalReuse = true) }
        }

        val items = SmartRecommendationEngine.interleaveByArtist(rawItems, maxConsecutiveSameArtist = 1).take(20)
        if (items.isEmpty()) return null
        items.forEach { globalUsedIds.add(it.id) }
        items.take(4).forEach { if (it.artworkUrl.isNotBlank()) globalUsedArtUrls.add(it.artworkUrl) }
        return DiscoveryMix(
            id = "fresh_finds",
            kind = DiscoveryMixKind.FRESH_FINDS,
            title = "Fresh Finds",
            subtitle = "New sounds & undiscovered gems",
            accentHex = "#F43F5E",
            secondaryHex = "#4C0519",
            artworkUrl = items.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl,
            items = items,
        )
    }

    private suspend fun buildBecauseYouListenedShelves(
        allTracks: List<Track>,
        historyTracks: List<Pair<Track, PlaybackHistoryEntity>>,
        playedUris: Set<String>,
        favorites: Set<String>,
        includeOnline: Boolean,
    ): List<DiscoveryMix> {
        val nowMs = System.currentTimeMillis()
        // Rank seeds by engagement (playCount + recency + favorite), ignoring accidental single plays when richer seeds exist
        val seeds = historyTracks
            .sortedByDescending { (trk, hist) ->
                val ageDays = ((nowMs - hist.lastPlayedAt).coerceAtLeast(0L) / 86_400_000.0)
                val recency = 1.0 / (1.0 + ageDays / 7.0)
                val favBonus = if (trk.uri in favorites) 12.0 else 0.0
                (hist.playCount.coerceAtLeast(1) * 8.0 + favBonus) * recency
            }
            .map { it.first }
            .distinctBy { SmartRecommendationEngine.normalizeArtistKey(it.artist).ifBlank { SmartRecommendationEngine.normalizeSongKey(it.title) } }
            .take(3)
            .ifEmpty { allTracks.filter { it.uri in favorites }.take(2) }

        val globalSeenSongs = mutableSetOf<String>()
        return seeds.mapIndexedNotNull { idx, seed ->
            val label = seed.artist.takeIf { it.isNotBlank() && !it.equals("unknown", true) } ?: seed.title
            val rawItems = mutableListOf<Pair<DiscoveryMixItem, String>>()
            val seenIds = mutableSetOf<String>()

            fun tryAdd(item: DiscoveryMixItem) {
                val normA = SmartRecommendationEngine.normalizeArtistKey(item.artist)
                val normS = SmartRecommendationEngine.normalizeSongKey(item.title)
                val songKey = "$normA|$normS"
                if (seenIds.add(item.id) && (normS.isBlank() || globalSeenSongs.add(songKey))) {
                    rawItems.add(item to normA)
                }
            }

            if (includeOnline) {
                val online = recommendationEngine.getOnlineRecommendations(seed, limit = 15)
                online.filter { isMusicSongCandidate(it.title, it.durationMs) }.forEach { tryAdd(it.toMixItem()) }
            }

            if (!includeOnline || rawItems.size < 4) {
                val offline = recommendationEngine.getOfflineRecommendations(
                    currentTrack = seed,
                    allTracks = allTracks,
                    historyUris = playedUris.toList(),
                    favorites = favorites,
                    limit = 8,
                )
                offline.filter { isMusicSongCandidate(it.title, it.durationMs) }.forEach { tryAdd(it.toMixItem()) }
            }

            val items = SmartRecommendationEngine.interleaveByArtist(rawItems, maxConsecutiveSameArtist = 1).take(15)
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
                items = items,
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
                ?.let { "https://i.ytimg.com/vi/$it/maxresdefault.jpg" }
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

    private fun isArabicText(text: String): Boolean = SmartRecommendationEngine.isArabicText(text)

    private fun isMusicSongCandidate(title: String, durationMs: Long): Boolean =
        SmartRecommendationEngine.isMusicSongCandidate(title, durationMs)
}
