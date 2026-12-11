package dev.auralis.studio.ui.experience.cubic

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.ImportExport
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.core.graphics.toColorInt
import dev.auralis.studio.core.database.PlaylistEntity
import dev.auralis.studio.core.model.ListeningStatsSummary
import dev.auralis.studio.core.model.MoodGenreCard
import dev.auralis.studio.core.model.PlaylistPortabilityFormat
import dev.auralis.studio.core.model.SmartPlaylistPreset
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.online.CanonicalRecording
import dev.auralis.studio.ui.experience.shared.AnimatedShaderBackground
import dev.auralis.studio.ui.experience.shared.BackdropShaderStyle
import kotlinx.coroutines.launch
import java.util.Calendar

private enum class QuickPicksMode(val label: String) {
    MOST_PLAYED("Most Played"),
    LAST_PLAYED("Last Played"),
    CASUAL("Casual"),
}

@Composable
fun CubicHomeQuickPicksScreen(
    displayName: String,
    tracks: List<Track>,
    favorites: Set<String>,
    historyUris: List<String>,
    playlists: List<PlaylistEntity>,
    listeningStats: ListeningStatsSummary,
    smartPlaylists: List<SmartPlaylistPreset>,
    moodGenreCards: List<MoodGenreCard>,
    offlineRecommendations: List<Track>,
    onlineRecommendations: List<CanonicalRecording>,
    isLoadingRecommendations: Boolean = false,
    currentTrack: Track?,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onPlayOnlineTrack: (CanonicalRecording) -> Unit,
    onRefreshOnlineRecommendations: () -> Unit = {},
    onToggleFavorite: (String) -> Unit,
    onPlaySmartPlaylist: (SmartPlaylistPreset, Boolean) -> Unit,
    onSelectMoodCard: (MoodGenreCard) -> Unit,
    onOpenRewind: () -> Unit,
    onOpenSongFinder: () -> Unit,
    onOpenExportifyTab: () -> Unit,
    onExportPlaylist: suspend (Long, PlaylistPortabilityFormat) -> String,
    onImportPlaylist: suspend (String, String?, PlaylistPortabilityFormat?) -> Result<*>,
    modifier: Modifier = Modifier,
    isPodcastMode: Boolean = false,
    onSelectPodcastMode: (Boolean) -> Unit = {},
    podcastContent: (@Composable () -> Unit)? = null,
    discoveryContent: (@Composable () -> Unit)? = null,
) {
    val palette = LocalCubicPalette.current
    var picksMode by remember { mutableStateOf(QuickPicksMode.MOST_PLAYED) }

    val quickPickTracks = remember(picksMode, tracks, historyUris, listeningStats, offlineRecommendations) {
        val byUri = tracks.associateBy { it.uri }
        when (picksMode) {
            QuickPicksMode.MOST_PLAYED -> {
                val top = listeningStats.topTracks.mapNotNull { byUri[it.trackUri] }
                (top + offlineRecommendations + tracks).distinctBy { it.uri }.take(18)
            }
            QuickPicksMode.LAST_PLAYED -> {
                val recent = historyUris.mapNotNull { byUri[it] }
                (recent + tracks.sortedByDescending { it.dateAddedSeconds }).distinctBy { it.uri }.take(18)
            }
            QuickPicksMode.CASUAL -> {
                (offlineRecommendations + tracks.shuffled()).distinctBy { it.uri }.take(18)
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        if (podcastContent != null) {
            item(key = "cubic_mode_switcher") {
                dev.auralis.studio.ui.experience.shared.StudioModeSwitcherBar(
                    isPodcastMode = isPodcastMode,
                    onSelectPodcastMode = onSelectPodcastMode,
                    accentColor = palette.accent,
                    containerColor = palette.background2.copy(alpha = 0.72f),
                    contentColor = palette.text,
                )
            }
        }

        if (isPodcastMode && podcastContent != null) {
            item(key = "cubic_podcasts_hub") {
                podcastContent()
            }
        } else {
        // 1. Personalized Greeting & Time/Mood Welcome Banner
        item {
            CubicWelcomeBanner(
                displayName = displayName,
                listeningStats = listeningStats,
                onOpenSongFinder = onOpenSongFinder,
            )
        }

        // 2. Animated Shader Cubic Rewind Banner
        item {
            CubicRewindBannerCard(
                totalMinutes = (listeningStats.totalListenMs / 60_000L).toInt(),
                topArtist = listeningStats.topArtists.firstOrNull()?.artist ?: "Your Soundtrack",
                artworkUri = currentTrack?.artworkUri ?: tracks.firstOrNull()?.artworkUri,
                onClick = onOpenRewind,
            )
        }

        // 3. Quick Picks 3-row Horizontal Grid
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .cubicSectionCard(20.dp)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("Quick Picks", style = MaterialTheme.typography.titleLarge, color = palette.text)
                        Text(
                            text = "${quickPickTracks.size} ready to spin",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onOpenSongFinder,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Icon(Icons.Rounded.Mic, null, modifier = Modifier.size(16.dp), tint = palette.accent)
                            Spacer(Modifier.width(4.dp))
                            Text("Find", style = MaterialTheme.typography.labelMedium, color = palette.accent)
                        }
                        Button(
                            onClick = {
                                if (quickPickTracks.isNotEmpty()) {
                                    onPlayTrack(quickPickTracks.first(), quickPickTracks)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Play All", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Selector chips: Most Played / Last Played / Casual
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickPicksMode.entries.forEach { mode ->
                        val selected = mode == picksMode
                        FilterChip(
                            selected = selected,
                            onClick = { picksMode = mode },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accent,
                                selectedLabelColor = palette.onAccent,
                                containerColor = palette.background2,
                                labelColor = palette.textSecondary,
                            ),
                        )
                    }
                }

                if (quickPickTracks.isEmpty()) {
                    Text(
                        text = "Play tracks or search online to populate Quick Picks.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    LazyHorizontalGrid(
                        rows = GridCells.Fixed(3),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(quickPickTracks, key = { it.uri }) { track ->
                            val isActive = currentTrack?.uri == track.uri
                            val isFav = track.uri in favorites
                            Row(
                                modifier = Modifier
                                    .width(250.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isActive) palette.accent.copy(alpha = 0.16f)
                                        else palette.background2.copy(alpha = 0.55f),
                                    )
                                    .clickable { onPlayTrack(track, quickPickTracks) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CubicThumbnail(
                                    artworkUri = track.artworkUri,
                                    contentDescription = track.title,
                                    size = 48.dp,
                                    cornerRadius = 12.dp,
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title.ifBlank { "Untitled" },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isActive) palette.accent else palette.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = track.artist.ifBlank { "Unknown Artist" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = { onToggleFavorite(track.uri) },
                                    modifier = Modifier.size(30.dp),
                                ) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = "Favorite",
                                        tint = if (isFav) palette.accent else palette.textSecondary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Online Quick Picks / Recommended For You (3-row horizontal shelf & featured row)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .cubicSectionCard(20.dp)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Online Quick Picks", style = MaterialTheme.typography.titleLarge, color = palette.text)
                        Text(
                            text = if (isLoadingRecommendations) {
                                "Refreshing personalized online picks..."
                            } else {
                                "Recommended For You · ${onlineRecommendations.size} tracks"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (isLoadingRecommendations) {
                            CircularProgressIndicator(
                                color = palette.accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        OutlinedButton(
                            onClick = onRefreshOnlineRecommendations,
                            enabled = !isLoadingRecommendations,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp), tint = palette.accent)
                            Spacer(Modifier.width(4.dp))
                            Text("Refresh", style = MaterialTheme.typography.labelMedium, color = palette.accent)
                        }
                    }
                }

                if (onlineRecommendations.isEmpty()) {
                    if (!isLoadingRecommendations) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Tap Refresh to load online recommendations.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = onRefreshOnlineRecommendations,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.accent,
                                    contentColor = palette.onAccent,
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text("Load", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    LazyHorizontalGrid(
                        rows = GridCells.Fixed(3),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(
                            items = onlineRecommendations.take(24),
                            key = { idx, rec -> "${rec.recordingIdentity}_$idx" },
                        ) { _, rec ->
                            Row(
                                modifier = Modifier
                                    .width(256.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.background2.copy(alpha = 0.55f))
                                    .clickable { onPlayOnlineTrack(rec) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CubicThumbnail(
                                    artworkUri = rec.artworkUrl,
                                    contentDescription = rec.title,
                                    size = 48.dp,
                                    cornerRadius = 12.dp,
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rec.title.ifBlank { "Untitled" },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = rec.artist.ifBlank { "Online Pick" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Play Online Pick",
                                    tint = palette.accent,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    Text(
                        text = "Radio & Fresh Picks",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textSecondary,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        itemsIndexed(
                            items = onlineRecommendations.take(12),
                            key = { idx, rec -> "card_${rec.recordingIdentity}_$idx" },
                        ) { _, rec ->
                            Column(
                                modifier = Modifier
                                    .width(136.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.background2.copy(alpha = 0.45f))
                                    .clickable { onPlayOnlineTrack(rec) }
                                    .padding(10.dp),
                            ) {
                                CubicThumbnail(
                                    artworkUri = rec.artworkUrl,
                                    contentDescription = rec.title,
                                    size = 116.dp,
                                    cornerRadius = 14.dp,
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = rec.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = rec.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Smart Playlists Carousel
        if (smartPlaylists.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Smart Playlists", style = MaterialTheme.typography.titleLarge, color = palette.text)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(smartPlaylists, key = { it.id }) { preset ->
                            val accent = parseHexColorOr(preset.accentHex, palette.accent)
                            Column(
                                modifier = Modifier
                                    .width(205.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(accent.copy(alpha = 0.28f), palette.background1),
                                        ),
                                    )
                                    .border(0.8.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                                    .clickable { onPlaySmartPlaylist(preset, false) }
                                    .padding(14.dp),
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
                                        Icon(Icons.Rounded.GraphicEq, null, tint = accent, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { onPlaySmartPlaylist(preset, true) },
                                        modifier = Modifier.size(30.dp),
                                    ) {
                                        Icon(Icons.Rounded.Shuffle, "Shuffle", tint = palette.text, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Text(preset.title, style = MaterialTheme.typography.titleMedium, color = palette.text, maxLines = 1)
                                Text(preset.subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 2)
                                Text(
                                    text = "${preset.trackCount} tracks",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. Moods & Genres Grid
        if (moodGenreCards.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Moods & Genres", style = MaterialTheme.typography.titleLarge, color = palette.text)
                    val rows = moodGenreCards.chunked(2)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        rows.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                pair.forEach { card ->
                                    val c1 = parseHexColorOr(card.accentHex, palette.accent)
                                    val c2 = parseHexColorOr(card.secondaryHex, palette.background2)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(82.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(Brush.linearGradient(listOf(c1, c2)))
                                            .clickable { onSelectMoodCard(card) }
                                            .padding(12.dp),
                                    ) {
                                        Column(
                                            modifier = Modifier.align(Alignment.BottomStart),
                                        ) {
                                            Text(
                                                text = card.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                            )
                                            Text(
                                                text = card.subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.85f),
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // 7. Exportify / CShare Playlist Bridge Panel
        item {
            CubicExportifyPanel(
                playlists = playlists,
                onExportPlaylist = onExportPlaylist,
                onImportPlaylist = onImportPlaylist,
                onOpenFullBridge = onOpenExportifyTab,
            )
        }

        if (discoveryContent != null) {
            item(key = "cubic_discovery_section") {
                discoveryContent()
            }
        }
        }
    }
}

@Composable
private fun CubicWelcomeBanner(
    displayName: String,
    listeningStats: ListeningStatsSummary,
    onOpenSongFinder: () -> Unit,
) {
    val palette = LocalCubicPalette.current
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greeting = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Late night session"
    }
    val moodSubtitle = when (hour) {
        in 5..11 -> "Fresh energy · ${listeningStats.listenerStage.label} mode"
        in 12..16 -> "Steady rhythm · ${listeningStats.totalPlays} plays logged"
        in 17..21 -> "Golden hour acoustic & flow vibes"
        else -> "Midnight chill & ambient cuts"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .cubicSectionCard(20.dp)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(palette.accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.WbSunny, null, tint = palette.accent, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "$greeting, ${displayName.ifBlank { "Listener" }}",
                style = MaterialTheme.typography.headlineSmall,
                color = palette.text,
            )
            Text(
                text = moodSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(palette.accent.copy(alpha = 0.18f))
                .clickable(onClick = onOpenSongFinder)
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Mic, null, tint = palette.accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Song ID", style = MaterialTheme.typography.labelMedium, color = palette.accent)
            }
        }
    }
}

@Composable
private fun CubicRewindBannerCard(
    totalMinutes: Int,
    topArtist: String,
    artworkUri: String?,
    onClick: () -> Unit,
) {
    val palette = LocalCubicPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(126.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
    ) {
        AnimatedShaderBackground(
            style = BackdropShaderStyle.GoldenMagma,
            artworkUri = artworkUri,
            isPlaying = true,
            scrimAlpha = 0.36f,
            modifier = Modifier.matchParentSize(),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.18f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "CUBIC REWIND",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.2.sp,
                    )
                }
                Text(
                    text = "Tap to open story →",
                    color = Color.White.copy(alpha = 0.88f),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Column {
                Text(
                    text = "Your Soundtrack Story",
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    text = "${totalMinutes} min listened · Top artist: $topArtist",
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun CubicExportifyPanel(
    playlists: List<PlaylistEntity>,
    onExportPlaylist: suspend (Long, PlaylistPortabilityFormat) -> String,
    onImportPlaylist: suspend (String, String?, PlaylistPortabilityFormat?) -> Result<*>,
    onOpenFullBridge: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCubicPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedPlaylist by remember(playlists) { mutableStateOf(playlists.firstOrNull()) }
    var importText by remember { mutableStateOf("") }
    var importName by remember { mutableStateOf("") }
    var exportedPreview by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { content ->
                if (!content.isNullOrBlank()) {
                    importText = content
                    statusMessage = "Loaded file (${content.length} chars) — tap Import to merge."
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .cubicSectionCard(20.dp)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ImportExport, null, tint = palette.accent)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Exportify & CShare", style = MaterialTheme.typography.titleLarge, color = palette.text)
                    Text(
                        text = "CSV, JSON, M3U & CShare playlist bridge",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                }
            }
            if (onOpenFullBridge != null) {
                Text(
                    text = "Open Tab",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accent,
                    modifier = Modifier.clickable(onClick = onOpenFullBridge),
                )
            }
        }

        if (playlists.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                playlists.forEach { pl ->
                    FilterChip(
                        selected = selectedPlaylist?.id == pl.id,
                        onClick = { selectedPlaylist = pl },
                        label = { Text(pl.name, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accent,
                            selectedLabelColor = palette.onAccent,
                            containerColor = palette.background2,
                            labelColor = palette.textSecondary,
                        ),
                    )
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PlaylistPortabilityFormat.entries.forEach { fmt ->
                    OutlinedButton(
                        onClick = {
                            val target = selectedPlaylist ?: return@OutlinedButton
                            scope.launch {
                                val result = onExportPlaylist(target.id, fmt)
                                exportedPreview = result
                                copyToClipboard(context, "Cubic Playlist (${fmt.name})", result)
                                statusMessage = "Exported '${target.name}' as ${fmt.name} & copied!"
                            }
                        },
                    ) {
                        Icon(
                            imageVector = if (fmt == PlaylistPortabilityFormat.CSHARE) Icons.Rounded.QrCode2 else Icons.Rounded.Share,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Export ${fmt.name}", color = palette.text)
                    }
                }
            }
        } else {
            Text(
                text = "Create a playlist in Playlists tab to export CSV or CShare codes.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
        }

        exportedPreview?.let { preview ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .cubicFrostedCard(12.dp)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Exported Output", style = MaterialTheme.typography.labelLarge, color = palette.accent)
                    Row {
                        IconButton(
                            onClick = { copyToClipboard(context, "Cubic Export", preview) },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, "Copy", tint = palette.text, modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, preview)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Playlist"))
                            },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(Icons.Rounded.Share, "Share", tint = palette.text, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Text(
                    text = preview.take(360) + if (preview.length > 360) "…" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            }
        }

        OutlinedTextField(
            value = importName,
            onValueChange = { importName = it },
            label = { Text("Playlist Name (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = importText,
            onValueChange = { importText = it },
            label = { Text("Paste Exportify CSV, M3U, JSON, or LYRUNE-PL1 CShare code") },
            minLines = 3,
            maxLines = 5,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = { filePicker.launch(arrayOf("text/*", "application/json", "*/*")) },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.FileOpen, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Pick File")
            }
            Button(
                onClick = {
                    if (importText.isBlank()) {
                        statusMessage = "Paste CSV, JSON, M3U, or CShare code first."
                        return@Button
                    }
                    scope.launch {
                        onImportPlaylist(importText, importName.takeIf { it.isNotBlank() }, null)
                            .onSuccess {
                                statusMessage = "Imported playlist successfully!"
                                importText = ""
                                importName = ""
                            }
                            .onFailure {
                                statusMessage = "Import failed: ${it.localizedMessage ?: "Invalid format"}"
                            }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                modifier = Modifier.weight(1f),
            ) {
                Text("Import Now", fontWeight = FontWeight.Bold)
            }
        }

        statusMessage?.let { msg ->
            Text(msg, style = MaterialTheme.typography.bodySmall, color = palette.accent)
        }
    }
}

fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
}

private fun parseHexColorOr(hex: String, fallback: Color): Color = runCatching {
    Color(hex.toColorInt())
}.getOrDefault(fallback)
