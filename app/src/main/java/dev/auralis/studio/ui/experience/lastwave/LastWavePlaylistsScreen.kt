package dev.auralis.studio.ui.experience.lastwave

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.auralis.studio.core.database.DownloadEntity
import dev.auralis.studio.core.database.DownloadStatus
import dev.auralis.studio.core.database.PlaylistEntity
import dev.auralis.studio.core.model.PlaylistPortabilityFormat
import dev.auralis.studio.core.model.SmartPlaylistKind
import dev.auralis.studio.core.model.SmartPlaylistPreset
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.online.DownloadQuality
import dev.auralis.studio.online.OnlineTrack
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

enum class PlaylistFilterChip(val label: String) {
    ALL("All"),
    GENERATED("Generated"),
    LOCAL("Local"),
    IMPORTED("Imported"),
    PINNED("Pinned"),
}

enum class LocalHubTab(val label: String) {
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    FOLDERS("Folders"),
    PLAYLISTS("Playlists"),
}

enum class LocalSortMode(val label: String) {
    TITLE("Title"),
    ARTIST("Artist"),
    RECENT("Recently Added"),
    DURATION("Duration"),
}

enum class DownloadFilterPill(val label: String) {
    ALL("All"),
    COMPLETED("Completed"),
    ACTIVE("Active"),
    FAILED("Failed"),
}

@Composable
fun LastWavePlaylistsScreen(
    playlists: List<PlaylistEntity>,
    smartPresets: List<SmartPlaylistPreset>,
    tracks: List<Track>,
    favorites: Set<String>,
    downloads: List<DownloadEntity>,
    downloadQuality: DownloadQuality,
    downloadFolderLocation: String,
    musicFolders: Set<String>,
    currentTrackUri: String?,
    isScanning: Boolean,
    observePlaylistTracks: (Long) -> Flow<List<String>>,
    savedOnlineTracks: Map<String, Track> = emptyMap(),
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (PlaylistEntity) -> Unit,
    onRemovePlaylistTrack: (Long, String) -> Unit,
    onPlayTracks: (Track, List<Track>) -> Unit,
    onShuffleAll: (List<Track>) -> Unit,
    onGenerateSmartPlaylist: (SmartPlaylistPreset, Boolean) -> Unit,
    onExportPlaylist: suspend (Long, PlaylistPortabilityFormat) -> String,
    onImportPlaylist: suspend (String, String?, PlaylistPortabilityFormat?) -> Result<*>,
    onAddMusicFolder: (String) -> Unit,
    onRemoveMusicFolder: (String) -> Unit,
    onRefreshLibrary: () -> Unit,
    onSetDownloadQuality: (DownloadQuality) -> Unit,
    onCancelDownload: (OnlineTrack) -> Unit,
    onDeleteDownloadedTrack: (Track) -> Unit,
    onRepairMetadata: () -> Unit,
    onTrackMore: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val tokens = LocalLastWaveTokens.current
    val scope = rememberCoroutineScope()

    val pinPrefs = remember { context.getSharedPreferences("lastwave_pins", Context.MODE_PRIVATE) }
    var pinnedIds by remember { mutableStateOf(pinPrefs.getStringSet("pinned_playlists", emptySet()) ?: emptySet()) }

    fun togglePin(idKey: String) {
        val next = if (idKey in pinnedIds) pinnedIds - idKey else pinnedIds + idKey
        pinnedIds = next
        pinPrefs.edit().putStringSet("pinned_playlists", next).apply()
    }

    var filterChip by remember { mutableStateOf(PlaylistFilterChip.ALL) }
    var playlistSearch by remember { mutableStateOf("") }
    var showSmartGenerator by remember { mutableStateOf(false) }
    var showLocalHub by remember { mutableStateOf(false) }
    var showDownloads by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showPortabilitySheet by remember { mutableStateOf(false) }
    var selectedPlaylistDetail by remember { mutableStateOf<PlaylistEntity?>(null) }
    var selectedSmartDetail by remember { mutableStateOf<SmartPlaylistPreset?>(null) }

    val filteredUserPlaylists = remember(playlists, filterChip, playlistSearch, pinnedIds) {
        playlists.filter { pl ->
            val matchesQuery = playlistSearch.isBlank() || pl.name.contains(playlistSearch, ignoreCase = true)
            val key = "pl_${pl.id}"
            val matchesChip = when (filterChip) {
                PlaylistFilterChip.ALL -> true
                PlaylistFilterChip.GENERATED -> false
                PlaylistFilterChip.LOCAL -> !pl.description.contains("imported", ignoreCase = true)
                PlaylistFilterChip.IMPORTED -> pl.description.contains("imported", ignoreCase = true) || pl.name.contains("Import", ignoreCase = true)
                PlaylistFilterChip.PINNED -> key in pinnedIds
            }
            matchesQuery && matchesChip
        }
    }

    val filteredSmartPresets = remember(smartPresets, filterChip, playlistSearch, pinnedIds) {
        smartPresets.filter { sp ->
            val matchesQuery = playlistSearch.isBlank() || sp.title.contains(playlistSearch, ignoreCase = true)
            val key = "sp_${sp.id}"
            val matchesChip = when (filterChip) {
                PlaylistFilterChip.ALL, PlaylistFilterChip.GENERATED -> true
                PlaylistFilterChip.PINNED -> key in pinnedIds
                else -> false
            }
            matchesQuery && matchesChip
        }
    }

    if (showLocalHub) {
        LastWaveLocalMusicHub(
            tracks = tracks,
            favorites = favorites,
            playlists = playlists,
            musicFolders = musicFolders,
            currentTrackUri = currentTrackUri,
            isScanning = isScanning,
            onBack = { showLocalHub = false },
            onPlayTracks = onPlayTracks,
            onShuffleAll = onShuffleAll,
            onAddFolder = onAddMusicFolder,
            onRemoveFolder = onRemoveMusicFolder,
            onRefreshLibrary = onRefreshLibrary,
            onOpenPlaylist = { selectedPlaylistDetail = it },
            onTrackMore = onTrackMore,
        )
    } else if (showDownloads) {
        LastWaveDownloadsScreen(
            downloads = downloads,
            tracks = tracks,
            favorites = favorites,
            downloadQuality = downloadQuality,
            downloadFolderLocation = downloadFolderLocation,
            currentTrackUri = currentTrackUri,
            onBack = { showDownloads = false },
            onPlayTracks = onPlayTracks,
            onSetDownloadQuality = onSetDownloadQuality,
            onCancelDownload = onCancelDownload,
            onDeleteDownloadedTrack = onDeleteDownloadedTrack,
            onRepairMetadata = onRepairMetadata,
            onOpenPortability = { showPortabilitySheet = true },
            onTrackMore = onTrackMore,
        )
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 180.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Playlists & Library", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(onClick = { showPortabilitySheet = true }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Import/Export", tint = MaterialTheme.colorScheme.primary)
                        }
                        Surface(
                            onClick = { showCreateDialog = true },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Add, contentDescription = "New Playlist", tint = MaterialTheme.colorScheme.onPrimary)
                            }
                        }
                    }
                }
            }

            // Local Songs & Downloads Hub Hero Cards
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        onClick = { showLocalHub = true },
                        shape = LastWaveShapes.Inner,
                        color = tokens.surfaceContainer,
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, tokens.borderSubtle, LastWaveShapes.Inner),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.LibraryMusic, null, tint = MaterialTheme.colorScheme.primary)
                            Text("Local Music Hub", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${tracks.size} tracks · 5 tabs", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Surface(
                        onClick = { showDownloads = true },
                        shape = LastWaveShapes.Inner,
                        color = tokens.surfaceContainer,
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, tokens.borderSubtle, LastWaveShapes.Inner),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.DownloadDone, null, tint = MaterialTheme.colorScheme.secondary)
                            Text("Downloads & I/O", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${downloads.size} files · M3U/CSV/JSON", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // Smart Playlist Generator CTA
            item {
                Surface(
                    onClick = { showSmartGenerator = true },
                    shape = LastWaveShapes.Hero,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), LastWaveShapes.Hero),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.onPrimary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Smart Playlist Generator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                            Text("Generate & play mixes by mood, activity, or listening history", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // Search bar + Filter chips (ALL, GENERATED, LOCAL, IMPORTED, PINNED)
            item {
                OutlinedTextField(
                    value = playlistSearch,
                    onValueChange = { playlistSearch = it },
                    placeholder = { Text("Filter playlists & mixes...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PlaylistFilterChip.entries.forEach { chip ->
                        FilterChip(
                            selected = filterChip == chip,
                            onClick = { filterChip = chip },
                            label = { Text(chip.label, fontWeight = FontWeight.SemiBold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                }
            }

            // Generated Smart Mixes
            if (filteredSmartPresets.isNotEmpty()) {
                item { Text("Smart Mixes (${filteredSmartPresets.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
                items(filteredSmartPresets, key = { "sp_${it.id}" }) { preset ->
                    val accent = parseHexColor(preset.accentHex, MaterialTheme.colorScheme.primary)
                    val pinKey = "sp_${preset.id}"
                    val isPinned = pinKey in pinnedIds
                    Surface(
                        onClick = { selectedSmartDetail = preset },
                        shape = LastWaveShapes.TrackRow,
                        color = tokens.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, accent.copy(alpha = 0.35f), LastWaveShapes.TrackRow),
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accent.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = accent)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(preset.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${preset.trackCount} tracks · ${preset.subtitle}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { togglePin(pinKey) }) {
                                Icon(Icons.Rounded.PushPin, contentDescription = "Pin", tint = if (isPinned) accent else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onGenerateSmartPlaylist(preset, false) }) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = accent)
                            }
                        }
                    }
                }
            }

            // User Local / Imported Playlists
            if (filteredUserPlaylists.isNotEmpty()) {
                item { Text("Your Playlists (${filteredUserPlaylists.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary) }
                items(filteredUserPlaylists, key = { "pl_${it.id}" }) { pl ->
                    val pinKey = "pl_${pl.id}"
                    val isPinned = pinKey in pinnedIds
                    Surface(
                        onClick = { selectedPlaylistDetail = pl },
                        shape = LastWaveShapes.TrackRow,
                        color = tokens.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.5.dp, tokens.borderSubtle, LastWaveShapes.TrackRow),
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.LibraryMusic, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pl.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (pl.description.isNotBlank()) {
                                    Text(pl.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            IconButton(onClick = { togglePin(pinKey) }) {
                                Icon(Icons.Rounded.PushPin, contentDescription = "Pin", tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    // Create Playlist Dialog
    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New Playlist", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("Playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onCreatePlaylist(name.trim())
                            showCreateDialog = false
                        }
                    },
                    enabled = name.isNotBlank(),
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } },
        )
    }

    // Smart Playlist Generator Interactive Sheet
    if (showSmartGenerator) {
        SmartPlaylistGeneratorSheet(
            presets = smartPresets,
            onGenerateAndPlay = { preset, shuffle ->
                onGenerateSmartPlaylist(preset, shuffle)
                showSmartGenerator = false
            },
            onDismiss = { showSmartGenerator = false },
        )
    }

    // Smart Preset Preview Detail
    selectedSmartDetail?.let { preset ->
        SmartPlaylistDetailSheet(
            preset = preset,
            favorites = favorites,
            currentTrackUri = currentTrackUri,
            onPlayTrack = { t -> onPlayTracks(t, preset.tracks) },
            onShufflePlay = { onGenerateSmartPlaylist(preset, true) },
            onTrackMore = onTrackMore,
            onDismiss = { selectedSmartDetail = null },
        )
    }

    // User Playlist Detail Sheet
    selectedPlaylistDetail?.let { pl ->
        val trackUris by observePlaylistTracks(pl.id).collectAsStateWithLifecycle(initialValue = emptyList())
        val trackByUri = remember(tracks) { tracks.associateBy { it.uri } }
        val resolvedTracks = remember(trackUris, trackByUri, savedOnlineTracks) {
            trackUris.mapNotNull { trackByUri[it] ?: savedOnlineTracks[it] }
        }
        UserPlaylistDetailSheet(
            playlist = pl,
            tracks = resolvedTracks,
            favorites = favorites,
            currentTrackUri = currentTrackUri,
            onPlayAll = { if (resolvedTracks.isNotEmpty()) onPlayTracks(resolvedTracks.first(), resolvedTracks) },
            onShuffleAll = { onShuffleAll(resolvedTracks) },
            onPlayTrack = { t -> onPlayTracks(t, resolvedTracks) },
            onRemoveTrack = { uri -> onRemovePlaylistTrack(pl.id, uri) },
            onExportFormat = { fmt ->
                scope.launch {
                    val out = onExportPlaylist(pl.id, fmt)
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("LastWave Playlist", out))
                    Toast.makeText(context, "Exported ${fmt.name} copied to clipboard", Toast.LENGTH_SHORT).show()
                }
            },
            onDeletePlaylist = {
                onDeletePlaylist(pl)
                selectedPlaylistDetail = null
            },
            onDismiss = { selectedPlaylistDetail = null },
        )
    }

    // M3U / CSV / JSON / CShare Portability Import/Export Sheet
    if (showPortabilitySheet) {
        PlaylistPortabilitySheet(
            playlists = playlists,
            onExportPlaylist = onExportPlaylist,
            onImportPlaylist = onImportPlaylist,
            onDismiss = { showPortabilitySheet = false },
        )
    }
}

// ── LocalMusicHub 5 Tabs (Songs, Albums, Artists, Folders, Playlists) ────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LastWaveLocalMusicHub(
    tracks: List<Track>,
    favorites: Set<String>,
    playlists: List<PlaylistEntity>,
    musicFolders: Set<String>,
    currentTrackUri: String?,
    isScanning: Boolean,
    onBack: () -> Unit,
    onPlayTracks: (Track, List<Track>) -> Unit,
    onShuffleAll: (List<Track>) -> Unit,
    onAddFolder: (String) -> Unit,
    onRemoveFolder: (String) -> Unit,
    onRefreshLibrary: () -> Unit,
    onOpenPlaylist: (PlaylistEntity) -> Unit,
    onTrackMore: (Track) -> Unit,
) {
    val context = LocalContext.current
    val tokens = LocalLastWaveTokens.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var sortMode by remember { mutableStateOf(LocalSortMode.TITLE) }
    var drilldownTitle by remember { mutableStateOf<String?>(null) }
    var drilldownTracks by remember { mutableStateOf<List<Track>>(emptyList()) }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            onAddFolder(it.toString())
        }
    }

    val sortedTracks = remember(tracks, sortMode) {
        when (sortMode) {
            LocalSortMode.TITLE -> tracks.sortedBy { it.title.lowercase() }
            LocalSortMode.ARTIST -> tracks.sortedBy { it.artist.lowercase() }
            LocalSortMode.RECENT -> tracks.sortedByDescending { it.dateAddedSeconds }
            LocalSortMode.DURATION -> tracks.sortedByDescending { it.durationMs }
        }
    }
    val albums = remember(tracks) { tracks.groupBy { it.album.ifBlank { "Unknown Album" } }.toList().sortedBy { it.first } }
    val artists = remember(tracks) { tracks.groupBy { it.artist.ifBlank { "Unknown Artist" } }.toList().sortedBy { it.first } }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onBack) { Text("Back", fontWeight = FontWeight.Bold) }
                Text("Local Music Hub", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
            }
            IconButton(onClick = onRefreshLibrary) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Rescan", tint = MaterialTheme.colorScheme.primary)
            }
        }

        if (isScanning) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.dp))
        }

        PrimaryScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 16.dp,
            containerColor = Color.Transparent,
        ) {
            LocalHubTab.entries.forEachIndexed { idx, tab ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(tab.label, fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium) },
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 180.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (LocalHubTab.entries[selectedTab]) {
                LocalHubTab.SONGS -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                LocalSortMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = sortMode == mode,
                                        onClick = { sortMode = mode },
                                        label = { Text(mode.label) },
                                    )
                                }
                            }
                            IconButton(onClick = { onShuffleAll(sortedTracks) }) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle All", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    items(sortedTracks, key = { it.uri }) { track ->
                        LastWaveTrackRow(
                            track = track,
                            isPlayingCurrent = track.uri == currentTrackUri,
                            isLiked = track.uri in favorites,
                            onClick = { onPlayTracks(track, sortedTracks) },
                            onMoreClick = { onTrackMore(track) },
                        )
                    }
                }

                LocalHubTab.ALBUMS -> {
                    items(albums, key = { it.first }) { (albumName, albumTracks) ->
                        Surface(
                            onClick = {
                                drilldownTitle = albumName
                                drilldownTracks = albumTracks
                            },
                            shape = LastWaveShapes.TrackRow,
                            color = tokens.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                TrackArtwork(albumTracks.firstOrNull()?.artworkUri, modifier = Modifier.size(50.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(albumName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${albumTracks.firstOrNull()?.artist.orEmpty()} · ${albumTracks.size} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(Icons.Rounded.Album, null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                LocalHubTab.ARTISTS -> {
                    items(artists, key = { it.first }) { (artistName, artistTracks) ->
                        Surface(
                            onClick = {
                                drilldownTitle = artistName
                                drilldownTracks = artistTracks
                            },
                            shape = LastWaveShapes.TrackRow,
                            color = tokens.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                TrackArtwork(artistTracks.firstOrNull()?.artworkUri, modifier = Modifier.size(50.dp), shape = CircleShape)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(artistName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${artistTracks.size} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(Icons.Rounded.Person, null, tint = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }
                }

                LocalHubTab.FOLDERS -> {
                    item {
                        Button(
                            onClick = { folderPicker.launch(null) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = CircleShape,
                        ) {
                            Icon(Icons.Rounded.CreateNewFolder, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Add Music Folder (SAF)")
                        }
                    }
                    if (musicFolders.isEmpty()) {
                        item {
                            Text("Using standard device MediaStore scan. Add custom SAF folders above.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    items(musicFolders.toList()) { uriStr ->
                        Surface(
                            shape = LastWaveShapes.TrackRow,
                            color = tokens.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Folder, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(10.dp))
                                Text(Uri.parse(uriStr).lastPathSegment ?: uriStr, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                IconButton(onClick = { onRemoveFolder(uriStr) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove folder", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                LocalHubTab.PLAYLISTS -> {
                    items(playlists, key = { it.id }) { pl ->
                        Surface(
                            onClick = { onOpenPlaylist(pl) },
                            shape = LastWaveShapes.TrackRow,
                            color = tokens.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.LibraryMusic, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(12.dp))
                                Text(pl.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (drilldownTitle != null) {
        AlertDialog(
            onDismissRequest = { drilldownTitle = null },
            title = { Text(drilldownTitle.orEmpty(), fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(drilldownTracks, key = { it.uri }) { t ->
                        LastWaveTrackRow(
                            track = t,
                            isPlayingCurrent = t.uri == currentTrackUri,
                            isLiked = t.uri in favorites,
                            onClick = { onPlayTracks(t, drilldownTracks) },
                            onMoreClick = { onTrackMore(t) },
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (drilldownTracks.isNotEmpty()) onPlayTracks(drilldownTracks.first(), drilldownTracks)
                    drilldownTitle = null
                }) { Text("Play All") }
            },
            dismissButton = { TextButton(onClick = { drilldownTitle = null }) { Text("Close") } },
        )
    }
}

// ── DownloadsScreen (filter pills + quality + M3U/CSV/JSON/CShare portability) ──

@Composable
fun LastWaveDownloadsScreen(
    downloads: List<DownloadEntity>,
    tracks: List<Track>,
    favorites: Set<String>,
    downloadQuality: DownloadQuality,
    downloadFolderLocation: String,
    currentTrackUri: String?,
    onBack: () -> Unit,
    onPlayTracks: (Track, List<Track>) -> Unit,
    onSetDownloadQuality: (DownloadQuality) -> Unit,
    onCancelDownload: (OnlineTrack) -> Unit,
    onDeleteDownloadedTrack: (Track) -> Unit,
    onRepairMetadata: () -> Unit,
    onOpenPortability: () -> Unit,
    onTrackMore: (Track) -> Unit,
) {
    val tokens = LocalLastWaveTokens.current
    var filter by remember { mutableStateOf(DownloadFilterPill.ALL) }
    val trackByUri = remember(tracks) { tracks.associateBy { it.uri } }

    val filtered = remember(downloads, filter) {
        downloads.filter { d ->
            when (filter) {
                DownloadFilterPill.ALL -> true
                DownloadFilterPill.COMPLETED -> d.status == DownloadStatus.COMPLETED.name
                DownloadFilterPill.ACTIVE -> d.status == DownloadStatus.DOWNLOADING.name || d.status == DownloadStatus.QUEUED.name
                DownloadFilterPill.FAILED -> d.status == DownloadStatus.FAILED.name || d.status == DownloadStatus.CANCELLED.name
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onBack) { Text("Back", fontWeight = FontWeight.Bold) }
                Text("Downloads", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
            }
            Row {
                IconButton(onClick = onOpenPortability) {
                    Icon(Icons.Rounded.Share, contentDescription = "M3U/CSV/JSON/CShare", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onRepairMetadata) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Repair Metadata")
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 180.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Surface(
                    shape = LastWaveShapes.Inner,
                    color = tokens.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Download Target: $downloadFolderLocation", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DownloadQuality.entries.forEach { q ->
                                FilterChip(
                                    selected = downloadQuality == q,
                                    onClick = { onSetDownloadQuality(q) },
                                    label = { Text(q.name.replace('_', ' ')) },
                                )
                            }
                        }
                    }
                }
            }

            item {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DownloadFilterPill.entries.forEach { pill ->
                        FilterChip(
                            selected = filter == pill,
                            onClick = { filter = pill },
                            label = { Text(pill.label) },
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Surface(shape = LastWaveShapes.Inner, color = tokens.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.Download, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(6.dp))
                            Text("No downloads in this filter", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { dl ->
                    val local = trackByUri[dl.trackUri] ?: Track(
                        id = -dl.id,
                        uri = dl.trackUri,
                        title = dl.title,
                        artist = dl.artist,
                        album = dl.album,
                        durationMs = dl.durationMs,
                        customArtworkUri = dl.artworkUrl.takeIf { it.isNotBlank() },
                    )
                    Surface(
                        onClick = {
                            if (dl.status == DownloadStatus.COMPLETED.name && dl.trackUri.isNotBlank()) {
                                onPlayTracks(local, listOf(local))
                            }
                        },
                        shape = LastWaveShapes.TrackRow,
                        color = tokens.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TrackArtwork(dl.artworkUrl.takeIf { it.isNotBlank() }, modifier = Modifier.size(46.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dl.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${dl.artist} · ${dl.status}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (dl.status == DownloadStatus.DOWNLOADING.name || dl.status == DownloadStatus.QUEUED.name) {
                                    IconButton(onClick = {
                                        onCancelDownload(
                                            OnlineTrack(
                                                provider = dl.provider,
                                                id = dl.providerTrackId,
                                                title = dl.title,
                                                artist = dl.artist,
                                            ),
                                        )
                                    }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = MaterialTheme.colorScheme.error)
                                    }
                                } else {
                                    IconButton(onClick = { onDeleteDownloadedTrack(local) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                            if (dl.status == DownloadStatus.DOWNLOADING.name && dl.bytesTotal > 0) {
                                val pct = (dl.bytesDownloaded.toFloat() / dl.bytesTotal.toFloat()).coerceIn(0f, 1f)
                                LinearProgressIndicator(progress = { pct }, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── Smart Playlist Generator Sheet ───────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmartPlaylistGeneratorSheet(
    presets: List<SmartPlaylistPreset>,
    onGenerateAndPlay: (SmartPlaylistPreset, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedKind by remember { mutableStateOf(SmartPlaylistKind.MOST_PLAYED) }
    var shuffleMix by remember { mutableStateOf(true) }
    val activePreset = presets.firstOrNull { it.kind == selectedKind } ?: presets.firstOrNull()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
                Text("Smart Playlist Generator", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
            }
            Text(
                "Pick a mood, activity, or listening-history profile to synthesize an instant mix.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SmartPlaylistKind.entries.chunked(2).forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { kind ->
                            val selected = selectedKind == kind
                            Surface(
                                onClick = { selectedKind = kind },
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .weight(1f)
                                    .border(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        RoundedCornerShape(16.dp),
                                    ),
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(kind.defaultTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text(kind.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                }
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Shuffle generated order", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Switch(checked = shuffleMix, onCheckedChange = { shuffleMix = it })
            }
            Button(
                onClick = { activePreset?.let { onGenerateAndPlay(it, shuffleMix) } },
                enabled = activePreset != null,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.PlayArrow, null)
                Spacer(Modifier.width(6.dp))
                Text(
                    activePreset?.let { "Generate & Play (${it.trackCount} tracks)" } ?: "No tracks indexed yet",
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmartPlaylistDetailSheet(
    preset: SmartPlaylistPreset,
    favorites: Set<String>,
    currentTrackUri: String?,
    onPlayTrack: (Track) -> Unit,
    onShufflePlay: () -> Unit,
    onTrackMore: (Track) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(preset.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                    Text("${preset.trackCount} tracks · ${preset.subtitle}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(onClick = onShufflePlay, shape = CircleShape) {
                    Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Shuffle")
                }
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(modifier = Modifier.height(360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(preset.tracks, key = { it.uri }) { t ->
                    LastWaveTrackRow(
                        track = t,
                        isPlayingCurrent = t.uri == currentTrackUri,
                        isLiked = t.uri in favorites,
                        onClick = { onPlayTrack(t) },
                        onMoreClick = { onTrackMore(t) },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UserPlaylistDetailSheet(
    playlist: PlaylistEntity,
    tracks: List<Track>,
    favorites: Set<String>,
    currentTrackUri: String?,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onRemoveTrack: (String) -> Unit,
    onExportFormat: (PlaylistPortabilityFormat) -> Unit,
    onDeletePlaylist: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(playlist.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onPlayAll, enabled = tracks.isNotEmpty(), modifier = Modifier.weight(1f)) { Text("Play All") }
                FilledTonalButton(onClick = onShuffleAll, enabled = tracks.isNotEmpty(), modifier = Modifier.weight(1f)) { Text("Shuffle") }
                IconButton(onClick = onDeletePlaylist) { Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error) }
            }
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PlaylistPortabilityFormat.entries.forEach { fmt ->
                    FilterChip(
                        selected = false,
                        onClick = { onExportFormat(fmt) },
                        label = { Text("Export ${fmt.name}") },
                    )
                }
            }
            LazyColumn(modifier = Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tracks, key = { it.uri }) { t ->
                    LastWaveTrackRow(
                        track = t,
                        isPlayingCurrent = t.uri == currentTrackUri,
                        isLiked = t.uri in favorites,
                        onClick = { onPlayTrack(t) },
                        onMoreClick = { onRemoveTrack(t.uri) },
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

// ── M3U / CSV / JSON / CShare Portability Import & Export Sheet ──────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistPortabilitySheet(
    playlists: List<PlaylistEntity>,
    onExportPlaylist: suspend (Long, PlaylistPortabilityFormat) -> String,
    onImportPlaylist: suspend (String, String?, PlaylistPortabilityFormat?) -> Result<*>,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedPlaylistId by remember { mutableStateOf(playlists.firstOrNull()?.id) }
    var selectedFormat by remember { mutableStateOf(PlaylistPortabilityFormat.M3U) }
    var exportedText by remember { mutableStateOf("") }
    var importRaw by remember { mutableStateOf("") }
    var importName by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Playlist Portability (M3U / CSV / JSON / CShare)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)

            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PlaylistPortabilityFormat.entries.forEach { fmt ->
                    FilterChip(
                        selected = selectedFormat == fmt,
                        onClick = { selectedFormat = fmt },
                        label = { Text(fmt.name) },
                    )
                }
            }

            if (playlists.isNotEmpty()) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    playlists.forEach { pl ->
                        FilterChip(
                            selected = selectedPlaylistId == pl.id,
                            onClick = { selectedPlaylistId = pl.id },
                            label = { Text(pl.name) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val id = selectedPlaylistId ?: return@Button
                            scope.launch {
                                exportedText = onExportPlaylist(id, selectedFormat)
                                statusMsg = "Exported ${selectedFormat.name} (${exportedText.length} chars)"
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.FileUpload, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export")
                    }
                    if (exportedText.isNotBlank()) {
                        OutlinedButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("LastWave Export", exportedText))
                            Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            HorizontalDivider()

            OutlinedTextField(
                value = importName,
                onValueChange = { importName = it },
                placeholder = { Text("Imported playlist name (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = importRaw,
                onValueChange = { importRaw = it },
                placeholder = { Text("Paste M3U, CSV, JSON, or CShare payload here...") },
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    scope.launch {
                        val res = onImportPlaylist(importRaw, importName.takeIf { it.isNotBlank() }, null)
                        statusMsg = if (res.isSuccess) "Imported successfully!" else "Import failed: ${res.exceptionOrNull()?.message}"
                    }
                },
                enabled = importRaw.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.FileDownload, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import Payload")
            }

            statusMsg?.let {
                Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}
