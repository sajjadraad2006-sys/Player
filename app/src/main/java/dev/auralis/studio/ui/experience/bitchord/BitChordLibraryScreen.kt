package dev.auralis.studio.ui.experience.bitchord

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.ImportExport
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.auralis.studio.core.database.DownloadEntity
import dev.auralis.studio.core.database.DownloadStatus
import dev.auralis.studio.core.database.PlaylistEntity
import dev.auralis.studio.core.model.ListenerStage
import dev.auralis.studio.core.model.ListeningStatsSummary
import dev.auralis.studio.core.model.PlaylistPortabilityFormat
import dev.auralis.studio.core.model.RewindStorySlide
import dev.auralis.studio.core.model.SmartPlaylistPreset
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.ui.experience.shared.DiscoveryFlowFocusCard
import dev.auralis.studio.ui.experience.shared.ListeningConsistencyRing
import dev.auralis.studio.ui.experience.shared.PersonalRecordsGrid
import dev.auralis.studio.ui.experience.shared.WeeklyRhythmBarChart
import dev.auralis.studio.ui.experience.shared.WeeklyRhythmDay
import kotlinx.coroutines.launch
import java.util.Locale
import dev.auralis.studio.ui.experience.shared.ListeningStatsSummary as UiStatsSummary
import dev.auralis.studio.ui.experience.shared.RewindStorySlide as UiRewindSlide

enum class BitChordLibraryTab(val label: String) {
    SONGS("Songs"),
    ARTISTS("Artists"),
    ALBUMS("Albums"),
    PLAYLISTS("Playlists"),
    FOLDERS("Folders"),
}

enum class BitChordLibrarySort(val label: String) {
    DEFAULT("Default"),
    TITLE_ASC("A–Z"),
    TITLE_DESC("Z–A"),
}

enum class BitChordQuickCollection {
    FAVORITES,
    DOWNLOADS,
    HISTORY,
    SMART_PLAYLISTS,
}

@Composable
fun BitChordLibraryScreen(
    tracks: List<Track>,
    favorites: Set<String>,
    historyUris: List<String>,
    playlists: List<PlaylistEntity>,
    downloads: List<DownloadEntity>,
    smartPlaylists: List<SmartPlaylistPreset>,
    statsSummary: ListeningStatsSummary,
    activeTrackUri: String?,
    isPlaying: Boolean,
    listState: LazyListState = rememberLazyListState(),
    bottomPadding: Dp = 150.dp,
    onOpenRewindStories: () -> Unit,
    onOpenStatsSheet: () -> Unit,
    onOpenQuickCollection: (BitChordQuickCollection) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onDeleteDownload: (Track) -> Unit,
    onOpenTrackGroup: (String, List<Track>) -> Unit,
    onOpenPlaylist: (PlaylistEntity) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (PlaylistEntity) -> Unit,
    onOpenImportExport: (PlaylistEntity?) -> Unit,
) {
    val colors = LocalBitChordColors.current
    var selectedTab by rememberSaveable { mutableStateOf(BitChordLibraryTab.SONGS) }
    var sortOrder by rememberSaveable { mutableStateOf(BitChordLibrarySort.DEFAULT) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }

    val downloadedUris = remember(downloads) {
        downloads.filter { it.status == DownloadStatus.COMPLETED.name && it.trackUri.isNotBlank() }
            .map { it.trackUri }
            .toSet()
    }

    val sortedTracks = remember(tracks, sortOrder) {
        when (sortOrder) {
            BitChordLibrarySort.DEFAULT -> tracks
            BitChordLibrarySort.TITLE_ASC -> tracks.sortedBy { it.title.lowercase() }
            BitChordLibrarySort.TITLE_DESC -> tracks.sortedByDescending { it.title.lowercase() }
        }
    }

    val artistGroups = remember(tracks, sortOrder) {
        val grouped = tracks.groupBy { it.artist.ifBlank { "Unknown Artist" } }
            .entries.map { it.key to it.value }
        when (sortOrder) {
            BitChordLibrarySort.DEFAULT -> grouped.sortedByDescending { it.second.size }
            BitChordLibrarySort.TITLE_ASC -> grouped.sortedBy { it.first.lowercase() }
            BitChordLibrarySort.TITLE_DESC -> grouped.sortedByDescending { it.first.lowercase() }
        }
    }

    val albumGroups = remember(tracks, sortOrder) {
        val grouped = tracks.groupBy { it.album.ifBlank { "Singles & Loose Tracks" } }
            .entries.map { it.key to it.value }
        when (sortOrder) {
            BitChordLibrarySort.DEFAULT -> grouped.sortedByDescending { it.second.size }
            BitChordLibrarySort.TITLE_ASC -> grouped.sortedBy { it.first.lowercase() }
            BitChordLibrarySort.TITLE_DESC -> grouped.sortedByDescending { it.first.lowercase() }
        }
    }

    val folderGroups = remember(tracks, sortOrder) {
        val grouped = tracks.groupBy { extractFolderLabel(it.uri) }
            .entries.map { it.key to it.value }
        when (sortOrder) {
            BitChordLibrarySort.DEFAULT -> grouped.sortedByDescending { it.second.size }
            BitChordLibrarySort.TITLE_ASC -> grouped.sortedBy { it.first.lowercase() }
            BitChordLibrarySort.TITLE_DESC -> grouped.sortedByDescending { it.first.lowercase() }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(top = 104.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // BitChord Replay Hero Card
        item(key = "library_replay_hero") {
            BitChordReplayHeroCard(
                statsSummary = statsSummary,
                onOpenStories = onOpenRewindStories,
                onOpenStats = onOpenStatsSheet,
                modifier = Modifier.padding(horizontal = BitChordDimens.PageGutter),
            )
        }

        // Quick Links grouped iOS card
        item(key = "library_quick_links") {
            Surface(
                shape = BitChordShapes.SettingsGroup,
                color = colors.surface,
                border = colors.rimBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BitChordDimens.PageGutter),
            ) {
                Column {
                    LibraryQuickLinkRow(
                        icon = Icons.Rounded.Favorite,
                        title = "Favorites",
                        count = "${favorites.size}",
                        onClick = { onOpenQuickCollection(BitChordQuickCollection.FAVORITES) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = colors.divider)
                    LibraryQuickLinkRow(
                        icon = Icons.Rounded.Download,
                        title = "Downloads",
                        count = "${downloadedUris.size}",
                        onClick = { onOpenQuickCollection(BitChordQuickCollection.DOWNLOADS) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = colors.divider)
                    LibraryQuickLinkRow(
                        icon = Icons.Rounded.History,
                        title = "Listening History",
                        count = "${historyUris.distinct().size}",
                        onClick = { onOpenQuickCollection(BitChordQuickCollection.HISTORY) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = colors.divider)
                    LibraryQuickLinkRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "Smart Playlists",
                        count = "${smartPlaylists.size}",
                        onClick = { onOpenQuickCollection(BitChordQuickCollection.SMART_PLAYLISTS) },
                    )
                }
            }
        }

        // On Device Section Header + Playlist Actions
        item(key = "library_on_device_header") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = BitChordDimens.PageGutter),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "On Device",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.onBackground,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = {
                                sortOrder = when (sortOrder) {
                                    BitChordLibrarySort.DEFAULT -> BitChordLibrarySort.TITLE_ASC
                                    BitChordLibrarySort.TITLE_ASC -> BitChordLibrarySort.TITLE_DESC
                                    BitChordLibrarySort.TITLE_DESC -> BitChordLibrarySort.DEFAULT
                                }
                            },
                            shape = BitChordShapes.Pill,
                            color = colors.surfaceVariant,
                            border = colors.rimBorder,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.Sort, null, tint = colors.accentRed, modifier = Modifier.size(15.dp))
                                Text(sortOrder.label, style = MaterialTheme.typography.labelMedium, color = colors.onBackground)
                            }
                        }

                        Surface(
                            onClick = { onOpenImportExport(null) },
                            shape = BitChordShapes.Pill,
                            color = colors.surfaceVariant,
                            border = colors.rimBorder,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.ImportExport, null, tint = colors.accentRed, modifier = Modifier.size(15.dp))
                                Text("CSV/CShare", style = MaterialTheme.typography.labelMedium, color = colors.onBackground)
                            }
                        }
                    }
                }

                // 5-tab On Device switcher: Songs, Artists, Albums, Playlists, Folders
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = BitChordDimens.PageGutter),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BitChordLibraryTab.entries.forEach { tab ->
                        val selected = tab == selectedTab
                        FilterChip(
                            selected = selected,
                            onClick = { selectedTab = tab },
                            label = {
                                Text(
                                    text = tab.label,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.accentRed,
                                selectedLabelColor = Color.White,
                                containerColor = colors.surfaceVariant,
                                labelColor = colors.onBackground,
                            ),
                            border = null,
                            shape = BitChordShapes.Pill,
                        )
                    }
                }
            }
        }

        // Tab content
        when (selectedTab) {
            BitChordLibraryTab.SONGS -> {
                if (sortedTracks.isEmpty()) {
                    item(key = "lib_empty_songs") {
                        LibraryEmptyNotice("No local audio tracks found yet. Add a music folder in Settings or download tracks.")
                    }
                } else {
                    item(key = "lib_songs_actions") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = BitChordDimens.PageGutter),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = { onPlayTrack(sortedTracks.first(), sortedTracks) },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accentRed, contentColor = Color.White),
                                shape = BitChordShapes.SquirclePill,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Play All (${sortedTracks.size})")
                            }
                            OutlinedButton(
                                onClick = {
                                    val shuffled = sortedTracks.shuffled()
                                    onPlayTrack(shuffled.first(), shuffled)
                                },
                                shape = BitChordShapes.SquirclePill,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Shuffle, null, tint = colors.accentRed, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Shuffle", color = colors.accentRed)
                            }
                        }
                    }
                    items(sortedTracks, key = { "lib_song_${it.uri}" }) { track ->
                        BitChordTrackRow(
                            track = track,
                            isActive = track.uri == activeTrackUri,
                            isPlaying = isPlaying,
                            isFavorite = track.uri in favorites,
                            isDownloaded = track.uri in downloadedUris,
                            onClick = { onPlayTrack(track, sortedTracks) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onToggleFavorite = { onToggleFavorite(track.uri) },
                            onAddToPlaylist = { onAddToPlaylist(track) },
                            onDeleteDownload = if (track.uri in downloadedUris) {
                                { onDeleteDownload(track) }
                            } else null,
                        )
                    }
                }
            }

            BitChordLibraryTab.ARTISTS -> {
                items(artistGroups, key = { "lib_art_${it.first}" }) { (artist, groupTracks) ->
                    LibraryGroupRow(
                        title = artist,
                        subtitle = "${groupTracks.size} songs",
                        artworkUri = groupTracks.firstNotNullOfOrNull { it.artworkUri },
                        fallbackIcon = Icons.Rounded.Person,
                        isCircle = true,
                        onClick = { onOpenTrackGroup(artist, groupTracks) },
                    )
                }
            }

            BitChordLibraryTab.ALBUMS -> {
                items(albumGroups, key = { "lib_alb_${it.first}" }) { (album, groupTracks) ->
                    val artist = groupTracks.firstOrNull()?.artist.orEmpty()
                    LibraryGroupRow(
                        title = album,
                        subtitle = if (artist.isNotBlank()) "$artist · ${groupTracks.size} songs" else "${groupTracks.size} songs",
                        artworkUri = groupTracks.firstNotNullOfOrNull { it.artworkUri },
                        fallbackIcon = Icons.Rounded.Album,
                        isCircle = false,
                        onClick = { onOpenTrackGroup(album, groupTracks) },
                    )
                }
            }

            BitChordLibraryTab.PLAYLISTS -> {
                item(key = "lib_playlist_controls") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = BitChordDimens.PageGutter),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { showCreatePlaylistDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accentRed, contentColor = Color.White),
                            shape = BitChordShapes.SquirclePill,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("New Playlist")
                        }
                        OutlinedButton(
                            onClick = { onOpenImportExport(null) },
                            shape = BitChordShapes.SquirclePill,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.ImportExport, null, tint = colors.accentRed, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import / Export", color = colors.accentRed)
                        }
                    }
                }

                if (playlists.isEmpty()) {
                    item(key = "lib_empty_playlists") {
                        LibraryEmptyNotice("Create a playlist or import CSV / JSON / M3U / CShare playlists.")
                    }
                } else {
                    items(playlists, key = { "lib_pl_${it.id}" }) { playlist ->
                        Surface(
                            onClick = { onOpenPlaylist(playlist) },
                            shape = BitChordShapes.SettingsGroup,
                            color = colors.surface,
                            border = colors.rimBorder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = BitChordDimens.PageGutter),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.accentRed.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.QueueMusic, null, tint = colors.accentRed)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = playlist.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (playlist.description.isNotBlank()) {
                                        Text(
                                            text = playlist.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                }
                                IconButton(onClick = { onOpenImportExport(playlist) }) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Export", tint = colors.onSurfaceVariant)
                                }
                                IconButton(onClick = { onDeletePlaylist(playlist) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = colors.accentRed)
                                }
                            }
                        }
                    }
                }
            }

            BitChordLibraryTab.FOLDERS -> {
                items(folderGroups, key = { "lib_dir_${it.first}" }) { (folder, groupTracks) ->
                    LibraryGroupRow(
                        title = folder,
                        subtitle = "${groupTracks.size} audio files",
                        artworkUri = null,
                        fallbackIcon = Icons.Rounded.Folder,
                        isCircle = false,
                        onClick = { onOpenTrackGroup(folder, groupTracks) },
                    )
                }
            }
        }
    }

    if (showCreatePlaylistDialog) {
        var newName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            containerColor = colors.surfaceVariant,
            title = { Text("New BitChord Playlist", color = colors.onBackground) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newName.isNotBlank()) {
                            onCreatePlaylist(newName)
                            showCreatePlaylistDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentRed, contentColor = Color.White),
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun BitChordReplayHeroCard(
    statsSummary: ListeningStatsSummary,
    onOpenStories: () -> Unit,
    onOpenStats: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalMinutes = (statsSummary.totalListenMs / 60_000L).toInt()
    val hoursText = if (totalMinutes >= 60) {
        String.format(Locale.US, "%.1f hrs", totalMinutes / 60f)
    } else {
        "$totalMinutes min"
    }

    Surface(
        onClick = onOpenStories,
        shape = BitChordShapes.Banner,
        border = LocalBitChordColors.current.rimBorder,
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFFA2D48),
                            Color(0xFF9F1239),
                            Color(0xFF1F122B),
                        ),
                    ),
                )
                .padding(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "BitChord Replay",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                        )
                    }
                    Surface(
                        onClick = onOpenStats,
                        shape = BitChordShapes.Pill,
                        color = Color.White.copy(alpha = 0.20f),
                    ) {
                        Text(
                            text = "Stats Sheet",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }

                Text(
                    text = "$hoursText listened · ${statsSummary.totalPlays} plays · ${statsSummary.consistencyScore}% consistency",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.90f),
                )

                val topTrack = statsSummary.topTracks.firstOrNull()
                if (topTrack != null) {
                    Text(
                        text = "Top Song: ${topTrack.title} · ${topTrack.artist}",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Text(
                    text = "Tap to launch animated Story Deck →",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.80f),
                )
            }
        }
    }
}

@Composable
private fun LibraryQuickLinkRow(
    icon: ImageVector,
    title: String,
    count: String,
    onClick: () -> Unit,
) {
    val colors = LocalBitChordColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accentRed,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.onBackground,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = count,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun LibraryGroupRow(
    title: String,
    subtitle: String,
    artworkUri: String?,
    fallbackIcon: ImageVector,
    isCircle: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalBitChordColors.current
    val shape = if (isCircle) CircleShape else RoundedCornerShape(10.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BitChordDimens.PageGutter, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(shape)
                    .background(colors.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (!artworkUri.isNullOrBlank()) {
                    BitChordArtworkImage(
                        artworkUri = artworkUri,
                        contentDescription = title,
                        shape = shape,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(fallbackIcon, null, tint = colors.accentRed, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
            )
        }
        HorizontalDivider(
            modifier = Modifier.padding(start = 78.dp, end = BitChordDimens.PageGutter),
            color = colors.divider,
        )
    }
}

@Composable
private fun LibraryEmptyNotice(message: String) {
    val colors = LocalBitChordColors.current
    Surface(
        shape = BitChordShapes.SettingsGroup,
        color = colors.surface,
        border = colors.rimBorder,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BitChordDimens.PageGutter),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Rounded.MusicNote, null, tint = colors.accentRed)
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

private fun extractFolderLabel(uri: String): String {
    val normalized = uri.substringBeforeLast('/', "")
    val segment = normalized.substringAfterLast('/').ifBlank { "Device Storage" }
    return android.net.Uri.decode(segment)
}

/**
 * Full Listening Stats Sheet displaying Consistency Ring, Weekly Rhythm,
 * Discovery/Flow/Deep Focus stage, and Personal Records mapped from [ListeningStatsSummary].
 */
@Composable
fun BitChordListeningStatsDialog(
    summary: ListeningStatsSummary,
    onLaunchStories: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalBitChordColors.current
    val uiStats = remember(summary) { mapToUiStatsSummary(summary) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 760.dp),
            shape = RoundedCornerShape(26.dp),
            color = colors.surface,
            border = colors.rimBorder,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("BitChord Replay Stats", style = MaterialTheme.typography.titleLarge, color = colors.onBackground)
                        Text(
                            text = "${summary.listenerStage.label} · ${summary.uniqueTracks} unique tracks",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.onBackground)
                    }
                }

                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    ListeningConsistencyRing(
                        percentage = uiStats.consistencyPercent,
                        streakDays = uiStats.streakDays,
                        accentColor = colors.accentRed,
                    )
                }

                WeeklyRhythmBarChart(
                    days = uiStats.weeklyDays,
                    barColor = colors.accentRed.copy(alpha = 0.55f),
                    highlightColor = colors.accentRed,
                )

                DiscoveryFlowFocusCard(
                    discoveryProgress = uiStats.discoveryProgress,
                    flowProgress = uiStats.flowProgress,
                    deepFocusProgress = uiStats.deepFocusProgress,
                )

                PersonalRecordsGrid(stats = uiStats)

                Button(
                    onClick = {
                        onDismiss()
                        onLaunchStories()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentRed, contentColor = Color.White),
                    shape = BitChordShapes.SquirclePill,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Play Replay Story Deck")
                }
            }
        }
    }
}

fun mapToUiStatsSummary(summary: ListeningStatsSummary): UiStatsSummary {
    val maxDay = (summary.weeklyRhythm.maxOrNull() ?: 0).coerceAtLeast(1)
    val days = summary.weeklyRhythmLabels.mapIndexed { idx, label ->
        val mins = summary.weeklyRhythm.getOrElse(idx) { 0 }
        WeeklyRhythmDay(dayLabel = label, minutes = mins, isPeak = mins == maxDay && mins > 0)
    }
    val totalHrs = String.format(Locale.US, "%.1f hrs", summary.totalListenMs / 3_600_000f)
    val topTrack = summary.topTracks.firstOrNull()?.let { "${it.title} · ${it.playCount} plays" }
        ?: "Start playing to unlock"
    val streakDays = summary.personalRecords.firstOrNull { it.id.contains("streak", true) }?.value
        ?.filter(Char::isDigit)?.toIntOrNull()
        ?: (summary.consistencyScore / 8).coerceAtLeast(1)
    val peakDayLabel = summary.personalRecords.firstOrNull { it.id.contains("peak", true) }?.value
        ?: days.maxByOrNull { it.minutes }?.dayLabel.orEmpty().ifBlank { "Evening" }
    val longestStreak = summary.personalRecords.firstOrNull { it.id.contains("streak", true) }?.value
        ?: "$streakDays Days"

    val discoveryProgress = when (summary.listenerStage) {
        ListenerStage.DISCOVERY -> 0.86f
        ListenerStage.FLOW -> 0.62f
        ListenerStage.DEEP_FOCUS -> 0.48f
    }
    val flowProgress = (summary.consistencyScore / 100f).coerceIn(0.15f, 1f)
    val deepFocusProgress = when (summary.listenerStage) {
        ListenerStage.DEEP_FOCUS -> 0.90f
        ListenerStage.FLOW -> 0.68f
        ListenerStage.DISCOVERY -> 0.42f
    }

    return UiStatsSummary(
        consistencyPercent = summary.consistencyScore.coerceIn(0, 100),
        streakDays = streakDays,
        weeklyDays = days,
        discoveryProgress = discoveryProgress,
        flowProgress = flowProgress,
        deepFocusProgress = deepFocusProgress,
        totalHoursLabel = totalHrs,
        topTrackLabel = topTrack,
        peakHourLabel = peakDayLabel,
        longestStreakLabel = longestStreak,
    )
}

fun mapToUiRewindSlides(
    slides: List<RewindStorySlide>,
    stats: ListeningStatsSummary,
): List<UiRewindSlide> {
    if (slides.isEmpty()) {
        return UiRewindSlide.sampleFromStats(mapToUiStatsSummary(stats))
    }
    return slides.map { s ->
        UiRewindSlide(
            eyebrow = s.kind.name.replace('_', ' '),
            headline = s.headline,
            metricValue = s.primaryMetric,
            caption = s.secondaryText,
            gradientStart = parseHexColorSafe(s.accentHex, BitChordPaletteTokens.AccentRed),
            gradientEnd = parseHexColorSafe(s.backgroundHex, Color(0xFF1A1024)),
        )
    }
}

/**
 * Interactive CSV / JSON / M3U / CShare Playlist Import & Export Sheet.
 */
@Composable
fun BitChordPortabilityDialog(
    initialPlaylist: PlaylistEntity?,
    playlists: List<PlaylistEntity>,
    onExportPlaylist: suspend (Long, PlaylistPortabilityFormat) -> String,
    onImportPlaylist: suspend (String, String?, PlaylistPortabilityFormat?) -> Result<*>,
    onDismiss: () -> Unit,
) {
    val colors = LocalBitChordColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedPlaylist by remember(initialPlaylist, playlists) {
        mutableStateOf(initialPlaylist ?: playlists.firstOrNull())
    }
    var selectedFormat by remember { mutableStateOf(PlaylistPortabilityFormat.CSHARE) }
    var exportedText by remember { mutableStateOf("") }
    var importText by remember { mutableStateOf("") }
    var importName by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 740.dp),
            shape = RoundedCornerShape(26.dp),
            color = colors.surface,
            border = colors.rimBorder,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Playlist Import & Export", style = MaterialTheme.typography.titleLarge, color = colors.onBackground)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.onBackground)
                    }
                }

                Text("Format", style = MaterialTheme.typography.titleSmall, color = colors.onBackground)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PlaylistPortabilityFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = selectedFormat == fmt,
                            onClick = { selectedFormat = fmt },
                            label = { Text(fmt.name) },
                        )
                    }
                }

                if (playlists.isNotEmpty()) {
                    Text("Export Playlist", style = MaterialTheme.typography.titleSmall, color = colors.onBackground)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        playlists.forEach { pl ->
                            FilterChip(
                                selected = selectedPlaylist?.id == pl.id,
                                onClick = { selectedPlaylist = pl },
                                label = { Text(pl.name) },
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val target = selectedPlaylist ?: return@Button
                                scope.launch {
                                    exportedText = onExportPlaylist(target.id, selectedFormat)
                                    statusMessage = "Exported ${target.name} as ${selectedFormat.name}"
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accentRed, contentColor = Color.White),
                            shape = BitChordShapes.SquirclePill,
                        ) {
                            Text("Generate ${selectedFormat.name}")
                        }
                        if (exportedText.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("BitChord Playlist", exportedText))
                                    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                                },
                                shape = BitChordShapes.SquirclePill,
                            ) {
                                Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Copy")
                            }
                            OutlinedButton(
                                onClick = {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, exportedText)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share Playlist"))
                                },
                                shape = BitChordShapes.SquirclePill,
                            ) {
                                Icon(Icons.Rounded.Share, null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    if (exportedText.isNotBlank()) {
                        OutlinedTextField(
                            value = exportedText,
                            onValueChange = {},
                            readOnly = true,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                HorizontalDivider(color = colors.divider)

                Text("Import Playlist (CSV / Exportify / JSON / M3U / CShare)", style = MaterialTheme.typography.titleSmall, color = colors.onBackground)
                OutlinedTextField(
                    value = importName,
                    onValueChange = { importName = it },
                    label = { Text("Optional Playlist Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    label = { Text("Paste CSV, M3U, JSON, or CSHARE:// text") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        if (importText.isNotBlank()) {
                            scope.launch {
                                val res = onImportPlaylist(importText, importName.takeIf { it.isNotBlank() }, null)
                                statusMessage = res.fold(
                                    onSuccess = { "Imported playlist successfully" },
                                    onFailure = { "Import failed: ${it.localizedMessage}" },
                                )
                            }
                        }
                    },
                    enabled = importText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentRed, contentColor = Color.White),
                    shape = BitChordShapes.SquirclePill,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Import Into Library")
                }

                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        text = statusMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.accentRed,
                    )
                }
            }
        }
    }
}
