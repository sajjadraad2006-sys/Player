package dev.auralis.studio.ui.experience.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Games
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.ImportExport
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Immutable
data class StudioFeatureTile(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accentColor: Color,
    val badge: String? = null,
    val onClick: (() -> Unit)?,
)

@Composable
fun UnifiedFeaturesHubDialog(
    onOpenDualDeck: (() -> Unit)? = null,
    onOpenEqualizerAnd8D: (() -> Unit)? = null,
    onOpenSignalPath: (() -> Unit)? = null,
    onOpenStatsAndRewind: (() -> Unit)? = null,
    onOpenSmartPlaylists: (() -> Unit)? = null,
    onOpenPlaylistPortability: (() -> Unit)? = null,
    onOpenLyricsEditorAndShare: (() -> Unit)? = null,
    onOpenSnakeMiniGame: (() -> Unit)? = null,
    onOpenRescueDiagnostics: (() -> Unit)? = null,
    onOpenCustomization: (() -> Unit)? = null,
    activeExperienceTitle: String? = null,
    eightDActive: Boolean = false,
    deckBPlaying: Boolean = false,
    onDismiss: () -> Unit,
) {
    val tiles = listOf(
        StudioFeatureTile(
            id = "dual_deck",
            title = "Dual-Deck DJ Mix",
            subtitle = "Play 2 songs simultaneously with crossfader",
            icon = Icons.Rounded.Equalizer,
            accentColor = Color(0xFFEC4899),
            badge = if (deckBPlaying) "LIVE" else null,
            onClick = onOpenDualDeck,
        ),
        StudioFeatureTile(
            id = "eq_8d",
            title = "8D Spatial & Equalizer",
            subtitle = "Binaural 8D studio, 10-band EQ & tone pad",
            icon = Icons.Rounded.Headphones,
            accentColor = Color(0xFF38BDF8),
            badge = if (eightDActive) "8D ON" else null,
            onClick = onOpenEqualizerAnd8D,
        ),
        StudioFeatureTile(
            id = "signal_path",
            title = "Live Audio Signal Path",
            subtitle = "Inspect decoder, DSP chain & bit-depth",
            icon = Icons.Rounded.Sensors,
            accentColor = Color(0xFF34D399),
            onClick = onOpenSignalPath,
        ),
        StudioFeatureTile(
            id = "stats_rewind",
            title = "Stats & Rewind Stories",
            subtitle = "Listening consistency, top artists & cards",
            icon = Icons.Rounded.BarChart,
            accentColor = Color(0xFFF59E0B),
            onClick = onOpenStatsAndRewind,
        ),
        StudioFeatureTile(
            id = "smart_playlists",
            title = "Smart Playlist Generator",
            subtitle = "Auto-curated mixes from your library",
            icon = Icons.Rounded.AutoAwesome,
            accentColor = Color(0xFFA78BFA),
            onClick = onOpenSmartPlaylists,
        ),
        StudioFeatureTile(
            id = "portability",
            title = "Playlist Import / Export",
            subtitle = "CSV, M3U, JSON & CShare bundles",
            icon = Icons.Rounded.ImportExport,
            accentColor = Color(0xFF22D3EE),
            onClick = onOpenPlaylistPortability,
        ),
        StudioFeatureTile(
            id = "lyrics_editor",
            title = "Lyrics Editor & Share Card",
            subtitle = "Sync timestamps and design lyric cards",
            icon = Icons.Rounded.EditNote,
            accentColor = Color(0xFFFB7185),
            onClick = onOpenLyricsEditorAndShare,
        ),
        StudioFeatureTile(
            id = "snake_game",
            title = "Snake Mini-Game",
            subtitle = "Play neon arcade while listening",
            icon = Icons.Rounded.Games,
            accentColor = Color(0xFF4ADE80),
            onClick = onOpenSnakeMiniGame,
        ),
        StudioFeatureTile(
            id = "diagnostics",
            title = "Rescue Diagnostics",
            subtitle = "Inspect audio health & playback logs",
            icon = Icons.Rounded.BugReport,
            accentColor = Color(0xFFF97316),
            onClick = onOpenRescueDiagnostics,
        ),
        StudioFeatureTile(
            id = "customize",
            title = "Customize UI & Player",
            subtitle = "UI shell, player shape, lyrics & colors",
            icon = Icons.Rounded.Palette,
            accentColor = Color(0xFF60A5FA),
            badge = activeExperienceTitle,
            onClick = onOpenCustomization,
        ),
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 780.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.secondary,
                                    ),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.DashboardCustomize,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "All Studio Features",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "1-tap access across every UI experience",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                Spacer(Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    tiles.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            pair.forEach { tile ->
                                FeatureHubTileCard(
                                    tile = tile,
                                    onDismissAndRun = {
                                        onDismiss()
                                        tile.onClick?.invoke()
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureHubTileCard(
    tile: StudioFeatureTile,
    onDismissAndRun: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val enabled = tile.onClick != null
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (enabled) 1f else 0.5f),
        modifier = modifier
            .border(
                width = 1.dp,
                color = tile.accentColor.copy(alpha = if (enabled) 0.35f else 0.15f),
                shape = RoundedCornerShape(20.dp),
            )
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = enabled, onClick = onDismissAndRun),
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
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tile.accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = tile.icon,
                        contentDescription = null,
                        tint = tile.accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
                if (!tile.badge.isNullOrBlank()) {
                    Surface(
                        shape = CircleShape,
                        color = tile.accentColor.copy(alpha = 0.18f),
                    ) {
                        Text(
                            text = tile.badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = tile.accentColor,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
            Text(
                text = tile.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = tile.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
