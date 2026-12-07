package dev.auralis.studio.ui.experience.lastwave

import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.auralis.studio.core.model.ListenerStage
import dev.auralis.studio.core.model.ListeningEventRecord
import dev.auralis.studio.core.model.ListeningStatsSummary
import dev.auralis.studio.core.model.RewindStorySlide
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.ui.experience.shared.DiscoveryFlowFocusCard
import dev.auralis.studio.ui.experience.shared.ListeningConsistencyRing
import dev.auralis.studio.ui.experience.shared.PersonalRecordsGrid
import dev.auralis.studio.ui.experience.shared.RewindStoryDeckDialog
import dev.auralis.studio.ui.experience.shared.WeeklyRhythmBarChart
import dev.auralis.studio.ui.experience.shared.WeeklyRhythmDay
import dev.auralis.studio.ui.experience.shared.ListeningStatsSummary as SharedStatsSummary
import dev.auralis.studio.ui.experience.shared.RewindStorySlide as SharedRewindSlide
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private enum class StatsSortTab(val label: String) {
    RECENT("Recent"),
    TOP_TRACKS("Top Tracks"),
    TOP_ARTISTS("Top Artists"),
}

@Composable
fun LastWaveStatsScreen(
    stats: ListeningStatsSummary,
    rewindSlides: List<RewindStorySlide>,
    tracks: List<Track>,
    historyUris: List<String>,
    favorites: Set<String>,
    currentTrackUri: String?,
    onRefreshStats: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onTrackMore: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val tokens = LocalLastWaveTokens.current
    var showRewindDeck by remember { mutableStateOf(false) }
    var sortTab by remember { mutableStateOf(StatsSortTab.RECENT) }

    val trackByUri = remember(tracks) { tracks.associateBy { it.uri } }

    // Map core.model.ListeningStatsSummary -> shared.ListeningStatsSummary for shared components
    val sharedStats = remember(stats) {
        val maxVal = (stats.weeklyRhythm.maxOrNull() ?: 0).coerceAtLeast(1)
        val weeklyDays = stats.weeklyRhythmLabels.mapIndexed { idx, label ->
            val mins = stats.weeklyRhythm.getOrElse(idx) { 0 }
            WeeklyRhythmDay(dayLabel = label, minutes = mins, isPeak = mins == maxVal && mins > 0)
        }
        val (disc, flow, focus) = when (stats.listenerStage) {
            ListenerStage.DISCOVERY -> Triple(0.84f, 0.52f, 0.34f)
            ListenerStage.FLOW -> Triple(0.68f, 0.88f, 0.58f)
            ListenerStage.DEEP_FOCUS -> Triple(0.55f, 0.78f, 0.92f)
        }
        val hours = stats.totalListenMs / 3_600_000.0
        val totalHoursLabel = if (hours >= 1.0) {
            String.format(Locale.US, "%.1f hrs", hours)
        } else {
            "${(stats.totalListenMs / 60_000L).coerceAtLeast(0L)} mins"
        }
        val topTrackText = stats.topTracks.firstOrNull()?.let { "${it.title} · ${it.playCount} plays" }
            ?: "Start listening"
        val peakHour = stats.personalRecords.firstOrNull { it.id.contains("hour", true) || it.title.contains("Peak", true) }?.value
            ?: "Evening"
        val streakStr = stats.personalRecords.firstOrNull { it.id.contains("streak", true) || it.title.contains("Streak", true) }?.value
            ?: "${(stats.consistencyScore / 10).coerceAtLeast(1)} Days"

        SharedStatsSummary(
            consistencyPercent = stats.consistencyScore,
            streakDays = (stats.consistencyScore / 8).coerceAtLeast(1),
            weeklyDays = weeklyDays,
            discoveryProgress = disc,
            flowProgress = flow,
            deepFocusProgress = focus,
            totalHoursLabel = totalHoursLabel,
            topTrackLabel = topTrackText,
            peakHourLabel = peakHour,
            longestStreakLabel = streakStr,
        )
    }

    val sharedSlides = remember(rewindSlides, sharedStats) {
        if (rewindSlides.isNotEmpty()) {
            rewindSlides.map { s ->
                SharedRewindSlide(
                    eyebrow = s.kind.name.replace('_', ' '),
                    headline = s.headline,
                    metricValue = s.primaryMetric,
                    caption = s.secondaryText,
                    gradientStart = parseHexColor(s.accentHex, Color(0xFF4F46E5)),
                    gradientEnd = parseHexColor(s.backgroundHex, Color(0xFF0F172A)),
                )
            }
        } else {
            SharedRewindSlide.sampleFromStats(sharedStats)
        }
    }

    val groupedHistory = remember(stats.recentEvents, historyUris, trackByUri) {
        groupEventsByDay(stats.recentEvents, historyUris, trackByUri)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 180.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Expressive "Statistics" Header Row + Rewind Launcher
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Statistics",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        text = "${stats.listenerStage.label} Mode · ${stats.uniqueTracks} tracks · ${stats.uniqueArtists} artists",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onRefreshStats) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh Statistics", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Rewind Story Deck Launcher Banner
        item {
            Surface(
                onClick = { showRewindDeck = true },
                shape = LastWaveShapes.Hero,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), LastWaveShapes.Hero),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f),
                                ),
                            ),
                        )
                        .padding(18.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                Text("REWIND STORY DECK", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary, letterSpacing = 1.sp)
                            }
                            Text("Your Sonic Story", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                            Text("Tap to launch interactive ${sharedSlides.size}-card rewind deck.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.PlayArrow, null, tint = MaterialTheme.colorScheme.onPrimary)
                            }
                        }
                    }
                }
            }
        }

        // Listening Time & Total Plays Hero Cards
        item {
            val animFactor = remember { Animatable(0f) }
            LaunchedEffect(stats.totalListenMs, stats.totalPlays) {
                animFactor.snapTo(0f)
                animFactor.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
            }
            val displayMins = ((stats.totalListenMs / 60_000L) * animFactor.value).roundToInt()
            val displayPlays = (stats.totalPlays * animFactor.value).roundToInt()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatHeroCard(
                    icon = Icons.Rounded.Schedule,
                    label = "Listening Time",
                    value = if (displayMins >= 60) "${displayMins / 60}h ${displayMins % 60}m" else "${displayMins}m",
                    subtitle = "${stats.uniqueTracks} unique tracks",
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                StatHeroCard(
                    icon = Icons.Rounded.Headphones,
                    label = "Total Plays",
                    value = "$displayPlays",
                    subtitle = "${stats.uniqueArtists} artists heard",
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // ListeningConsistencyRing + Stage Summary Card
        item {
            Surface(
                shape = LastWaveShapes.Inner,
                color = tokens.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, tokens.borderSubtle, LastWaveShapes.Inner),
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    ListeningConsistencyRing(
                        percentage = sharedStats.consistencyPercent,
                        streakDays = sharedStats.streakDays,
                        size = 132.dp,
                        accentColor = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Consistency", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                        Text(stats.listenerStage.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text(
                            stats.listenerStage.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // DiscoveryFlowFocusCard
        item {
            DiscoveryFlowFocusCard(
                discoveryProgress = sharedStats.discoveryProgress,
                flowProgress = sharedStats.flowProgress,
                deepFocusProgress = sharedStats.deepFocusProgress,
            )
        }

        // WeeklyRhythmBarChart
        item {
            Surface(
                shape = LastWaveShapes.Inner,
                color = tokens.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, tokens.borderSubtle, LastWaveShapes.Inner),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Weekly Rhythm", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                        Text("Tap any day", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    WeeklyRhythmBarChart(
                        days = sharedStats.weeklyDays,
                        barColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        highlightColor = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        // PersonalRecordsGrid
        item {
            SectionHeaderRow(title = "Personal Records")
            Spacer(Modifier.height(10.dp))
            PersonalRecordsGrid(stats = sharedStats)
            if (stats.personalRecords.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(stats.personalRecords, key = { it.id }) { rec ->
                        Surface(
                            shape = LastWaveShapes.StatPill,
                            color = tokens.surfaceHigh,
                            modifier = Modifier.border(1.dp, tokens.borderSubtle, LastWaveShapes.StatPill),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Text(rec.title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(rec.value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                if (rec.subtitle.isNotBlank()) {
                                    Text(rec.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // History / Top Tracks / Top Artists Filter Pills
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatsSortTab.entries.forEach { tab ->
                    FilterChip(
                        selected = sortTab == tab,
                        onClick = { sortTab = tab },
                        label = { Text(tab.label) },
                    )
                }
            }
        }

        when (sortTab) {
            StatsSortTab.RECENT -> {
                if (groupedHistory.isEmpty()) {
                    item {
                        Surface(
                            shape = LastWaveShapes.Inner,
                            color = tokens.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("No playback history yet", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Play any local or online track to see chronological history here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                } else {
                    groupedHistory.forEach { (dateLabel, rows) ->
                        item(key = "hdr_$dateLabel") {
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        items(rows, key = { "${dateLabel}_${it.trackUri}_${it.playedAtMs}" }) { ev ->
                            val local = trackByUri[ev.trackUri] ?: Track(
                                id = ev.trackUri.hashCode().toLong(),
                                uri = ev.trackUri,
                                title = ev.title,
                                artist = ev.artist,
                                album = ev.album,
                                durationMs = ev.durationMs,
                                customArtworkUri = ev.artworkUri,
                            )
                            LastWaveTrackRow(
                                track = local,
                                isPlayingCurrent = local.uri == currentTrackUri,
                                isLiked = local.uri in favorites,
                                onClick = { onPlayTrack(local, listOf(local)) },
                                onMoreClick = { onTrackMore(local) },
                            )
                        }
                    }
                }
            }

            StatsSortTab.TOP_TRACKS -> {
                items(stats.topTracks.take(25), key = { it.trackUri }) { stat ->
                    val local = trackByUri[stat.trackUri] ?: Track(
                        id = stat.trackUri.hashCode().toLong(),
                        uri = stat.trackUri,
                        title = stat.title,
                        artist = stat.artist,
                        album = stat.album,
                        customArtworkUri = stat.artworkUri,
                    )
                    LastWaveTrackRow(
                        track = local,
                        isPlayingCurrent = local.uri == currentTrackUri,
                        isLiked = local.uri in favorites,
                        trailingBadge = "${stat.playCount} plays",
                        onClick = { onPlayTrack(local, listOf(local)) },
                        onMoreClick = { onTrackMore(local) },
                    )
                }
            }

            StatsSortTab.TOP_ARTISTS -> {
                items(stats.topArtists.take(20), key = { it.artist }) { artistStat ->
                    Surface(
                        shape = LastWaveShapes.TrackRow,
                        color = tokens.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.5.dp, tokens.borderSubtle, LastWaveShapes.TrackRow),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            TrackArtwork(artistStat.artworkUri, modifier = Modifier.size(48.dp), shape = CircleShape)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(artistStat.artist.ifBlank { "Unknown Artist" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${artistStat.playCount} plays · ${artistStat.trackCount} tracks · ${formatDuration(artistStat.totalListenMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(Icons.Rounded.Person, null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }

    if (showRewindDeck) {
        RewindStoryDeckDialog(
            slides = sharedSlides,
            onDismiss = { showRewindDeck = false },
            onShareSummary = { slide ->
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "LastWave Rewind · ${slide.headline}: ${slide.metricValue} — ${slide.caption}",
                    )
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share LastWave Rewind"))
            },
        )
    }
}

@Composable
private fun StatHeroCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalLastWaveTokens.current
    Surface(
        shape = LastWaveShapes.Inner,
        color = tokens.surfaceContainer,
        modifier = modifier.border(1.dp, accent.copy(alpha = 0.25f), LastWaveShapes.Inner),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = accent)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun groupEventsByDay(
    events: List<ListeningEventRecord>,
    historyUris: List<String>,
    trackByUri: Map<String, Track>,
): List<Pair<String, List<ListeningEventRecord>>> {
    val source = if (events.isNotEmpty()) {
        events.sortedByDescending { it.playedAtMs }.take(40)
    } else {
        historyUris.mapIndexedNotNull { idx, uri ->
            val t = trackByUri[uri] ?: return@mapIndexedNotNull null
            ListeningEventRecord(
                trackUri = uri,
                title = t.title,
                artist = t.artist,
                album = t.album,
                artworkUri = t.artworkUri,
                playedAtMs = System.currentTimeMillis() - idx * 60_000L,
                durationMs = t.durationMs,
            )
        }
    }
    if (source.isEmpty()) return emptyList()

    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val yesterday = today.minusDays(1)
    val fmt = DateTimeFormatter.ofPattern("MMM d", Locale.US)

    return source.groupBy { ev ->
        val date = Instant.ofEpochMilli(ev.playedAtMs).atZone(zone).toLocalDate()
        when (date) {
            today -> "Today"
            yesterday -> "Yesterday"
            else -> date.format(fmt)
        }
    }.entries.map { it.key to it.value }
}
