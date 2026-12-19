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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.auralis.studio.core.database.DownloadEntity
import dev.auralis.studio.core.database.DownloadStatus
import dev.auralis.studio.core.database.PlaylistEntity
import dev.auralis.studio.core.model.ListeningStatsSummary
import dev.auralis.studio.core.model.PlaylistPortabilityFormat
import dev.auralis.studio.core.model.SmartPlaylistPreset
import dev.auralis.studio.core.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

private enum class CubicSongsChip(val label: String) {
    ALL("All"),
    FAVORITES("Favorites"),
    DOWNLOADED("Downloaded"),
    MY_TOP("My Top"),
    ON_DEVICE("On Device"),
}

private enum class CubicSongSort(val label: String) {
    TITLE("Title"),
    ARTIST("Artist"),
    DURATION("Duration"),
    DATE_ADDED("Date Added"),
}

@Composable
fun CubicSongsTab(
    tracks: List<Track>,
    favorites: Set<String>,
    downloads: List<DownloadEntity>,
    listeningStats: ListeningStatsSummary,
    playlists: List<PlaylistEntity>,
    currentTrack: Track?,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Long, String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDeleteDownloaded: (Track) -> Unit,
    onShuffleAll: (List<Track>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCubicPalette.current
    var activeChip by remember { mutableStateOf(CubicSongsChip.ALL) }
    var sortBy by remember { mutableStateOf(CubicSongSort.TITLE) }
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var addToPlaylistTrack by remember { mutableStateOf<Track?>(null) }

    val downloadedUris = remember(downloads) {
        downloads.filter { it.status == DownloadStatus.COMPLETED.name }
            .flatMap { listOf(it.trackUri, it.destinationPath) }
            .filter { it.isNotBlank() }
            .toSet()
    }

    val folderGroups = remember(tracks) {
        tracks.groupBy { track ->
            val raw = track.uri.substringBeforeLast('/', "")
            raw.substringAfterLast('/', "Device Music").ifBlank { "Device Music" }
        }
    }

    val filtered = remember(tracks, activeChip, sortBy, favorites, downloadedUris, listeningStats, selectedFolder) {
        val base = when (activeChip) {
            CubicSongsChip.ALL -> tracks
            CubicSongsChip.FAVORITES -> tracks.filter { it.uri in favorites }
            CubicSongsChip.DOWNLOADED -> tracks.filter { it.uri in downloadedUris }
            CubicSongsChip.MY_TOP -> {
                val counts = listeningStats.topTracks.associate { it.trackUri to it.playCount }
                tracks.sortedByDescending { counts[it.uri] ?: 0 }
            }
            CubicSongsChip.ON_DEVICE -> {
                if (selectedFolder != null) folderGroups[selectedFolder].orEmpty() else tracks
            }
        }
        when (sortBy) {
            CubicSongSort.TITLE -> base.sortedBy { it.title.lowercase() }
            CubicSongSort.ARTIST -> base.sortedBy { it.artist.lowercase() }
            CubicSongSort.DURATION -> base.sortedByDescending { it.durationMs }
            CubicSongSort.DATE_ADDED -> base.sortedByDescending { it.dateAddedSeconds }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Chips: All | Favorites | Downloaded | My Top | On Device
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CubicSongsChip.entries.forEach { chip ->
                FilterChip(
                    selected = activeChip == chip,
                    onClick = {
                        activeChip = chip
                        if (chip != CubicSongsChip.ON_DEVICE) selectedFolder = null
                    },
                    label = { Text(chip.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accent,
                        selectedLabelColor = palette.onAccent,
                        containerColor = palette.background2,
                        labelColor = palette.textSecondary,
                    ),
                )
            }
        }

        if (activeChip == CubicSongsChip.ON_DEVICE && folderGroups.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = selectedFolder == null,
                    onClick = { selectedFolder = null },
                    leadingIcon = { Icon(Icons.Rounded.Folder, null, modifier = Modifier.size(15.dp)) },
                    label = { Text("All Folders (${folderGroups.size})") },
                )
                folderGroups.keys.sorted().forEach { folder ->
                    FilterChip(
                        selected = selectedFolder == folder,
                        onClick = { selectedFolder = folder },
                        leadingIcon = { Icon(Icons.Rounded.Folder, null, modifier = Modifier.size(15.dp)) },
                        label = { Text("$folder (${folderGroups[folder]?.size ?: 0})") },
                    )
                }
            }
        }

        // Toolbar: count, sort, shuffle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "${filtered.size} songs",
                style = MaterialTheme.typography.labelLarge,
                color = palette.textSecondary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                var sortMenuOpen by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(
                        onClick = { sortMenuOpen = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.Rounded.Sort, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(sortBy.label, style = MaterialTheme.typography.labelMedium)
                    }
                    DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                        CubicSongSort.entries.forEach { s ->
                            DropdownMenuItem(
                                text = { Text(s.label) },
                                onClick = {
                                    sortBy = s
                                    sortMenuOpen = false
                                },
                            )
                        }
                    }
                }
                Button(
                    onClick = { if (filtered.isNotEmpty()) onShuffleAll(filtered) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Shuffle", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(filtered, key = { it.uri }) { track ->
                CubicTrackRow(
                    track = track,
                    isActive = currentTrack?.uri == track.uri,
                    isFavorite = track.uri in favorites,
                    isDownloaded = track.uri in downloadedUris,
                    onClick = { onPlayTrack(track, filtered) },
                    onToggleFavorite = { onToggleFavorite(track.uri) },
                    onPlayNext = { onPlayNext(track) },
                    onAddToQueue = { onAddToQueue(track) },
                    onAddToPlaylist = { addToPlaylistTrack = track },
                    onDeleteDownload = if (track.uri in downloadedUris) ({ onDeleteDownloaded(track) }) else null,
                )
            }
        }
    }

    addToPlaylistTrack?.let { target ->
        AlertDialog(
            onDismissRequest = { addToPlaylistTrack = null },
            title = { Text("Add to Playlist") },
            text = {
                if (playlists.isEmpty()) {
                    Text("No playlists yet. Create one in the Playlists tab.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        playlists.forEach { pl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.background2)
                                    .clickable {
                                        onAddToPlaylist(pl.id, target.uri)
                                        addToPlaylistTrack = null
                                    }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, null, tint = palette.accent)
                                Spacer(Modifier.width(10.dp))
                                Text(pl.name, style = MaterialTheme.typography.titleSmall, color = palette.text)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { addToPlaylistTrack = null }) { Text("Close") }
            },
        )
    }
}

@Composable
fun CubicTrackRow(
    track: Track,
    isActive: Boolean,
    isFavorite: Boolean,
    isDownloaded: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDeleteDownload: (() -> Unit)? = null,
) {
    val palette = LocalCubicPalette.current
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .cubicSectionCard(16.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CubicThumbnail(
            artworkUri = track.artworkUri,
            contentDescription = track.title,
            size = 54.dp,
            cornerRadius = 16.dp,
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isDownloaded) {
                    Icon(
                        Icons.Rounded.DownloadDone,
                        contentDescription = "Downloaded",
                        tint = Color(0xFF34D399),
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = "${track.artist.ifBlank { "Unknown Artist" }} · ${formatDurationMs(track.durationMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Favorite",
                tint = if (isFavorite) palette.accent else palette.textSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
        Box {
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.MoreVert, "More", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("Play Next") },
                    onClick = {
                        menuOpen = false
                        onPlayNext()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Add to Queue") },
                    onClick = {
                        menuOpen = false
                        onAddToQueue()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Add to Playlist") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null) },
                    onClick = {
                        menuOpen = false
                        onAddToPlaylist()
                    },
                )
                if (onDeleteDownload != null) {
                    DropdownMenuItem(
                        text = { Text("Delete Download", color = palette.red) },
                        leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = palette.red) },
                        onClick = {
                            menuOpen = false
                            onDeleteDownload()
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun CubicArtistsTab(
    tracks: List<Track>,
    favorites: Set<String>,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleFavorite: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCubicPalette.current
    val artists = remember(tracks) {
        tracks.groupBy { it.artist.ifBlank { "Unknown Artist" } }
            .entries
            .sortedBy { it.key.lowercase() }
            .map { (name, items) -> name to items }
    }
    var selectedArtist by remember { mutableStateOf<String?>(null) }

    if (selectedArtist != null) {
        val artistTracks = artists.firstOrNull { it.first == selectedArtist }?.second.orEmpty()
        Column(modifier = modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { selectedArtist = null }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = palette.text)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(selectedArtist.orEmpty(), style = MaterialTheme.typography.titleLarge, color = palette.text)
                    Text("${artistTracks.size} tracks", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                }
                Button(
                    onClick = { if (artistTracks.isNotEmpty()) onPlayTrack(artistTracks.first(), artistTracks) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Play")
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(artistTracks, key = { it.uri }) { t ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .cubicSectionCard(16.dp)
                            .clickable { onPlayTrack(t, artistTracks) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CubicThumbnail(t.artworkUri, t.title, size = 50.dp, cornerRadius = 14.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(t.title, style = MaterialTheme.typography.titleSmall, color = palette.text, maxLines = 1)
                            Text("${t.album.ifBlank { "Single" }} · ${formatDurationMs(t.durationMs)}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 1)
                        }
                        IconButton(onClick = { onToggleFavorite(t.uri) }) {
                            Icon(
                                if (t.uri in favorites) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                null,
                                tint = if (t.uri in favorites) palette.accent else palette.textSecondary,
                            )
                        }
                    }
                }
            }
        }
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(artists, key = { it.first }) { (name, items) ->
            Column(
                modifier = Modifier
                    .cubicSectionCard(18.dp)
                    .clickable { selectedArtist = name }
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val art = items.firstNotNullOfOrNull { it.artworkUri }
                if (art != null) {
                    CubicThumbnail(art, name, size = 112.dp, cornerRadius = 56.dp)
                } else {
                    Box(
                        modifier = Modifier
                            .size(112.dp)
                            .clip(RoundedCornerShape(56.dp))
                            .background(palette.background2),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Person, null, tint = palette.accent, modifier = Modifier.size(44.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(name, style = MaterialTheme.typography.titleSmall, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${items.size} songs", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            }
        }
    }
}

@Composable
fun CubicAlbumsTab(
    tracks: List<Track>,
    onPlayTrack: (Track, List<Track>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCubicPalette.current
    val albums = remember(tracks) {
        tracks.groupBy { it.album.ifBlank { "Singles & Loose Tracks" } }
            .entries
            .sortedBy { it.key.lowercase() }
            .map { (name, items) -> name to items }
    }
    var selectedAlbum by remember { mutableStateOf<String?>(null) }

    if (selectedAlbum != null) {
        val albumTracks = albums.firstOrNull { it.first == selectedAlbum }?.second.orEmpty()
        Column(modifier = modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { selectedAlbum = null }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = palette.text)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(selectedAlbum.orEmpty(), style = MaterialTheme.typography.titleLarge, color = palette.text, maxLines = 1)
                    Text("${albumTracks.size} tracks", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                }
                Button(
                    onClick = { if (albumTracks.isNotEmpty()) onPlayTrack(albumTracks.first(), albumTracks) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Play All")
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(albumTracks, key = { it.uri }) { t ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .cubicSectionCard(16.dp)
                            .clickable { onPlayTrack(t, albumTracks) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CubicThumbnail(t.artworkUri, t.title, size = 50.dp, cornerRadius = 14.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(t.title, style = MaterialTheme.typography.titleSmall, color = palette.text, maxLines = 1)
                            Text("${t.artist} · ${formatDurationMs(t.durationMs)}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 1)
                        }
                    }
                }
            }
        }
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(albums, key = { it.first }) { (name, items) ->
            Column(
                modifier = Modifier
                    .cubicSectionCard(18.dp)
                    .clickable { selectedAlbum = name }
                    .padding(10.dp),
            ) {
                val art = items.firstNotNullOfOrNull { it.artworkUri }
                if (art != null) {
                    CubicThumbnail(art, name, size = 140.dp, cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth())
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.background2),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Album, null, tint = palette.accent, modifier = Modifier.size(48.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(name, style = MaterialTheme.typography.titleSmall, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = "${items.firstOrNull()?.artist ?: "Various"} · ${items.size} tracks",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun CubicPlaylistsTab(
    playlists: List<PlaylistEntity>,
    smartPlaylists: List<SmartPlaylistPreset>,
    tracks: List<Track>,
    playlistTracksProvider: (Long) -> Flow<List<String>>,
    savedOnlineTracks: Map<String, Track> = emptyMap(),
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (PlaylistEntity) -> Unit,
    onRemovePlaylistTrack: (Long, String) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onPlaySmartPlaylist: (SmartPlaylistPreset, Boolean) -> Unit,
    onExportPlaylist: suspend (Long, PlaylistPortabilityFormat) -> String,
    onImportPlaylist: suspend (String, String?, PlaylistPortabilityFormat?) -> Result<*>,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCubicPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sortAlpha by remember { mutableStateOf(true) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var selectedPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var newPlaylistName by remember { mutableStateOf("") }
    var importPayload by remember { mutableStateOf("") }

    val sortedPlaylists = remember(playlists, sortAlpha) {
        if (sortAlpha) playlists.sortedBy { it.name.lowercase() }
        else playlists.sortedByDescending { it.createdAt }
    }

    selectedPlaylist?.let { activePl ->
        val uris by playlistTracksProvider(activePl.id).collectAsStateWithLifecycle(initialValue = emptyList())
        val byUri = remember(tracks) { tracks.associateBy { it.uri } }
        val plTracks = remember(uris, byUri, savedOnlineTracks) {
            uris.mapNotNull { byUri[it] ?: savedOnlineTracks[it] }
        }

        Column(modifier = modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { selectedPlaylist = null }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = palette.text)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(activePl.name, style = MaterialTheme.typography.titleLarge, color = palette.text)
                    Text("${plTracks.size} tracks", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                }
                IconButton(onClick = {
                    scope.launch {
                        val cshare = onExportPlaylist(activePl.id, PlaylistPortabilityFormat.CSHARE)
                        copyToClipboard(context, "CShare Code", cshare)
                    }
                }) {
                    Icon(Icons.Rounded.QrCode2, "Export CShare", tint = palette.accent)
                }
                Button(
                    onClick = { if (plTracks.isNotEmpty()) onPlayTrack(plTracks.first(), plTracks) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                ) {
                    Text("Play")
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(plTracks, key = { it.uri }) { t ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .cubicSectionCard(16.dp)
                            .clickable { onPlayTrack(t, plTracks) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CubicThumbnail(t.artworkUri, t.title, size = 48.dp, cornerRadius = 12.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(t.title, style = MaterialTheme.typography.titleSmall, color = palette.text, maxLines = 1)
                            Text(t.artist, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 1)
                        }
                        IconButton(onClick = { onRemovePlaylistTrack(activePl.id, t.uri) }) {
                            Icon(Icons.Rounded.Delete, "Remove", tint = palette.textSecondary)
                        }
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { showCreateDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Playlist", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = { showImportDialog = true }) {
                    Icon(Icons.Rounded.QrCode2, null, modifier = Modifier.size(16.dp), tint = palette.accent)
                    Spacer(Modifier.width(4.dp))
                    Text("Import CShare/CSV")
                }
                IconButton(onClick = { sortAlpha = !sortAlpha }) {
                    Icon(Icons.Rounded.Sort, "Sort", tint = palette.text)
                }
            }
        }

        if (smartPlaylists.isNotEmpty()) {
            item {
                Text("Auto Smart Mixes", style = MaterialTheme.typography.titleMedium, color = palette.text)
            }
            items(smartPlaylists, key = { "smart_${it.id}" }) { preset ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .cubicSectionCard(16.dp)
                        .clickable { onPlaySmartPlaylist(preset, false) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, null, tint = palette.accent, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(preset.title, style = MaterialTheme.typography.titleSmall, color = palette.text)
                        Text("${preset.subtitle} · ${preset.trackCount} tracks", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                    }
                    IconButton(onClick = { onPlaySmartPlaylist(preset, true) }) {
                        Icon(Icons.Rounded.Shuffle, "Shuffle", tint = palette.textSecondary)
                    }
                }
            }
        }

        item {
            Text("Your Playlists (${sortedPlaylists.size})", style = MaterialTheme.typography.titleMedium, color = palette.text)
        }

        items(sortedPlaylists, key = { it.id }) { pl ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .cubicSectionCard(16.dp)
                    .clickable { selectedPlaylist = pl }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, null, tint = palette.accent)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(pl.name, style = MaterialTheme.typography.titleSmall, color = palette.text)
                    Text(pl.description.ifBlank { "Tap to view or share via CShare / CSV" }, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 1)
                }
                IconButton(onClick = {
                    scope.launch {
                        val csv = onExportPlaylist(pl.id, PlaylistPortabilityFormat.CSV)
                        copyToClipboard(context, "${pl.name} CSV", csv)
                    }
                }) {
                    Icon(Icons.Rounded.QrCode2, "Export", tint = palette.accent)
                }
                IconButton(onClick = { onDeletePlaylist(pl) }) {
                    Icon(Icons.Rounded.Delete, "Delete", tint = palette.textSecondary)
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create Playlist") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPlaylistName.isNotBlank()) {
                            onCreatePlaylist(newPlaylistName)
                            newPlaylistName = ""
                            showCreateDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import CShare / CSV / M3U") },
            text = {
                OutlinedTextField(
                    value = importPayload,
                    onValueChange = { importPayload = it },
                    label = { Text("Paste LYRUNE-PL1:... or CSV content") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            onImportPlaylist(importPayload, null, null)
                            importPayload = ""
                            showImportDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                ) {
                    Text("Import")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
            },
        )
    }
}
