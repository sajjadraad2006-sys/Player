package dev.auralis.studio.library

import android.content.Context
import dev.auralis.studio.core.database.PlaybackHistoryEntity
import dev.auralis.studio.core.model.AlbumPlayStat
import dev.auralis.studio.core.model.ArtistPlayStat
import dev.auralis.studio.core.model.ExternalPlaylistBundle
import dev.auralis.studio.core.model.ListenerStage
import dev.auralis.studio.core.model.ListeningEventRecord
import dev.auralis.studio.core.model.ListeningStatsSummary
import dev.auralis.studio.core.model.MoodGenreCard
import dev.auralis.studio.core.model.PersonalRecordItem
import dev.auralis.studio.core.model.PlaylistPortabilityFormat
import dev.auralis.studio.core.model.PortableTrackEntry
import dev.auralis.studio.core.model.RewindSlideKind
import dev.auralis.studio.core.model.RewindStorySlide
import dev.auralis.studio.core.model.SmartPlaylistKind
import dev.auralis.studio.core.model.SmartPlaylistPreset
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.core.model.TrackPlayStat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Base64
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.math.roundToInt

@Serializable
private data class PersistedStatsFile(
    val schemaVersion: Int = 1,
    val events: List<ListeningEventRecord> = emptyList(),
)

@Serializable
private data class PortableBackupEnvelope(
    val schemaVersion: Int = 1,
    val exportedAtMs: Long = System.currentTimeMillis(),
    val playlists: List<ExternalPlaylistBundle> = emptyList(),
    val settingsJson: String? = null,
)

@Serializable
private data class CShareTrackCompact(
    val t: String,
    val a: String = "",
    val al: String = "",
    val u: String = "",
    val ms: Long = 0L,
    val i: String = "",
)

@Serializable
private data class CSharePayloadCompact(
    val v: Int = 1,
    val n: String,
    val d: String = "",
    val ts: Long = 0L,
    val tr: List<CShareTrackCompact> = emptyList(),
)

/**
 * Shared Listening Stats, Rewind Stories, Smart Playlists, Mood Discovery,
 * and Playlist Portability (CSV/Exportify, JSON Backup, M3U, CShare) engine.
 *
 * Uses atomic JSON file writes (temp + rename/move) so Room DB schema stays untouched.
 */
class StatsAndDiscoveryEngine(
    private val storageFile: File,
) {
    constructor(context: Context) : this(File(context.filesDir, "lyrune_listening_stats_v1.json"))

    private val mutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    @Volatile
    private var loaded = false
    private val events = mutableListOf<ListeningEventRecord>()

    val moodGenreCards: List<MoodGenreCard> = listOf(
        MoodGenreCard(
            id = "chill",
            title = "Late Night Chill",
            subtitle = "Ambient, acoustic & slow grooves",
            query = "chill acoustic ambient",
            accentHex = "#38BDF8",
            secondaryHex = "#1E293B",
            keywords = listOf("chill", "ambient", "acoustic", "lofi", "lo-fi", "slowed", "reverb", "هادئ", "روقان"),
        ),
        MoodGenreCard(
            id = "focus",
            title = "Deep Focus",
            subtitle = "Instrumental & minimal soundscapes",
            query = "instrumental study focus",
            accentHex = "#A78BFA",
            secondaryHex = "#1E1B4B",
            keywords = listOf("instrumental", "piano", "study", "focus", "classical", "soundtrack", "موسيقى", "عزف"),
        ),
        MoodGenreCard(
            id = "energy",
            title = "High Energy",
            subtitle = "Club, workout, rock & upbeat mixes",
            query = "workout energy remix hits",
            accentHex = "#FA2D48",
            secondaryHex = "#450A0A",
            keywords = listOf("remix", "club", "dance", "workout", "rock", "hip hop", "rap", "nightcore", "sped up", "دبكة", "مكس"),
        ),
        MoodGenreCard(
            id = "tarab",
            title = "Arabic Tarab & Oud",
            subtitle = "Authentic Arabic classics & sessions",
            query = "طرب عربي عود جلسات",
            accentHex = "#FF8A00",
            secondaryHex = "#431407",
            keywords = listOf("طرب", "عود", "جلسة", "عراقي", "خليجي", "شامي", "مصري", "موال"),
        ),
        MoodGenreCard(
            id = "feel_good",
            title = "Feel Good",
            subtitle = "Bright pop, indie & sunny rhythms",
            query = "feel good indie pop",
            accentHex = "#C9FB00",
            secondaryHex = "#1A2E05",
            keywords = listOf("pop", "indie", "happy", "summer", "funk", "groove"),
        ),
        MoodGenreCard(
            id = "throwback",
            title = "Timeless Throwbacks",
            subtitle = "Nostalgic favorites across decades",
            query = "classic throwback hits",
            accentHex = "#F472B6",
            secondaryHex = "#500724",
            keywords = listOf("classic", "retro", "old", "90s", "80s", "2000s", "ذكريات", "قديم"),
        ),
    )

    suspend fun load(): List<ListeningEventRecord> = withContext(Dispatchers.IO) {
        mutex.withLock {
            loadLocked()
            events.toList()
        }
    }

    suspend fun recordPlayEvent(
        track: Track,
        listenDurationMs: Long = track.durationMs.coerceAtLeast(15_000L),
        playedAtMs: Long = System.currentTimeMillis(),
        moodTag: String = inferMoodTag(track),
    ) = withContext(Dispatchers.IO) {
        if (track.uri.isBlank() && track.title.isBlank()) return@withContext
        mutex.withLock {
            loadLocked()
            val entry = ListeningEventRecord(
                trackUri = track.uri,
                title = track.title.ifBlank { track.displayName },
                artist = track.artist.ifBlank { "Unknown Artist" },
                album = track.album,
                artworkUri = track.artworkUri,
                playedAtMs = playedAtMs,
                durationMs = listenDurationMs.coerceAtLeast(0L),
                moodTag = moodTag,
            )
            events.add(entry)
            if (events.size > MAX_STORED_EVENTS) {
                val excess = events.size - MAX_STORED_EVENTS
                repeat(excess) { events.removeAt(0) }
            }
            persistLocked()
        }
    }

    suspend fun addListenDuration(
        trackUri: String,
        deltaMs: Long,
        fallbackTrack: Track? = null,
        nowMs: Long = System.currentTimeMillis(),
    ) = withContext(Dispatchers.IO) {
        if (trackUri.isBlank() || deltaMs <= 0L) return@withContext
        mutex.withLock {
            loadLocked()
            val lastIdx = events.indexOfLast { it.trackUri == trackUri }
            if (lastIdx >= 0) {
                val prev = events[lastIdx]
                events[lastIdx] = prev.copy(durationMs = (prev.durationMs + deltaMs).coerceAtLeast(0L))
            } else if (fallbackTrack != null) {
                events.add(
                    ListeningEventRecord(
                        trackUri = trackUri,
                        title = fallbackTrack.title.ifBlank { fallbackTrack.displayName },
                        artist = fallbackTrack.artist.ifBlank { "Unknown Artist" },
                        album = fallbackTrack.album,
                        artworkUri = fallbackTrack.artworkUri,
                        playedAtMs = nowMs,
                        durationMs = deltaMs,
                        moodTag = inferMoodTag(fallbackTrack),
                    ),
                )
            }
            persistLocked()
        }
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        mutex.withLock {
            events.clear()
            loaded = true
            persistLocked()
        }
    }

    fun snapshotEvents(): List<ListeningEventRecord> = synchronized(events) {
        if (!loaded) loadLockedSyncSafe()
        events.toList()
    }

    fun computeStatsSummary(
        allTracks: List<Track>,
        roomHistory: List<PlaybackHistoryEntity> = emptyList(),
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): ListeningStatsSummary {
        val currentEvents = snapshotEvents()
        val trackByUri = allTracks.associateBy { it.uri }

        // Combine JSON events + any historical Room plays not yet covered in JSON events
        val eventCountsByUri = currentEvents.groupingBy { it.trackUri }.eachCount()
        val combinedEvents = currentEvents.toMutableList()
        for (roomRow in roomHistory) {
            val recordedCount = eventCountsByUri[roomRow.trackUri] ?: 0
            val missingPlays = (roomRow.playCount - recordedCount).coerceAtLeast(0)
            if (missingPlays > 0) {
                val track = trackByUri[roomRow.trackUri]
                val estDuration = (track?.durationMs?.takeIf { it > 0L } ?: 180_000L)
                repeat(missingPlays.coerceAtMost(50)) { idx ->
                    combinedEvents.add(
                        ListeningEventRecord(
                            trackUri = roomRow.trackUri,
                            title = track?.title?.ifBlank { track.displayName }
                                ?: roomRow.trackUri.substringAfterLast('/').ifBlank { "Track" },
                            artist = track?.artist?.ifBlank { "Unknown Artist" } ?: "Unknown Artist",
                            album = track?.album.orEmpty(),
                            artworkUri = track?.artworkUri,
                            playedAtMs = (roomRow.lastPlayedAt - idx * 60_000L).coerceAtLeast(0L),
                            durationMs = estDuration,
                            moodTag = track?.let(::inferMoodTag).orEmpty(),
                        ),
                    )
                }
            }
        }

        if (combinedEvents.isEmpty()) {
            return ListeningStatsSummary()
        }

        val totalListenMs = combinedEvents.sumOf { it.durationMs.coerceAtLeast(0L) }
        val totalPlays = combinedEvents.size
        val uniqueTracks = combinedEvents.map { it.trackUri.ifBlank { "${it.artist}|${it.title}" } }.toSet().size
        val uniqueArtists = combinedEvents
            .map { it.artist.trim() }
            .filter { it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true) }
            .toSet()
            .size

        // Trailing 7-day rhythm
        val today = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
        val dayBuckets = Array(7) { offset -> today.minusDays((6 - offset).toLong()) }
        val dayCounts = MutableList(7) { 0 }
        val activeDaysLast14 = mutableSetOf<LocalDate>()
        val fourteenDaysAgo = today.minusDays(13)

        for (ev in combinedEvents) {
            if (ev.playedAtMs <= 0L) continue
            val d = Instant.ofEpochMilli(ev.playedAtMs).atZone(zoneId).toLocalDate()
            if (!d.isBefore(fourteenDaysAgo) && !d.isAfter(today)) {
                activeDaysLast14.add(d)
            }
            val bucketIdx = dayBuckets.indexOf(d)
            if (bucketIdx >= 0) {
                dayCounts[bucketIdx] = dayCounts[bucketIdx] + 1
            }
        }

        val rhythmLabels = dayBuckets.map {
            it.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
        }

        val dayConsistency = (activeDaysLast14.size / 14f).coerceIn(0f, 1f)
        val volumeFactor = (totalPlays / 30f).coerceIn(0f, 1f)
        val consistencyScore = ((dayConsistency * 70f) + (volumeFactor * 30f)).roundToInt().coerceIn(0, 100)

        val listenerStage = when {
            consistencyScore >= 65 && totalPlays >= 15 -> ListenerStage.DEEP_FOCUS
            consistencyScore >= 30 || totalPlays >= 5 -> ListenerStage.FLOW
            else -> ListenerStage.DISCOVERY
        }

        // Top tracks
        val topTracks = combinedEvents
            .groupBy { it.trackUri.ifBlank { "${it.artist}|${it.title}" } }
            .map { (key, group) ->
                val sample = group.maxByOrNull { it.playedAtMs } ?: group.first()
                val libTrack = trackByUri[sample.trackUri]
                TrackPlayStat(
                    trackUri = key,
                    title = libTrack?.title?.ifBlank { sample.title } ?: sample.title,
                    artist = libTrack?.artist?.ifBlank { sample.artist } ?: sample.artist,
                    album = libTrack?.album?.ifBlank { sample.album } ?: sample.album,
                    artworkUri = libTrack?.artworkUri ?: sample.artworkUri,
                    playCount = group.size,
                    totalListenMs = group.sumOf { it.durationMs.coerceAtLeast(0L) },
                    lastPlayedAtMs = group.maxOf { it.playedAtMs },
                )
            }
            .sortedWith(compareByDescending<TrackPlayStat> { it.playCount }.thenByDescending { it.totalListenMs })
            .take(25)

        // Top artists
        val topArtists = combinedEvents
            .filter { it.artist.isNotBlank() && !it.artist.equals("Unknown Artist", ignoreCase = true) }
            .groupBy { it.artist.trim() }
            .map { (artist, group) ->
                val art = group.firstNotNullOfOrNull { trackByUri[it.trackUri]?.artworkUri ?: it.artworkUri }
                ArtistPlayStat(
                    artist = artist,
                    playCount = group.size,
                    totalListenMs = group.sumOf { it.durationMs.coerceAtLeast(0L) },
                    trackCount = group.map { it.trackUri }.toSet().size,
                    artworkUri = art,
                )
            }
            .sortedWith(compareByDescending<ArtistPlayStat> { it.totalListenMs }.thenByDescending { it.playCount })
            .take(15)

        // Top albums
        val topAlbums = combinedEvents
            .filter { it.album.isNotBlank() && !it.album.equals("Unknown Album", ignoreCase = true) }
            .groupBy { it.album.trim() }
            .map { (album, group) ->
                val sample = group.first()
                val art = group.firstNotNullOfOrNull { trackByUri[it.trackUri]?.artworkUri ?: it.artworkUri }
                AlbumPlayStat(
                    album = album,
                    artist = sample.artist,
                    playCount = group.size,
                    totalListenMs = group.sumOf { it.durationMs.coerceAtLeast(0L) },
                    artworkUri = art,
                )
            }
            .sortedWith(compareByDescending<AlbumPlayStat> { it.totalListenMs }.thenByDescending { it.playCount })
            .take(15)

        // Personal records
        val records = buildList {
            topTracks.firstOrNull()?.let { top ->
                add(
                    PersonalRecordItem(
                        id = "most_played_track",
                        title = "Most Replayed Track",
                        value = "${top.playCount} plays",
                        subtitle = "${top.title} — ${top.artist}",
                    ),
                )
            }
            topArtists.firstOrNull()?.let { topArt ->
                val mins = (topArt.totalListenMs / 60_000L).coerceAtLeast(1L)
                add(
                    PersonalRecordItem(
                        id = "top_artist",
                        title = "Favorite Artist",
                        value = topArt.artist,
                        subtitle = "$mins min • ${topArt.playCount} plays",
                    ),
                )
            }
            val peakIdx = dayCounts.indices.maxByOrNull { dayCounts[it] } ?: 0
            if (dayCounts[peakIdx] > 0) {
                add(
                    PersonalRecordItem(
                        id = "peak_day",
                        title = "Peak Day This Week",
                        value = rhythmLabels[peakIdx],
                        subtitle = "${dayCounts[peakIdx]} plays recorded",
                    ),
                )
            }
            add(
                PersonalRecordItem(
                    id = "active_days",
                    title = "14-Day Streak Activity",
                    value = "${activeDaysLast14.size}/14 days",
                    subtitle = "${listenerStage.label} stage ($consistencyScore% score)",
                ),
            )
        }

        return ListeningStatsSummary(
            totalListenMs = totalListenMs,
            totalPlays = totalPlays,
            uniqueTracks = uniqueTracks,
            uniqueArtists = uniqueArtists,
            consistencyScore = consistencyScore,
            listenerStage = listenerStage,
            weeklyRhythm = dayCounts,
            weeklyRhythmLabels = rhythmLabels,
            topTracks = topTracks,
            topArtists = topArtists,
            topAlbums = topAlbums,
            personalRecords = records,
            recentEvents = combinedEvents.sortedByDescending { it.playedAtMs }.take(50),
        )
    }

    fun generateRewindSlides(
        summary: ListeningStatsSummary,
        allTracks: List<Track>,
    ): List<RewindStorySlide> {
        val totalMins = (summary.totalListenMs / 60_000L)
        val topTrack = summary.topTracks.firstOrNull()
        val topArtist = summary.topArtists.firstOrNull()
        val peakIdx = summary.weeklyRhythm.indices.maxByOrNull { summary.weeklyRhythm[it] } ?: 0
        val peakDayLabel = summary.weeklyRhythmLabels.getOrElse(peakIdx) { "Today" }
        val peakPlays = summary.weeklyRhythm.getOrElse(peakIdx) { 0 }

        val dominantMood = summary.recentEvents
            .map { it.moodTag }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
            ?: inferDominantLibraryMood(allTracks)

        val personaTitle = when (summary.listenerStage) {
            ListenerStage.DEEP_FOCUS -> "The Sonic Architect"
            ListenerStage.FLOW -> "The Rhythm Explorer"
            ListenerStage.DISCOVERY -> "The Curious Collector"
        }

        return listOf(
            RewindStorySlide(
                kind = RewindSlideKind.TOTAL_MINUTES,
                headline = "Your Listening Time",
                primaryMetric = if (totalMins > 0) "$totalMins min" else "${allTracks.size} tracks",
                secondaryText = if (summary.totalPlays > 0) {
                    "${summary.totalPlays} plays across ${summary.uniqueTracks} unique tracks"
                } else {
                    "Start playing music to build your listening timeline"
                },
                accentHex = "#A78BFA",
                backgroundHex = "#120F24",
                highlights = listOf(
                    "${summary.uniqueArtists} artists",
                    "${summary.consistencyScore}% consistency",
                ),
            ),
            RewindStorySlide(
                kind = RewindSlideKind.TOP_TRACK,
                headline = "On Repeat",
                primaryMetric = topTrack?.title ?: allTracks.firstOrNull()?.title ?: "No Track Yet",
                secondaryText = if (topTrack != null) {
                    "${topTrack.artist} • ${topTrack.playCount} plays"
                } else {
                    "Play your favorites to crown your #1 track"
                },
                accentHex = "#FA2D48",
                backgroundHex = "#1F0A12",
                artworkUri = topTrack?.artworkUri ?: allTracks.firstOrNull()?.artworkUri,
            ),
            RewindStorySlide(
                kind = RewindSlideKind.TOP_ARTIST,
                headline = "Your #1 Artist",
                primaryMetric = topArtist?.artist ?: allTracks.firstOrNull { it.artist.isNotBlank() }?.artist ?: "Various Artists",
                secondaryText = if (topArtist != null) {
                    "${(topArtist.totalListenMs / 60_000L).coerceAtLeast(1)} minutes • ${topArtist.trackCount} songs"
                } else {
                    "Your library spans ${allTracks.map { it.artist }.filter { it.isNotBlank() }.toSet().size} artists"
                },
                accentHex = "#FF8A00",
                backgroundHex = "#211206",
                artworkUri = topArtist?.artworkUri,
            ),
            RewindStorySlide(
                kind = RewindSlideKind.TOP_GENRE_MOOD,
                headline = "Top Sonic Vibe",
                primaryMetric = dominantMood,
                secondaryText = "Shaped by your playback patterns and track tags",
                accentHex = "#38BDF8",
                backgroundHex = "#091A24",
            ),
            RewindStorySlide(
                kind = RewindSlideKind.PEAK_DAY,
                headline = "Peak Listening Day",
                primaryMetric = peakDayLabel,
                secondaryText = if (peakPlays > 0) "$peakPlays plays on your busiest day this week" else "Waiting for your next listening session",
                accentHex = "#C9FB00",
                backgroundHex = "#0D1C08",
            ),
            RewindStorySlide(
                kind = RewindSlideKind.LISTENER_PERSONA,
                headline = "Listener Persona",
                primaryMetric = personaTitle,
                secondaryText = "${summary.listenerStage.label} Stage • ${summary.listenerStage.description}",
                accentHex = "#F472B6",
                backgroundHex = "#210B1B",
            ),
            RewindStorySlide(
                kind = RewindSlideKind.SUMMARY_CARD,
                headline = "Lyrune Rewind Summary",
                primaryMetric = "${totalMins}m • ${summary.totalPlays} plays",
                secondaryText = buildString {
                    append(topArtist?.artist ?: "Lyrune")
                    if (topTrack != null) append(" • #1 ${topTrack.title}")
                },
                accentHex = "#A78BFA",
                backgroundHex = "#0B0D14",
                artworkUri = topTrack?.artworkUri ?: topArtist?.artworkUri,
                highlights = listOfNotNull(
                    topTrack?.let { "Top Song: ${it.title}" },
                    topArtist?.let { "Top Artist: ${it.artist}" },
                    "Vibe: $dominantMood",
                    "Stage: ${summary.listenerStage.label}",
                ),
            ),
        )
    }

    fun generateSmartPlaylists(
        allTracks: List<Track>,
        favorites: Set<String> = emptySet(),
        roomHistory: List<PlaybackHistoryEntity> = emptyList(),
        downloadedUris: Set<String> = emptySet(),
        nowMs: Long = System.currentTimeMillis(),
        limitPerPlaylist: Int = 40,
    ): List<SmartPlaylistPreset> {
        val trackByUri = allTracks.associateBy { it.uri }
        val eventSnapshot = snapshotEvents()
        val playCountByUri = mutableMapOf<String, Int>()
        val lastPlayedByUri = mutableMapOf<String, Long>()

        for (ev in eventSnapshot) {
            playCountByUri[ev.trackUri] = (playCountByUri[ev.trackUri] ?: 0) + 1
            val prevTs = lastPlayedByUri[ev.trackUri] ?: 0L
            if (ev.playedAtMs > prevTs) lastPlayedByUri[ev.trackUri] = ev.playedAtMs
        }
        for (row in roomHistory) {
            playCountByUri[row.trackUri] = maxOf(playCountByUri[row.trackUri] ?: 0, row.playCount)
            val prevTs = lastPlayedByUri[row.trackUri] ?: 0L
            if (row.lastPlayedAt > prevTs) lastPlayedByUri[row.trackUri] = row.lastPlayedAt
        }

        // 1. Most Played
        val mostPlayed = allTracks
            .filter { (playCountByUri[it.uri] ?: 0) > 0 }
            .sortedWith(
                compareByDescending<Track> { playCountByUri[it.uri] ?: 0 }
                    .thenByDescending { lastPlayedByUri[it.uri] ?: 0L },
            )
            .ifEmpty { allTracks.filter { it.uri in favorites } }
            .take(limitPerPlaylist)

        // 2. Recently Added
        val recentlyAdded = allTracks
            .sortedWith(
                compareByDescending<Track> { it.dateAddedSeconds }
                    .thenByDescending { it.id },
            )
            .take(limitPerPlaylist)

        // 3. Forgotten Favorites (favorited or played >= 2 times, not played in last 7 days or oldest played)
        val sevenDaysMs = 7L * 24 * 60 * 60 * 1000L
        val forgottenFavorites = allTracks
            .filter { track ->
                val isFav = track.uri in favorites
                val plays = playCountByUri[track.uri] ?: 0
                val lastPlayed = lastPlayedByUri[track.uri] ?: 0L
                val isStale = lastPlayed == 0L || (nowMs - lastPlayed) >= sevenDaysMs
                (isFav || plays >= 2) && isStale
            }
            .sortedBy { lastPlayedByUri[it.uri] ?: 0L }
            .ifEmpty {
                allTracks
                    .filter { it.uri in favorites }
                    .sortedBy { lastPlayedByUri[it.uri] ?: 0L }
            }
            .take(limitPerPlaylist)

        // 4. Late Night Chill (exclude high-energy club/remix cuts even if >= 4:00)
        val chillKeywords = moodGenreCards.first { it.id == "chill" }.keywords +
            moodGenreCards.first { it.id == "focus" }.keywords
        val energyKeywords = moodGenreCards.first { it.id == "energy" }.keywords
        val lateNightTracks = allTracks
            .filter { track ->
                val hay = "${track.title} ${track.artist} ${track.album}".lowercase()
                val hasChill = chillKeywords.any { hay.contains(it) }
                val hasEnergy = energyKeywords.any { hay.contains(it) }
                hasChill || (!hasEnergy && track.durationMs >= 240_000L)
            }
            .sortedWith(
                compareByDescending<Track> { track ->
                    val hay = "${track.title} ${track.artist} ${track.album}".lowercase()
                    chillKeywords.count { hay.contains(it) } * 3 +
                        (if (track.uri in favorites) 2 else 0) +
                        (if ((playCountByUri[track.uri] ?: 0) > 0) 1 else 0)
                }.thenByDescending { playCountByUri[it.uri] ?: 0 }
            )
            .distinctBy { SmartRecommendationEngine.normalizeSongKey(it.title) }
            .let { list ->
                SmartRecommendationEngine.interleaveByArtist(
                    list.map { it to SmartRecommendationEngine.normalizeArtistKey(it.artist) },
                    maxConsecutiveSameArtist = 2,
                )
            }
            .take(limitPerPlaylist)

        // 5. High Energy
        val highEnergyTracks = allTracks
            .filter { track ->
                val hay = "${track.title} ${track.artist} ${track.album}".lowercase()
                energyKeywords.any { hay.contains(it) }
            }
            .sortedByDescending { track ->
                val hay = "${track.title} ${track.artist} ${track.album}".lowercase()
                energyKeywords.count { hay.contains(it) } * 3 + (playCountByUri[track.uri] ?: 0)
            }
            .ifEmpty {
                allTracks.filter { it.durationMs in 90_000L..235_000L }
                    .sortedByDescending { playCountByUri[it.uri] ?: 0 }
            }
            .distinctBy { SmartRecommendationEngine.normalizeSongKey(it.title) }
            .take(limitPerPlaylist)

        // 6. Offline Ready
        val offlineReady = allTracks
            .filter { track ->
                track.uri in downloadedUris || !track.uri.startsWith("http", ignoreCase = true)
            }
            .take(limitPerPlaylist)

        // 7. Artist Spotlight (normalized artist grouping eliminates "- Topic"/casing duplicates)
        val spotlightGroup = allTracks
            .filter { it.artist.isNotBlank() && !it.artist.equals("<unknown>", true) && !it.artist.equals("Unknown Artist", true) }
            .groupBy { SmartRecommendationEngine.normalizeArtistKey(it.artist) }
            .filterKeys { it.isNotBlank() }
            .maxByOrNull { (_, list) ->
                list.sumOf { (playCountByUri[it.uri] ?: 0) * 10 + (if (it.uri in favorites) 12 else 0) + 1 }
            }
        val spotlightArtist = spotlightGroup?.value?.minByOrNull { it.artist.trim().length }?.artist?.trim()
        val spotlightTracks = if (spotlightGroup != null) {
            spotlightGroup.value
                .sortedWith(
                    compareByDescending<Track> { playCountByUri[it.uri] ?: 0 }
                        .thenByDescending { it.uri in favorites }
                )
                .distinctBy { SmartRecommendationEngine.normalizeSongKey(it.title) }
                .take(limitPerPlaylist)
        } else {
            emptyList()
        }

        return listOf(
            SmartPlaylistPreset(
                kind = SmartPlaylistKind.MOST_PLAYED,
                id = "smart_most_played",
                title = SmartPlaylistKind.MOST_PLAYED.defaultTitle,
                subtitle = SmartPlaylistKind.MOST_PLAYED.subtitle,
                accentHex = "#FA2D48",
                iconName = "local_fire_department",
                trackCount = mostPlayed.size,
                tracks = mostPlayed,
            ),
            SmartPlaylistPreset(
                kind = SmartPlaylistKind.RECENTLY_ADDED,
                id = "smart_recently_added",
                title = SmartPlaylistKind.RECENTLY_ADDED.defaultTitle,
                subtitle = SmartPlaylistKind.RECENTLY_ADDED.subtitle,
                accentHex = "#38BDF8",
                iconName = "new_releases",
                trackCount = recentlyAdded.size,
                tracks = recentlyAdded,
            ),
            SmartPlaylistPreset(
                kind = SmartPlaylistKind.FORGOTTEN_FAVORITES,
                id = "smart_forgotten_favorites",
                title = SmartPlaylistKind.FORGOTTEN_FAVORITES.defaultTitle,
                subtitle = SmartPlaylistKind.FORGOTTEN_FAVORITES.subtitle,
                accentHex = "#A78BFA",
                iconName = "history",
                trackCount = forgottenFavorites.size,
                tracks = forgottenFavorites,
            ),
            SmartPlaylistPreset(
                kind = SmartPlaylistKind.LATE_NIGHT_CHILL,
                id = "smart_late_night_chill",
                title = SmartPlaylistKind.LATE_NIGHT_CHILL.defaultTitle,
                subtitle = SmartPlaylistKind.LATE_NIGHT_CHILL.subtitle,
                accentHex = "#6366F1",
                iconName = "nights_stay",
                trackCount = lateNightTracks.size,
                tracks = lateNightTracks,
            ),
            SmartPlaylistPreset(
                kind = SmartPlaylistKind.HIGH_ENERGY,
                id = "smart_high_energy",
                title = SmartPlaylistKind.HIGH_ENERGY.defaultTitle,
                subtitle = SmartPlaylistKind.HIGH_ENERGY.subtitle,
                accentHex = "#FF8A00",
                iconName = "bolt",
                trackCount = highEnergyTracks.size,
                tracks = highEnergyTracks,
            ),
            SmartPlaylistPreset(
                kind = SmartPlaylistKind.OFFLINE_READY,
                id = "smart_offline_ready",
                title = SmartPlaylistKind.OFFLINE_READY.defaultTitle,
                subtitle = SmartPlaylistKind.OFFLINE_READY.subtitle,
                accentHex = "#22C55E",
                iconName = "offline_pin",
                trackCount = offlineReady.size,
                tracks = offlineReady,
            ),
            SmartPlaylistPreset(
                kind = SmartPlaylistKind.ARTIST_SPOTLIGHT,
                id = "smart_artist_spotlight",
                title = spotlightArtist?.let { "$it Spotlight" } ?: SmartPlaylistKind.ARTIST_SPOTLIGHT.defaultTitle,
                subtitle = spotlightArtist?.let { "Essential tracks from $it" } ?: SmartPlaylistKind.ARTIST_SPOTLIGHT.subtitle,
                accentHex = "#C9FB00",
                iconName = "person",
                trackCount = spotlightTracks.size,
                tracks = spotlightTracks,
            ),
        )
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Playlist Portability: CSV (Exportify), JSON Backup, M3U, CShare
    // ─────────────────────────────────────────────────────────────────────────

    fun exportCsv(bundle: ExternalPlaylistBundle): String {
        val sb = StringBuilder()
        sb.appendLine("Track URI,Track Name,Artist Name(s),Album Name,Duration (ms)")
        for (t in bundle.tracks) {
            sb.append(csvEscape(t.uri)).append(',')
                .append(csvEscape(t.title)).append(',')
                .append(csvEscape(t.artist)).append(',')
                .append(csvEscape(t.album)).append(',')
                .append(t.durationMs)
                .append('\n')
        }
        return sb.toString()
    }

    fun importCsv(
        csvText: String,
        playlistName: String = "Imported CSV Playlist",
    ): ExternalPlaylistBundle {
        val rows = parseCsvRows(csvText.removePrefix("\uFEFF"))
        if (rows.isEmpty()) {
            return ExternalPlaylistBundle(name = playlistName, sourceFormat = "CSV", tracks = emptyList())
        }
        val header = rows.first().map { it.trim().lowercase() }
        val hasHeader = header.any {
            it.contains("track") || it.contains("title") || it.contains("artist") || it.contains("uri")
        }

        val uriIdx: Int
        val titleIdx: Int
        val artistIdx: Int
        val albumIdx: Int
        val durationIdx: Int
        val isrcIdx: Int
        val dataRows: List<List<String>>

        if (hasHeader) {
            uriIdx = header.indexOfFirst { it == "track uri" || it == "spotify uri" || it == "uri" || it == "url" }
            titleIdx = header.indexOfFirst { it == "track name" || it == "title" || it == "name" || it == "song" }
            artistIdx = header.indexOfFirst { it.startsWith("artist") }
            albumIdx = header.indexOfFirst { it.startsWith("album") && !it.contains("artist") }
            durationIdx = header.indexOfFirst { it.contains("duration") }
            isrcIdx = header.indexOfFirst { it == "isrc" }
            dataRows = rows.drop(1)
        } else {
            uriIdx = 0
            titleIdx = 1
            artistIdx = 2
            albumIdx = 3
            durationIdx = 4
            isrcIdx = -1
            dataRows = rows
        }

        val tracks = dataRows.mapNotNull { cols ->
            val title = cols.getOrNull(titleIdx)?.trim().orEmpty()
            val uri = cols.getOrNull(uriIdx)?.trim().orEmpty()
            if (title.isBlank() && uri.isBlank()) return@mapNotNull null
            PortableTrackEntry(
                title = title.ifBlank { uri.substringAfterLast('/') },
                artist = cols.getOrNull(artistIdx)?.trim().orEmpty(),
                album = cols.getOrNull(albumIdx)?.trim().orEmpty(),
                uri = uri,
                durationMs = cols.getOrNull(durationIdx)?.trim()?.toLongOrNull() ?: 0L,
                isrc = cols.getOrNull(isrcIdx)?.trim().orEmpty(),
            )
        }

        return ExternalPlaylistBundle(
            name = playlistName.ifBlank { "Imported CSV Playlist" },
            sourceFormat = "CSV",
            tracks = tracks,
            createdAtMs = System.currentTimeMillis(),
        )
    }

    fun exportJsonBackup(
        playlists: List<ExternalPlaylistBundle>,
        settingsJson: String? = null,
    ): String {
        val envelope = PortableBackupEnvelope(
            schemaVersion = 1,
            exportedAtMs = System.currentTimeMillis(),
            playlists = playlists,
            settingsJson = settingsJson,
        )
        return json.encodeToString(envelope)
    }

    fun importJsonBackup(jsonText: String): Pair<List<ExternalPlaylistBundle>, String?> {
        val trimmed = jsonText.trim()
        require(trimmed.isNotBlank()) { "Backup JSON is empty" }
        runCatching {
            val env = json.decodeFromString<PortableBackupEnvelope>(trimmed)
            if (env.playlists.isNotEmpty() || env.settingsJson != null) {
                return env.playlists to env.settingsJson
            }
        }
        val single = json.decodeFromString<ExternalPlaylistBundle>(trimmed)
        return listOf(single) to single.settingsJson
    }

    fun exportM3u(bundle: ExternalPlaylistBundle): String {
        val sb = StringBuilder()
        sb.appendLine("#EXTM3U")
        if (bundle.name.isNotBlank()) {
            sb.appendLine("#PLAYLIST:${bundle.name}")
        }
        for (t in bundle.tracks) {
            val seconds = (t.durationMs / 1000L).coerceAtLeast(-1L)
            val label = if (t.artist.isNotBlank()) "${t.artist} - ${t.title}" else t.title
            sb.appendLine("#EXTINF:$seconds,$label")
            sb.appendLine(t.uri.ifBlank { "lyrune://search/${t.artist} - ${t.title}".trim() })
        }
        return sb.toString()
    }

    fun importM3u(
        m3uText: String,
        playlistName: String = "Imported M3U Playlist",
    ): ExternalPlaylistBundle {
        var resolvedName = playlistName
        var pendingTitle = ""
        var pendingArtist = ""
        var pendingDurationMs = 0L
        val tracks = mutableListOf<PortableTrackEntry>()

        for (rawLine in m3uText.removePrefix("\uFEFF").lines()) {
            val line = rawLine.trim()
            if (line.isBlank()) continue
            when {
                line.startsWith("#EXTM3U", ignoreCase = true) -> Unit
                line.startsWith("#PLAYLIST:", ignoreCase = true) -> {
                    val pName = line.substringAfter(':').trim()
                    if (pName.isNotBlank()) resolvedName = pName
                }
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    val after = line.substringAfter(':')
                    val secPart = after.substringBefore(',').trim().toLongOrNull() ?: 0L
                    pendingDurationMs = if (secPart > 0L) secPart * 1000L else 0L
                    val meta = after.substringAfter(',', "").trim()
                    if (meta.contains(" - ")) {
                        pendingArtist = meta.substringBefore(" - ").trim()
                        pendingTitle = meta.substringAfter(" - ").trim()
                    } else {
                        pendingArtist = ""
                        pendingTitle = meta
                    }
                }
                line.startsWith("#") -> Unit
                else -> {
                    val title = pendingTitle.ifBlank {
                        line.substringAfterLast('/').substringBeforeLast('.').ifBlank { line }
                    }
                    tracks.add(
                        PortableTrackEntry(
                            title = title,
                            artist = pendingArtist,
                            uri = line,
                            durationMs = pendingDurationMs,
                        ),
                    )
                    pendingTitle = ""
                    pendingArtist = ""
                    pendingDurationMs = 0L
                }
            }
        }

        return ExternalPlaylistBundle(
            name = resolvedName.ifBlank { "Imported M3U Playlist" },
            sourceFormat = "M3U",
            tracks = tracks,
            createdAtMs = System.currentTimeMillis(),
        )
    }

    fun encodeCShare(bundle: ExternalPlaylistBundle): String {
        val compact = CSharePayloadCompact(
            v = 1,
            n = bundle.name,
            d = bundle.description,
            ts = bundle.createdAtMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
            tr = bundle.tracks.map {
                CShareTrackCompact(
                    t = it.title,
                    a = it.artist,
                    al = it.album,
                    u = it.uri,
                    ms = it.durationMs,
                    i = it.isrc,
                )
            },
        )
        val rawBytes = json.encodeToString(compact).toByteArray(Charsets.UTF_8)
        val compressed = ByteArrayOutputStream().use { baos ->
            GZIPOutputStream(baos).use { gzip -> gzip.write(rawBytes) }
            baos.toByteArray()
        }
        val b64 = Base64.getUrlEncoder().withoutPadding().encodeToString(compressed)
        return "$CSHARE_PREFIX$b64"
    }

    fun decodeCShare(code: String): ExternalPlaylistBundle {
        val trimmed = code.trim()
        require(trimmed.startsWith(CSHARE_PREFIX, ignoreCase = false)) {
            "Invalid CShare code: expected prefix $CSHARE_PREFIX"
        }
        val payloadB64 = trimmed.removePrefix(CSHARE_PREFIX).trim()
        require(payloadB64.isNotBlank()) { "CShare payload is empty" }
        val compressed = Base64.getUrlDecoder().decode(payloadB64)
        val jsonStr = GZIPInputStream(ByteArrayInputStream(compressed)).bufferedReader(Charsets.UTF_8).use {
            it.readText()
        }
        val compact = json.decodeFromString<CSharePayloadCompact>(jsonStr)
        return ExternalPlaylistBundle(
            name = compact.n.ifBlank { "CShare Playlist" },
            description = compact.d,
            sourceFormat = "CSHARE",
            tracks = compact.tr.map {
                PortableTrackEntry(
                    title = it.t,
                    artist = it.a,
                    album = it.al,
                    uri = it.u,
                    durationMs = it.ms,
                    isrc = it.i,
                )
            },
            shareCode = trimmed,
            createdAtMs = compact.ts,
        )
    }

    fun exportPlaylist(
        bundle: ExternalPlaylistBundle,
        format: PlaylistPortabilityFormat,
        settingsJson: String? = null,
    ): String = when (format) {
        PlaylistPortabilityFormat.CSV -> exportCsv(bundle)
        PlaylistPortabilityFormat.JSON -> exportJsonBackup(listOf(bundle), settingsJson)
        PlaylistPortabilityFormat.M3U -> exportM3u(bundle)
        PlaylistPortabilityFormat.CSHARE -> encodeCShare(bundle)
    }

    fun importAuto(
        rawInput: String,
        playlistName: String = "Imported Playlist",
        formatHint: PlaylistPortabilityFormat? = null,
    ): ExternalPlaylistBundle {
        val trimmed = rawInput.trim()
        require(trimmed.isNotBlank()) { "Import content is empty" }
        val detected = formatHint ?: when {
            trimmed.startsWith(CSHARE_PREFIX) -> PlaylistPortabilityFormat.CSHARE
            trimmed.startsWith("{") || trimmed.startsWith("[") -> PlaylistPortabilityFormat.JSON
            trimmed.startsWith("#EXTM3U", ignoreCase = true) || trimmed.contains("#EXTINF:", ignoreCase = true) -> PlaylistPortabilityFormat.M3U
            else -> PlaylistPortabilityFormat.CSV
        }
        return when (detected) {
            PlaylistPortabilityFormat.CSHARE -> decodeCShare(trimmed)
            PlaylistPortabilityFormat.JSON -> {
                val (bundles, settings) = importJsonBackup(trimmed)
                val first = bundles.firstOrNull() ?: ExternalPlaylistBundle(name = playlistName, sourceFormat = "JSON")
                if (settings != null && first.settingsJson == null) first.copy(settingsJson = settings) else first
            }
            PlaylistPortabilityFormat.M3U -> importM3u(trimmed, playlistName)
            PlaylistPortabilityFormat.CSV -> importCsv(trimmed, playlistName)
        }
    }

    fun matchImportedTracksToLibrary(
        bundle: ExternalPlaylistBundle,
        libraryTracks: List<Track>,
    ): List<Track> {
        if (bundle.tracks.isEmpty() || libraryTracks.isEmpty()) return emptyList()
        val byUri = libraryTracks.associateBy { it.uri }
        val byNormalizedTitleArtist = libraryTracks.associateBy {
            "${it.title.trim().lowercase()}|${it.artist.trim().lowercase()}"
        }
        val byNormalizedTitle = libraryTracks.groupBy { it.title.trim().lowercase() }

        return bundle.tracks.mapNotNull { entry ->
            byUri[entry.uri]
                ?: byNormalizedTitleArtist["${entry.title.trim().lowercase()}|${entry.artist.trim().lowercase()}"]
                ?: byNormalizedTitle[entry.title.trim().lowercase()]?.firstOrNull()
        }.distinctBy { it.uri }
    }

    private fun loadLocked() {
        if (loaded) return
        loaded = true
        loadLockedSyncSafe()
    }

    private fun loadLockedSyncSafe() {
        if (!storageFile.isFile || storageFile.length() == 0L) {
            loaded = true
            return
        }
        runCatching {
            val content = storageFile.readText(Charsets.UTF_8)
            if (content.isNotBlank()) {
                val parsed = json.decodeFromString<PersistedStatsFile>(content)
                events.clear()
                events.addAll(parsed.events)
            }
        }
        loaded = true
    }

    private fun persistLocked() {
        val parent = storageFile.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val payload = PersistedStatsFile(schemaVersion = 1, events = events.toList())
        val encoded = json.encodeToString(payload)
        val tmpFile = File(storageFile.parentFile ?: File("."), "${storageFile.name}.tmp")
        tmpFile.writeText(encoded, Charsets.UTF_8)
        try {
            Files.move(
                tmpFile.toPath(),
                storageFile.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: Exception) {
            if (!tmpFile.renameTo(storageFile)) {
                tmpFile.copyTo(storageFile, overwrite = true)
                tmpFile.delete()
            }
        }
    }

    private fun inferMoodTag(track: Track): String {
        val hay = "${track.title} ${track.artist} ${track.album}".lowercase()
        for (card in moodGenreCards) {
            if (card.keywords.any { hay.contains(it) }) {
                return card.title
            }
        }
        return if (track.durationMs >= 260_000L) "Deep Focus" else "Flow Mix"
    }

    private fun inferDominantLibraryMood(tracks: List<Track>): String {
        if (tracks.isEmpty()) return "Open Discovery"
        val counts = tracks.map(::inferMoodTag).groupingBy { it }.eachCount()
        return counts.maxByOrNull { it.value }?.key ?: "Flow Mix"
    }

    private fun csvEscape(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (!needsQuotes) {
            value
        } else {
            "\"${value.replace("\"", "\"\"")}\""
        }
    }

    private fun parseCsvRows(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            when {
                inQuotes -> {
                    if (ch == '"') {
                        if (i + 1 < input.length && input[i + 1] == '"') {
                            cell.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        cell.append(ch)
                    }
                }
                ch == '"' -> inQuotes = true
                ch == ',' -> {
                    currentRow.add(cell.toString())
                    cell.setLength(0)
                }
                ch == '\r' -> Unit
                ch == '\n' -> {
                    currentRow.add(cell.toString())
                    cell.setLength(0)
                    if (currentRow.any { it.isNotBlank() }) {
                        rows.add(currentRow.toList())
                    }
                    currentRow.clear()
                }
                else -> cell.append(ch)
            }
            i++
        }
        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(cell.toString())
            if (currentRow.any { it.isNotBlank() }) {
                rows.add(currentRow.toList())
            }
        }
        return rows
    }

    companion object {
        const val CSHARE_PREFIX = "LYRUNE-PL1:"
        private const val MAX_STORED_EVENTS = 5_000
    }
}
