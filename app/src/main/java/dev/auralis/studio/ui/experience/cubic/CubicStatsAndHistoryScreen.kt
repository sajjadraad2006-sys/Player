package dev.auralis.studio.ui.experience.cubic

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import dev.auralis.studio.core.model.ListenerStage
import dev.auralis.studio.core.model.ListeningStatsSummary as CoreListeningStatsSummary
import dev.auralis.studio.core.model.RewindStorySlide as CoreRewindStorySlide
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.ui.experience.shared.DiscoveryFlowFocusCard
import dev.auralis.studio.ui.experience.shared.ListeningConsistencyRing
import dev.auralis.studio.ui.experience.shared.ListeningStatsSummary as SharedListeningStatsSummary
import dev.auralis.studio.ui.experience.shared.PersonalRecordsGrid
import dev.auralis.studio.ui.experience.shared.RewindStorySlide as SharedRewindStorySlide
import dev.auralis.studio.ui.experience.shared.WeeklyRhythmBarChart
import dev.auralis.studio.ui.experience.shared.WeeklyRhythmDay
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private enum class StatsPeriodFilter(val label: String, val multiplier: Float) {
    TODAY("Today", 0.25f),
    WEEK("7 Days", 1f),
    MONTH("30 Days", 2.5f),
    YEAR("1 Year", 6f),
    ALL_TIME("All Time", 1f),
}

fun CoreListeningStatsSummary.toSharedStatsSummary(): SharedListeningStatsSummary {
    val maxDay = weeklyRhythm.maxOrNull()?.coerceAtLeast(1) ?: 1
    val days = weeklyRhythmLabels.mapIndexed { idx, label ->
        val mins = weeklyRhythm.getOrElse(idx) { 0 }
        WeeklyRhythmDay(
            dayLabel = label,
            minutes = mins,
            isPeak = mins == maxDay && mins > 0,
        )
    }
    val totalHrs = totalListenMs / 3_600_000f
    val totalLabel = if (totalHrs >= 1f) {
        String.format(Locale.US, "%.1f hrs", totalHrs)
    } else {
        "${(totalListenMs / 60_000L)} min"
    }
    val topTrack = topTracks.firstOrNull()?.let { "${it.title} · ${it.playCount} plays" } ?: "No plays yet"
    val streakRecord = personalRecords.firstOrNull { it.id.contains("streak", true) }?.value ?: "${(consistencyScore / 8).coerceAtLeast(1)} Days"
    val peakRecord = personalRecords.firstOrNull { it.id.contains("peak", true) || it.title.contains("Hour", true) }?.value ?: "Evening Mix"

    val discoveryPct = when (listenerStage) {
        ListenerStage.DISCOVERY -> 0.84f
        ListenerStage.FLOW -> 0.62f
        ListenerStage.DEEP_FOCUS -> 0.48f
    }
    val flowPct = (consistencyScore / 100f).coerceIn(0.25f, 0.96f)
    val focusPct = when (listenerStage) {
        ListenerStage.DEEP_FOCUS -> 0.91f
        ListenerStage.FLOW -> 0.72f
        ListenerStage.DISCOVERY -> 0.44f
    }

    return SharedListeningStatsSummary(
        consistencyPercent = consistencyScore.coerceIn(0, 100),
        streakDays = (consistencyScore / 7).coerceAtLeast(1),
        weeklyDays = days,
        discoveryProgress = discoveryPct,
        flowProgress = flowPct,
        deepFocusProgress = focusPct,
        totalHoursLabel = totalLabel,
        topTrackLabel = topTrack,
        peakHourLabel = peakRecord,
        longestStreakLabel = streakRecord,
    )
}

fun List<CoreRewindStorySlide>.toSharedRewindSlides(
    stats: CoreListeningStatsSummary,
): List<SharedRewindStorySlide> {
    if (isEmpty()) {
        return SharedRewindStorySlide.sampleFromStats(stats.toSharedStatsSummary())
    }
    return map { slide ->
        val start = runCatching { Color(slide.accentHex.toColorInt()) }.getOrDefault(Color(0xFFFF8A00))
        val end = runCatching { Color(slide.backgroundHex.toColorInt()) }.getOrDefault(Color(0xFF16171D))
        SharedRewindStorySlide(
            eyebrow = slide.kind.name.replace('_', ' '),
            headline = slide.headline,
            metricValue = slide.primaryMetric,
            caption = if (slide.highlights.isNotEmpty()) {
                "${slide.secondaryText}\n${slide.highlights.joinToString(" · ")}"
            } else {
                slide.secondaryText
            },
            gradientStart = start,
            gradientEnd = end,
        )
    }
}

@Composable
fun CubicStatisticsScreen(
    stats: CoreListeningStatsSummary,
    tracks: List<Track>,
    onRefreshStats: () -> Unit,
    onOpenRewind: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCubicPalette.current
    var period by remember { mutableStateOf(StatsPeriodFilter.ALL_TIME) }
    val sharedStats = remember(stats) { stats.toSharedStatsSummary() }
    val byUri = remember(tracks) { tracks.associateBy { it.uri } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("Listening Insights", style = MaterialTheme.typography.headlineSmall, color = palette.text)
                    Text(
                        text = "${stats.totalPlays} plays · ${stats.uniqueArtists} artists · ${stats.uniqueTracks} tracks",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onRefreshStats) {
                        Icon(Icons.Rounded.Refresh, "Refresh Stats", tint = palette.accent)
                    }
                    Button(
                        onClick = onOpenRewind,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Rewind")
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatsPeriodFilter.entries.forEach { p ->
                    FilterChip(
                        selected = period == p,
                        onClick = { period = p },
                        label = { Text(p.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accent,
                            selectedLabelColor = palette.onAccent,
                            containerColor = palette.background2,
                            labelColor = palette.textSecondary,
                        ),
                    )
                }
            }
        }

        // Consistency Ring + Weekly Rhythm
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .cubicSectionCard(20.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    ListeningConsistencyRing(
                        percentage = sharedStats.consistencyPercent,
                        streakDays = sharedStats.streakDays,
                        accentColor = palette.accent,
                        trackColor = palette.background2,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Stage: ${stats.listenerStage.label}", style = MaterialTheme.typography.titleMedium, color = palette.accent)
                        Text(stats.listenerStage.description, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        Text("Period: ${period.label}", style = MaterialTheme.typography.labelMedium, color = palette.text)
                    }
                }
                WeeklyRhythmBarChart(
                    days = sharedStats.weeklyDays,
                    barColor = palette.background2,
                    highlightColor = palette.accent,
                )
            }
        }

        // Discovery / Flow / Deep Focus
        item {
            DiscoveryFlowFocusCard(
                discoveryProgress = sharedStats.discoveryProgress,
                flowProgress = sharedStats.flowProgress,
                deepFocusProgress = sharedStats.deepFocusProgress,
            )
        }

        // Personal Records 2x2 Grid
        item {
            PersonalRecordsGrid(stats = sharedStats)
        }

        // Top Tracks
        if (stats.topTracks.isNotEmpty()) {
            item {
                Text("Top Replayed Tracks", style = MaterialTheme.typography.titleLarge, color = palette.text)
            }
            items(stats.topTracks.take(10), key = { it.trackUri }) { item ->
                val resolvedTrack = byUri[item.trackUri]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .cubicSectionCard(16.dp)
                        .clickable {
                            if (resolvedTrack != null) {
                                onPlayTrack(resolvedTrack, listOf(resolvedTrack))
                            }
                        }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CubicThumbnail(item.artworkUri ?: resolvedTrack?.artworkUri, item.title, size = 48.dp, cornerRadius = 14.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${item.artist} · ${item.playCount} plays", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 1)
                    }
                    if (resolvedTrack != null) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = palette.accent)
                    }
                }
            }
        }
    }
}

@Composable
fun CubicHistoryScreen(
    historyUris: List<String>,
    tracks: List<Track>,
    stats: CoreListeningStatsSummary,
    onPlayTrack: (Track, List<Track>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCubicPalette.current
    val byUri = remember(tracks) { tracks.associateBy { it.uri } }
    val historyTracks = remember(historyUris, byUri) {
        historyUris.mapNotNull { byUri[it] }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.History, null, tint = palette.accent)
                Spacer(Modifier.width(8.dp))
                Text("Recent Playback History", style = MaterialTheme.typography.headlineSmall, color = palette.text)
            }
        }

        if (stats.recentEvents.isNotEmpty()) {
            items(stats.recentEvents.take(40), key = { "${it.trackUri}_${it.playedAtMs}" }) { ev ->
                val resolved = byUri[ev.trackUri]
                val dateText = remember(ev.playedAtMs) {
                    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(ev.playedAtMs))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .cubicSectionCard(16.dp)
                        .clickable {
                            if (resolved != null) onPlayTrack(resolved, historyTracks.ifEmpty { listOf(resolved) })
                        }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CubicThumbnail(ev.artworkUri ?: resolved?.artworkUri, ev.title, size = 48.dp, cornerRadius = 14.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ev.title, style = MaterialTheme.typography.titleSmall, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${ev.artist} · $dateText", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 1)
                    }
                    if (resolved != null) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = palette.accent)
                    }
                }
            }
        } else if (historyTracks.isNotEmpty()) {
            items(historyTracks, key = { it.uri }) { t ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .cubicSectionCard(16.dp)
                        .clickable { onPlayTrack(t, historyTracks) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CubicThumbnail(t.artworkUri, t.title, size = 48.dp, cornerRadius = 14.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(t.title, style = MaterialTheme.typography.titleSmall, color = palette.text, maxLines = 1)
                        Text(t.artist, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 1)
                    }
                    Icon(Icons.Rounded.PlayArrow, null, tint = palette.accent)
                }
            }
        } else {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .cubicSectionCard(18.dp)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No playback history yet. Start playing a track to record your timeline.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                    )
                }
            }
        }
    }
}
