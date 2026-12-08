package dev.auralis.studio.ui.experience.bitchord

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.auralis.studio.core.model.ListeningStatsSummary
import dev.auralis.studio.core.model.MoodGenreCard
import dev.auralis.studio.core.model.SmartPlaylistPreset
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.online.CanonicalRecording

@Composable
fun BitChordExploreScreen(
    moodCards: List<MoodGenreCard>,
    smartPlaylists: List<SmartPlaylistPreset>,
    tracks: List<Track>,
    onlineRecommendations: List<CanonicalRecording>,
    isLoadingRecommendations: Boolean = false,
    statsSummary: ListeningStatsSummary,
    listState: LazyListState = rememberLazyListState(),
    bottomPadding: Dp = 150.dp,
    onSelectMoodCard: (MoodGenreCard) -> Unit,
    onPlaySmartPlaylist: (SmartPlaylistPreset) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onPlayOnlineTrack: (CanonicalRecording) -> Unit,
    onRefreshOnlineRecommendations: () -> Unit = {},
) {
    val colors = LocalBitChordColors.current
    val newReleases = remember(tracks) {
        tracks.sortedByDescending { it.dateAddedSeconds }.take(12)
    }
    val moodRows = remember(moodCards) { moodCards.chunked(2) }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(top = 104.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // Moods & Genres 2-column duotone 18.dp cards with 0.28f left stripe
        item(key = "explore_moods_header") {
            BitChordSectionHeader(
                title = "Moods & Genres",
                actionLabel = "${moodCards.size} stations",
            )
        }

        items(moodRows.size, key = { idx -> "mood_row_$idx" }) { rowIdx ->
            val pair = moodRows[rowIdx]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BitChordDimens.PageGutter),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                pair.forEachIndexed { colIdx, card ->
                    val fallbackStripe = BitChordPaletteTokens.MoodStripeFallbackColors[
                        (rowIdx * 2 + colIdx) % BitChordPaletteTokens.MoodStripeFallbackColors.size
                    ]
                    DuotoneMoodGenreCard(
                        card = card,
                        fallbackColor = fallbackStripe,
                        onClick = { onSelectMoodCard(card) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        // Smart Mix Radio Stations
        if (smartPlaylists.isNotEmpty()) {
            item(key = "explore_smart_stations") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BitChordSectionHeader(title = "Smart Radio")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = BitChordDimens.PageGutter),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(smartPlaylists, key = { it.id }) { preset ->
                            val accent = parseHexColorSafe(preset.accentHex)
                            Surface(
                                onClick = { onPlaySmartPlaylist(preset) },
                                shape = BitChordShapes.MoodCard,
                                color = colors.surfaceVariant,
                                border = colors.rimBorder,
                                modifier = Modifier.width(176.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(accent.copy(alpha = 0.22f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Radio,
                                                contentDescription = null,
                                                tint = accent,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        Text(
                                            text = "${preset.trackCount} tracks",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = preset.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = preset.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Charts (Top Tracks from Stats + Online Recommendations)
        val hasCharts = statsSummary.topTracks.isNotEmpty() || onlineRecommendations.isNotEmpty() || isLoadingRecommendations
        if (hasCharts) {
            item(key = "explore_charts") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BitChordSectionHeader(
                        title = "Charts & Online Picks",
                        actionLabel = if (isLoadingRecommendations) "Loading..." else "Refresh",
                        onAction = onRefreshOnlineRecommendations,
                    )
                    Surface(
                        shape = BitChordShapes.SettingsGroup,
                        color = colors.surface,
                        border = colors.rimBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = BitChordDimens.PageGutter),
                    ) {
                        Column {
                            if (isLoadingRecommendations && onlineRecommendations.isEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    CircularProgressIndicator(
                                        color = colors.accentRed,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Fetching trending online picks...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.onSurfaceVariant,
                                    )
                                }
                            } else if (onlineRecommendations.isNotEmpty()) {
                                val topRecs = remember(onlineRecommendations) {
                                    onlineRecommendations.distinctBy { it.uiKey }.take(8)
                                }
                                topRecs.forEachIndexed { idx, rec ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onPlayOnlineTrack(rec) }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (idx < 3) colors.accentRed else colors.onSurfaceVariant,
                                            modifier = Modifier.width(26.dp),
                                        )
                                        BitChordArtworkImage(
                                            artworkUri = rec.artworkUrl.takeIf { it.isNotBlank() },
                                            contentDescription = rec.title,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.size(46.dp),
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = rec.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.onBackground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = rec.artist,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                                            contentDescription = null,
                                            tint = colors.accentRed,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    if (idx < topRecs.lastIndex) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 52.dp, end = 14.dp)
                                                .height(0.5.dp)
                                                .background(colors.divider),
                                        )
                                    }
                                }
                            } else {
                                val trackMap = remember(tracks) { tracks.associateBy { it.uri } }
                                statsSummary.topTracks.take(6).forEachIndexed { idx, stat ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                trackMap[stat.trackUri]?.let { t ->
                                                    onPlayTrack(t, tracks)
                                                }
                                            }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (idx < 3) colors.accentRed else colors.onSurfaceVariant,
                                            modifier = Modifier.width(26.dp),
                                        )
                                        BitChordArtworkImage(
                                            artworkUri = stat.artworkUri,
                                            contentDescription = stat.title,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.size(46.dp),
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stat.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.onBackground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${stat.artist} · ${stat.playCount} plays",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (idx < 5 && idx < statsSummary.topTracks.take(6).lastIndex) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 52.dp, end = 14.dp)
                                                .height(0.5.dp)
                                                .background(colors.divider),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // New Releases shelf
        if (newReleases.isNotEmpty()) {
            item(key = "explore_new_releases") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BitChordSectionHeader(title = "New Releases")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = BitChordDimens.PageGutter),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(newReleases, key = { it.uri }) { track ->
                            Column(
                                modifier = Modifier
                                    .width(BitChordDimens.ShelfCardWidth)
                                    .clickable { onPlayTrack(track, newReleases) },
                            ) {
                                Box(modifier = Modifier.size(BitChordDimens.ShelfCardWidth)) {
                                    BitChordArtworkImage(
                                        artworkUri = track.artworkUri,
                                        contentDescription = track.title,
                                        shape = BitChordShapes.Sleeve,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .border(0.5.dp, colors.outline, BitChordShapes.Sleeve),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(8.dp)
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.65f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Play",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = track.artist.ifBlank { "Single" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * BitChord signature 18.dp duotone mood/genre card with 0.28f colored left stripe.
 */
@Composable
private fun DuotoneMoodGenreCard(
    card: MoodGenreCard,
    fallbackColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalBitChordColors.current
    val stripeColor = parseHexColorSafe(card.accentHex, fallbackColor)
    val secondaryColor = parseHexColorSafe(card.secondaryHex, colors.surfaceVariant)

    Surface(
        onClick = onClick,
        shape = BitChordShapes.MoodCard,
        color = colors.surfaceVariant,
        border = colors.rimBorder,
        modifier = modifier.aspectRatio(1.72f),
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            // 0.28f colored left stripe
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.28f)
                    .fillMaxHeight()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                stripeColor,
                                stripeColor.copy(alpha = 0.80f),
                            ),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier.size(20.dp),
                )
            }

            // Right duotone surface
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                if (colors.isDark) secondaryColor.copy(alpha = 0.55f) else colors.surfaceVariant,
                                colors.surface,
                            ),
                        ),
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Column(
                    modifier = Modifier.align(Alignment.CenterStart),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = card.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = card.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
