package dev.auralis.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import coil.compose.AsyncImage
import dev.auralis.studio.R
import dev.auralis.studio.core.database.DownloadEntity
import dev.auralis.studio.core.database.DownloadStatus
import dev.auralis.studio.core.database.PlaylistEntity
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.online.DownloadQuality
import dev.auralis.studio.online.UnifiedTrack
import dev.auralis.studio.library.RecordingDownloadMatcher
import dev.auralis.studio.ui.components.GlassCard
import dev.auralis.studio.ui.components.TrackRow

private val GENERAL_MUSIC_CATEGORIES = listOf(
    "Top Hits" to R.string.genre_top_hits,
    "Pop" to R.string.genre_pop,
    "Arabic Pop" to R.string.genre_arabic_pop,
    "Hip-Hop" to R.string.genre_hip_hop,
    "Rock" to R.string.genre_rock,
    "Acoustic" to R.string.genre_acoustic,
    "Lo-Fi" to R.string.genre_lofi,
    "Electronic" to R.string.genre_edm,
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    query: String,
    results: List<Track>,
    favorites: Set<String>,
    playlists: List<PlaylistEntity>,
    onlineResults: List<UnifiedTrack>,
    isSearchingOnline: Boolean,
    isSearchingOnlineMore: Boolean = false,
    hasMoreOnline: Boolean = true,
    onLoadMoreOnline: () -> Unit = {},
    onlinePlaylists: List<dev.auralis.studio.online.OnlinePlaylist> = emptyList(),
    isSearchingPlaylists: Boolean = false,
    onSearchPlaylists: (String) -> Unit = {},
    onPlayPlaylist: (dev.auralis.studio.online.OnlinePlaylist, Int, Boolean) -> Unit = { _, _, _ -> },
    onFetchPlaylistTracks: suspend (String) -> List<dev.auralis.studio.online.OnlineTrack> = { emptyList() },
    providerFailures: Int = 0,
    recentSearches: List<String> = emptyList(),
    downloads: List<DownloadEntity> = emptyList(),
    onQueryChange: (String) -> Unit,
    onSearchOnline: (String) -> Unit,
    onCommitSearch: (String) -> Unit = {},
    onClearRecentSearches: () -> Unit = {},
    onRemoveRecentSearch: (String) -> Unit = {},
    onPlay: (Track, List<Track>) -> Unit,
    onPlayOnline: (UnifiedTrack) -> Unit,
    onDownloadOnline: (UnifiedTrack) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Long, String) -> Unit,
    currentTrack: Track? = null,
    mediaResolver: dev.auralis.studio.resolver.api.MediaResolver? = null,
    onEnqueueResolverDownload: (dev.auralis.studio.resolver.api.ResolverDownloadDescriptor) -> Unit = {},
    youtubeApiKey: String = "",
    onSaveYoutubeApiKey: (String) -> Unit = {},
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedOnlineCategory by remember { mutableIntStateOf(0) } // 0: Tracks, 1: Playlists
    var selectedPlaylistForDetail by remember { mutableStateOf<dev.auralis.studio.online.OnlinePlaylist?>(null) }
    var sourceSheetTrack by remember { mutableStateOf<UnifiedTrack?>(null) }
    var inspectingSource by remember { mutableStateOf<dev.auralis.studio.online.RecordingSource?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showApiKeyGuideDialog by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme

    if (showApiKeyGuideDialog) {
        YouTubeApiKeyGuideDialog(
            currentApiKey = youtubeApiKey,
            onSaveApiKey = onSaveYoutubeApiKey,
            onDismiss = { showApiKeyGuideDialog = false },
        )
    }

    if (showImportDialog && mediaResolver != null) {
        dev.auralis.studio.ui.components.ImportFromLinkDialog(
            resolver = mediaResolver,
            onDismiss = { showImportDialog = false },
            onEnqueueDownload = onEnqueueResolverDownload,
        )
    }

    if (inspectingSource != null && mediaResolver != null) {
        dev.auralis.studio.ui.components.SourceInspectionBottomSheet(
            source = inspectingSource!!,
            resolver = mediaResolver,
            onDismiss = { inspectingSource = null },
            onEnqueueDownload = onEnqueueResolverDownload,
        )
    }

    Column(modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, top = 16.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = colors.onBackground,
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    stringResource(R.string.search),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showApiKeyGuideDialog = true }) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = "YouTube API Key & Guide",
                        tint = if (youtubeApiKey.isNotBlank()) colors.primary else colors.onSurfaceVariant,
                    )
                }
                if (mediaResolver != null) {
                    IconButton(
                        onClick = { showImportDialog = true },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Link,
                            contentDescription = stringResource(R.string.import_from_link),
                            tint = colors.primary,
                        )
                    }
                }
            }
        }

        // Clean Natural Search Input Bar
        OutlinedTextField(
            value = query,
            onValueChange = {
                onQueryChange(it)
                if (selectedTab == 1) {
                    if (it.isBlank()) {
                        if (selectedOnlineCategory == 1) onSearchPlaylists("") else onSearchOnline("")
                    } else if (it.trim().length >= 2) {
                        if (selectedOnlineCategory == 1) {
                            onSearchPlaylists(it)
                        } else {
                            onSearchOnline(it)
                        }
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            placeholder = {
                Text(
                    if (selectedTab == 0) stringResource(R.string.search_hint)
                    else if (selectedOnlineCategory == 1) stringResource(R.string.search_playlists_hint)
                    else stringResource(R.string.search_online_hint)
                )
            },
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = null, tint = colors.primary)
            },
            trailingIcon = {
                if (query.isNotBlank()) {
                    IconButton(onClick = {
                        onQueryChange("")
                        if (selectedOnlineCategory == 1) onSearchPlaylists("") else onSearchOnline("")
                    }) {
                        Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.clear), tint = colors.onSurfaceVariant)
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    onCommitSearch(query)
                    if (query.isNotBlank()) {
                        if (selectedOnlineCategory == 1) {
                            onSearchPlaylists(query)
                        } else {
                            onSearchOnline(query)
                        }
                    }
                }
            ),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.primary,
                unfocusedBorderColor = colors.outline.copy(alpha = 0.4f),
                focusedContainerColor = colors.surfaceVariant.copy(alpha = 0.5f),
                unfocusedContainerColor = colors.surfaceVariant.copy(alpha = 0.3f),
                focusedTextColor = colors.onSurface,
                unfocusedTextColor = colors.onSurface,
            ),
        )

        Spacer(Modifier.height(6.dp))

        // High-Contrast Segmented Tabs: Local Library vs Free Online Search & Download
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Local Tab
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (selectedTab == 0) colors.primary else colors.surfaceVariant.copy(alpha = 0.85f))
                    .clickable { selectedTab = 0 }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.on_device_count, results.size),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium,
                    color = if (selectedTab == 0) colors.onPrimary else colors.onSurface,
                )
            }

            // Online Search & Download Tab
            Box(
                modifier = Modifier
                    .weight(1.3f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (selectedTab == 1) colors.primary else colors.surfaceVariant.copy(alpha = 0.85f))
                    .clickable {
                        selectedTab = 1
                        if (query.isNotBlank()) {
                            if (selectedOnlineCategory == 1) {
                                onSearchPlaylists(query)
                            } else {
                                onSearchOnline(query)
                            }
                        }
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.CloudDownload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (selectedTab == 1) colors.onPrimary else colors.primary,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.search_download_online),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium,
                        color = if (selectedTab == 1) colors.onPrimary else colors.onSurface,
                    )
                }
            }
        }

        // Online Sub-Category Filter Chips: [ Tracks | Playlists ]
        if (selectedTab == 1) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val tracksActive = selectedOnlineCategory == 0
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (tracksActive) colors.primary else colors.surfaceVariant.copy(alpha = 0.7f))
                        .clickable {
                            selectedOnlineCategory = 0
                            if (query.isNotBlank()) onSearchOnline(query)
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (tracksActive) colors.onPrimary else colors.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.online_filter_tracks),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (tracksActive) FontWeight.Bold else FontWeight.Medium,
                            color = if (tracksActive) colors.onPrimary else colors.onSurface,
                        )
                    }
                }

                val playlistsActive = selectedOnlineCategory == 1
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (playlistsActive) colors.primary else colors.surfaceVariant.copy(alpha = 0.7f))
                        .clickable {
                            selectedOnlineCategory = 1
                            if (query.isNotBlank()) onSearchPlaylists(query)
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = if (playlistsActive) colors.onPrimary else colors.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.online_filter_playlists),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (playlistsActive) FontWeight.Bold else FontWeight.Medium,
                            color = if (playlistsActive) colors.onPrimary else colors.onSurface,
                        )
                    }
                }
            }

            // Genre tags (when in Tracks mode)
            if (selectedOnlineCategory == 0) {
                Spacer(Modifier.height(6.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(GENERAL_MUSIC_CATEGORIES) { (searchKeyword, labelResource) ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.surfaceVariant.copy(alpha = 0.8f))
                                .clickable {
                                    onQueryChange(searchKeyword)
                                    onSearchOnline(searchKeyword)
                                    onCommitSearch(searchKeyword)
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(labelResource),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primary,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Tab Content
        if (selectedTab == 0) {
            // Local Library Search
            if (query.isBlank()) {
                // Empty state: Show Recent Searches if available
                if (recentSearches.isNotEmpty()) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.History,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    stringResource(R.string.recent_searches),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onSurface,
                                )
                            }
                            TextButton(onClick = onClearRecentSearches) {
                                Text(
                                    stringResource(R.string.clear_all),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.primary,
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            recentSearches.forEach { searchItem ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.surfaceVariant.copy(alpha = 0.65f))
                                        .clickable {
                                            onQueryChange(searchItem)
                                            onCommitSearch(searchItem)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(searchItem, style = MaterialTheme.typography.bodySmall, color = colors.onSurface)
                                        Spacer(Modifier.width(6.dp))
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = stringResource(R.string.delete),
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clickable { onRemoveRecentSearch(searchItem) },
                                            tint = colors.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                val completedDownloads = downloads.filter { it.status == dev.auralis.studio.core.database.DownloadStatus.COMPLETED.name }
                if (completedDownloads.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        ) {
                            Icon(
                                Icons.Default.CloudDownload,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                stringResource(R.string.recent_downloads),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        completedDownloads.take(5).forEach { dl ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surfaceVariant.copy(alpha = 0.4f))
                                    .clickable {
                                        if (dl.trackUri.isNotBlank()) {
                                            val dummyTrack = Track(
                                                id = dl.id,
                                                uri = dl.trackUri,
                                                title = dl.title,
                                                artist = dl.artist,
                                                album = dl.album,
                                                durationMs = dl.durationMs,
                                                displayName = dl.fileName,
                                                sizeBytes = dl.bytesDownloaded,
                                                dateAddedSeconds = dl.completedAt,
                                            )
                                            onPlay(dummyTrack, listOf(dummyTrack))
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            dl.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            dl.artist,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Icon(
                                        Icons.Default.PlayArrow,
                                        contentDescription = stringResource(R.string.play),
                                        tint = colors.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                }

                if (recentSearches.isEmpty() && completedDownloads.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            stringResource(R.string.search_empty),
                            color = colors.onBackground.copy(alpha = 0.65f),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            } else if (results.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        stringResource(R.string.no_results),
                        color = colors.onBackground.copy(alpha = 0.65f),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = {
                            selectedTab = 1
                            onSearchOnline(query)
                        },
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.search_online_for, query))
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(results, key = Track::uri) { track ->
                        TrackRow(
                            track = track,
                            isPlaying = currentTrack?.uri == track.uri,
                            isFavorite = track.uri in favorites,
                            playlists = playlists,
                            onPlay = { onPlay(track, results) },
                            onToggleFavorite = { onToggleFavorite(track.uri) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onAddToPlaylist = { onAddToPlaylist(it, track.uri) },
                            maxTitleLines = 3,
                        )
                    }
                }
            }
        } else {
            // Online General Music Search & Download
            if (selectedOnlineCategory == 1) {
                // Playlists Search View
                if (isSearchingPlaylists && onlinePlaylists.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = colors.primary)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                stringResource(R.string.searching),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                } else if (onlinePlaylists.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.AutoMirrored.Filled.PlaylistPlay,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(56.dp),
                            )
                            Spacer(Modifier.height(16.dp))
                            Text(
                                if (query.isBlank()) stringResource(R.string.search_playlists_hint)
                                else stringResource(R.string.no_playlists_found),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onBackground.copy(alpha = 0.75f),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        if (isSearchingPlaylists) {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 2.dp)
                                    .height(2.dp),
                                color = colors.primary,
                                trackColor = colors.surfaceVariant,
                            )
                        }
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(onlinePlaylists, key = { "pl_${it.id}" }) { playlist ->
                                OnlinePlaylistCard(
                                    playlist = playlist,
                                    onClick = {
                                        if (query.isNotBlank()) onCommitSearch(query)
                                        selectedPlaylistForDetail = playlist
                                    },
                                )
                            }
                        }
                    }
                }
            } else if (isSearchingOnline && onlineResults.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = colors.primary)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            stringResource(R.string.searching),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            } else if (onlineResults.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.Explore,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(56.dp),
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            if (query.isBlank()) stringResource(R.string.online_search_empty)
                            else stringResource(R.string.online_no_results, query),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onBackground.copy(alpha = 0.75f),
                            textAlign = TextAlign.Center,
                        )
                        if (query.isNotBlank()) {
                            Spacer(Modifier.height(12.dp))
                            androidx.compose.material3.FilledTonalButton(
                                onClick = { onSearchOnline(query) },
                            ) {
                                Text(stringResource(R.string.retry_search))
                            }
                        }
                    }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    if (isSearchingOnline) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 2.dp)
                                .height(2.dp),
                            color = colors.primary,
                            trackColor = colors.surfaceVariant,
                        )
                    }

                    val onlineListState = rememberLazyListState()
                    val shouldLoadMore by remember(onlineResults.size, isSearchingOnline, isSearchingOnlineMore, hasMoreOnline) {
                        derivedStateOf {
                            val totalCount = onlineResults.size
                            val lastVisible = onlineListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                            hasMoreOnline && totalCount > 0 && !isSearchingOnline && !isSearchingOnlineMore && lastVisible >= totalCount - 4
                        }
                    }

                    LaunchedEffect(shouldLoadMore) {
                        if (shouldLoadMore) {
                            onLoadMoreOnline()
                        }
                    }

                    LazyColumn(
                        state = onlineListState,
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(onlineResults, key = { "online:${it.uiKey}" }) { onlineTrack ->
                            val downloadStatus = RecordingDownloadMatcher.status(onlineTrack, downloads)
                            OnlineTrackCard(
                                track = onlineTrack,
                                downloadStatus = downloadStatus,
                                onPlay = {
                                    if (query.isNotBlank()) onCommitSearch(query)
                                    onPlayOnline(onlineTrack)
                                },
                                onDownload = {
                                    if (query.isNotBlank()) onCommitSearch(query)
                                    onDownloadOnline(onlineTrack)
                                },
                                onSources = { sourceSheetTrack = onlineTrack },
                            )
                        }

                        if (isSearchingOnlineMore) {
                            item(key = "online_loading_more") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = colors.primary,
                                        )
                                        Text(
                                            stringResource(R.string.loading_more),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    sourceSheetTrack?.let { unified ->
        ModalBottomSheet(onDismissRequest = { sourceSheetTrack = null }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text(stringResource(R.string.available_sources), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                unified.sources.forEach { source ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                inspectingSource = source
                                sourceSheetTrack = null
                            }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(source.provider.replaceFirstChar(Char::uppercase), fontWeight = FontWeight.SemiBold)
                            Text(
                                when {
                                    source.isLocal -> stringResource(R.string.on_device_count, 1)
                                    source.isDownloadableFullTrack -> stringResource(R.string.full_download)
                                    source.playbackCapability == dev.auralis.studio.online.PlaybackCapability.FULL_STREAM -> stringResource(R.string.full_stream)
                                    source.playbackCapability == dev.auralis.studio.online.PlaybackCapability.PREVIEW -> stringResource(R.string.preview_available)
                                    else -> "Inspect source with LRR"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        source.qualityLabel?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    selectedPlaylistForDetail?.let { playlist ->
        PlaylistDetailBottomSheet(
            playlist = playlist,
            onDismiss = { selectedPlaylistForDetail = null },
            onPlayAll = {
                onPlayPlaylist(playlist, 0, false)
                selectedPlaylistForDetail = null
            },
            onShuffle = {
                onPlayPlaylist(playlist, 0, true)
                selectedPlaylistForDetail = null
            },
            onPlayTrackAtIndex = { index ->
                onPlayPlaylist(playlist, index, false)
                selectedPlaylistForDetail = null
            },
            onFetchTracks = onFetchPlaylistTracks,
        )
    }
}

@Composable
fun OnlinePlaylistCard(
    playlist: dev.auralis.studio.online.OnlinePlaylist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(12.dp)),
            ) {
                AsyncImage(
                    model = playlist.artworkUrl,
                    contentDescription = playlist.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = playlist.author,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (playlist.trackCount > 0) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.primary.copy(alpha = 0.15f),
                        ) {
                            Text(
                                text = "${playlist.trackCount} tracks",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.primary,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailBottomSheet(
    playlist: dev.auralis.studio.online.OnlinePlaylist,
    onDismiss: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onPlayTrackAtIndex: (Int) -> Unit,
    onFetchTracks: suspend (String) -> List<dev.auralis.studio.online.OnlineTrack>,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val colors = MaterialTheme.colorScheme
    var tracks by remember { mutableStateOf<List<dev.auralis.studio.online.OnlineTrack>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    androidx.compose.runtime.LaunchedEffect(playlist.id) {
        isLoading = true
        tracks = onFetchTracks(playlist.id)
        isLoading = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface.copy(alpha = 0.96f),
        tonalElevation = 6.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            // Header: Artwork + Title + Author + Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(90.dp)
                        .clip(RoundedCornerShape(14.dp)),
                ) {
                    AsyncImage(
                        model = playlist.artworkUrl,
                        contentDescription = playlist.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = playlist.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = playlist.author,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (playlist.trackCount > 0 || tracks.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${if (tracks.isNotEmpty()) tracks.size else playlist.trackCount} tracks",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.primary,
                        )
                    }
                }
            }

            // Action Buttons: Play All + Shuffle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = onPlayAll,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    enabled = !isLoading && tracks.isNotEmpty(),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.play_all))
                }
                OutlinedButton(
                    onClick = onShuffle,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    enabled = !isLoading && tracks.isNotEmpty(),
                ) {
                    Icon(Icons.Default.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.shuffle))
                }
            }

            Spacer(Modifier.height(8.dp))

            // Track list
            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = colors.primary)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            stringResource(R.string.loading_playlist_tracks),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            } else if (tracks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(R.string.no_tracks_in_playlist),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(tracks, key = { idx, t -> "pl_${playlist.id}_${idx}_${t.id}" }) { index, track ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onPlayTrackAtIndex(index) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant,
                                    modifier = Modifier.width(28.dp),
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.width(4.dp))
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                ) {
                                    AsyncImage(
                                        model = track.artworkUrl,
                                        contentDescription = track.title,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = track.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (track.durationMs > 0) {
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = android.text.format.DateUtils.formatElapsedTime(track.durationMs / 1000),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnlineTrackCard(
    track: UnifiedTrack,
    downloadStatus: String? = null,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    onSources: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    GlassCard(Modifier.fillMaxWidth(), onClick = onPlay) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Artwork
            if (track.artworkUrl.isNotBlank()) {
                AsyncImage(
                    model = track.artworkUrl,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
            } else {
                Box(
                    Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.MusicNote, contentDescription = null, tint = colors.primary)
                }
            }

            Spacer(Modifier.width(12.dp))

            // Metadata
            Column(Modifier.weight(1f)) {
                Text(
                    track.title,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    lineHeight = 20.sp,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    listOf(track.artist, track.album, formatDuration(track.durationMs)).filter(String::isNotBlank).joinToString(" · "),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    when {
                        downloadStatus == DownloadStatus.COMPLETED.name -> stringResource(R.string.downloaded)
                        downloadStatus == DownloadStatus.DOWNLOADING.name -> stringResource(R.string.downloading)
                        track.isLocal -> stringResource(R.string.on_device_count, 1)
                        else -> stringResource(R.string.youtube_download_available)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (downloadStatus == DownloadStatus.COMPLETED.name) colors.primary else colors.primary.copy(alpha = 0.85f),
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }

            Spacer(Modifier.width(8.dp))

            // Quick Play Button
            FilledIconButton(
                onClick = onPlay,
                modifier = Modifier.size(40.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = stringResource(R.string.play), modifier = Modifier.size(22.dp))
            }

            Spacer(Modifier.width(6.dp))

            // Download Status / Action Button
            when (downloadStatus) {
                DownloadStatus.COMPLETED.name -> {
                    FilledIconButton(
                        onClick = onPlay,
                        modifier = Modifier.size(40.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = colors.primary.copy(alpha = 0.15f),
                            contentColor = colors.primary,
                        ),
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = stringResource(R.string.downloaded),
                            tint = colors.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                DownloadStatus.DOWNLOADING.name -> {
                    Box(
                        modifier = Modifier.size(40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = colors.primary,
                            strokeWidth = 2.dp,
                        )
                    }
                }
                DownloadStatus.FAILED.name -> {
                    FilledIconButton(
                        onClick = onDownload,
                        modifier = Modifier.size(40.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = colors.errorContainer,
                            contentColor = colors.onErrorContainer,
                        ),
                    ) {
                        Icon(
                            Icons.Default.ErrorOutline,
                            contentDescription = stringResource(R.string.download_failed),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                else -> {
                    FilledIconButton(
                        onClick = onDownload,
                        modifier = Modifier.size(40.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = colors.surfaceVariant,
                            contentColor = colors.onSurface,
                        ),
                    ) {
                        Icon(
                            Icons.Default.Download,
                            contentDescription = stringResource(R.string.download),
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun formatDuration(durationMs: Long): String {
    if (durationMs <= 0L) return ""
    val seconds = durationMs / 1_000L
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}

@Composable
fun YouTubeApiKeyGuideDialog(
    currentApiKey: String,
    onSaveApiKey: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var keyText by remember { mutableStateOf(currentApiKey) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Key,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.yt_api_guide_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Info banner: Works without API key
                Surface(
                    color = colors.primaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.yt_api_guide_no_key_needed),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onPrimaryContainer,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.yt_api_guide_steps_header),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )

                Text(
                    text = stringResource(R.string.yt_api_guide_steps_content),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    lineHeight = 18.sp,
                )

                // Open Google Cloud Console button
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://console.cloud.google.com/apis/credentials"))
                        context.startActivity(intent)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.yt_api_guide_open_console))
                }

                Spacer(Modifier.height(4.dp))

                // Input Field for API Key
                OutlinedTextField(
                    value = keyText,
                    onValueChange = { keyText = it },
                    label = { Text(stringResource(R.string.yt_api_guide_input_label)) },
                    placeholder = { Text("AIzaSy...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    trailingIcon = {
                        if (keyText.isNotBlank()) {
                            IconButton(onClick = { keyText = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear")
                            }
                        }
                    },
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveApiKey(keyText.trim())
                    onDismiss()
                },
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close))
            }
        },
    )
}

@Composable
private fun SearchPaginationBar(
    currentPage: Int,
    totalPages: Int,
    onPageChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (totalPages <= 1) return
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.page_number, currentPage, totalPages),
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp),
        )

        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Previous Page Button
            IconButton(
                onClick = { if (currentPage > 1) onPageChange(currentPage - 1) },
                enabled = currentPage > 1,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.page_previous),
                    tint = if (currentPage > 1) colors.primary else colors.onSurface.copy(alpha = 0.25f),
                    modifier = Modifier.size(18.dp),
                )
            }

            Spacer(Modifier.width(4.dp))

            val displayPages = remember(currentPage, totalPages) {
                val list = mutableListOf<Int?>()
                if (totalPages <= 6) {
                    for (i in 1..totalPages) list.add(i)
                } else {
                    list.add(1)
                    if (currentPage > 3) list.add(null)
                    val start = maxOf(2, currentPage - 1)
                    val end = minOf(totalPages - 1, currentPage + 1)
                    for (i in start..end) {
                        if (!list.contains(i)) list.add(i)
                    }
                    if (currentPage < totalPages - 2) list.add(null)
                    if (!list.contains(totalPages)) list.add(totalPages)
                }
                list
            }

            displayPages.forEach { page ->
                if (page == null) {
                    Text(
                        text = "...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                } else {
                    val isSelected = page == currentPage
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) colors.primary else colors.surfaceVariant.copy(alpha = 0.6f))
                            .clickable { onPageChange(page) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "$page",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) colors.onPrimary else colors.onSurface,
                        )
                    }
                }
            }

            Spacer(Modifier.width(4.dp))

            // Next Page Button
            IconButton(
                onClick = { if (currentPage < totalPages) onPageChange(currentPage + 1) },
                enabled = currentPage < totalPages,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = stringResource(R.string.page_next),
                    tint = if (currentPage < totalPages) colors.primary else colors.onSurface.copy(alpha = 0.25f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
