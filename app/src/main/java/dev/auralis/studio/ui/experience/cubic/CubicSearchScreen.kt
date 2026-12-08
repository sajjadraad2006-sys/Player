package dev.auralis.studio.ui.experience.cubic

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Comment
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ViewList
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.auralis.studio.core.database.DownloadEntity
import dev.auralis.studio.core.database.DownloadStatus
import dev.auralis.studio.core.model.SharedUrlResolution
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.online.CanonicalRecording
import dev.auralis.studio.online.OnlinePlaylist
import dev.auralis.studio.ui.experience.shared.AnimatedShaderBackground
import dev.auralis.studio.ui.experience.shared.BackdropShaderStyle

enum class CubicSearchSubTab(val label: String) {
    ONLINE("Online"),
    LIBRARY("Library"),
    GO_TO_LINK("Go to link"),
    SHORTS("Shorts / Reels"),
}

private enum class CubicOnlineFilter(val label: String) {
    ALL("All"),
    SONGS("Songs"),
    VIDEOS("Videos"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    PLAYLISTS("Playlists"),
}

@Composable
fun CubicSearchScreen(
    localQuery: String,
    onlineQuery: String,
    localResults: List<Track>,
    onlineResults: List<CanonicalRecording>,
    onlinePlaylists: List<OnlinePlaylist>,
    recentSearches: List<String>,
    downloads: List<DownloadEntity>,
    favorites: Set<String>,
    isSearchingOnline: Boolean,
    isSearchingOnlineMore: Boolean,
    hasMoreOnline: Boolean,
    sharedUrlResolution: SharedUrlResolution?,
    isResolvingSharedUrl: Boolean,
    initialOpenMicFinder: Boolean = false,
    onLocalQueryChange: (String) -> Unit,
    onOnlineQueryChange: (String) -> Unit,
    onSearchPlaylists: (String) -> Unit,
    onCommitSearch: (String) -> Unit,
    onRemoveRecentSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onLoadMoreOnline: () -> Unit,
    onPlayLocalTrack: (Track, List<Track>) -> Unit,
    onPlayOnlineTrack: (CanonicalRecording) -> Unit,
    onPlayOnlinePlaylist: (OnlinePlaylist) -> Unit,
    onDownloadOnlineTrack: (CanonicalRecording) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onResolveSharedUrl: (String, Boolean) -> Unit,
    onOpenCommentsForId: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCubicPalette.current
    val context = LocalContext.current
    var subTab by remember { mutableStateOf(CubicSearchSubTab.ONLINE) }
    var onlineFilter by remember { mutableStateOf(CubicOnlineFilter.ALL) }
    var isGridView by remember { mutableStateOf(false) }
    var showSongFinderDialog by remember(initialOpenMicFinder) { mutableStateOf(initialOpenMicFinder) }
    var linkInput by remember { mutableStateOf("") }

    var searchBoxText by remember(onlineQuery, localQuery, subTab) {
        mutableStateOf(if (subTab == CubicSearchSubTab.LIBRARY) localQuery else onlineQuery)
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                searchBoxText = spoken
                onLocalQueryChange(spoken)
                onOnlineQueryChange(spoken)
                onSearchPlaylists(spoken)
                onCommitSearch(spoken)
            }
        }
    }

    fun launchVoiceSearch() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak a song, artist, or lyrics...")
        }
        runCatching { voiceLauncher.launch(intent) }.onFailure {
            Toast.makeText(context, "Voice recognizer unavailable; opening Song Finder", Toast.LENGTH_SHORT).show()
            showSongFinderDialog = true
        }
    }

    val completedIds = remember(downloads) {
        downloads.filter { it.status == DownloadStatus.COMPLETED.name }
            .flatMap { listOf(it.recordingIdentity, it.providerTrackId) }
            .filter { it.isNotBlank() }
            .toSet()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 8.dp),
    ) {
        // Search Input Bar (28.dp rounded pill)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = searchBoxText,
                onValueChange = { next ->
                    searchBoxText = next
                    onLocalQueryChange(next)
                    onOnlineQueryChange(next)
                    if (onlineFilter == CubicOnlineFilter.PLAYLISTS) {
                        onSearchPlaylists(next)
                    }
                },
                placeholder = { Text("Search songs, artists, albums, or URLs...") },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = palette.accent) },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (searchBoxText.isNotEmpty()) {
                            IconButton(onClick = {
                                searchBoxText = ""
                                onLocalQueryChange("")
                                onOnlineQueryChange("")
                            }) {
                                Icon(Icons.Rounded.Clear, "Clear", tint = palette.textSecondary)
                            }
                        }
                        IconButton(onClick = { launchVoiceSearch() }) {
                            Icon(Icons.Rounded.Mic, "Voice Search", tint = palette.accent)
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        if (searchBoxText.isNotBlank()) {
                            onCommitSearch(searchBoxText)
                            onOnlineQueryChange(searchBoxText)
                            onSearchPlaylists(searchBoxText)
                        }
                    },
                ),
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = { isGridView = !isGridView },
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(palette.background2),
            ) {
                Icon(
                    imageVector = if (isGridView) Icons.Rounded.ViewList else Icons.Rounded.GridView,
                    contentDescription = "Toggle View",
                    tint = palette.text,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // 4 Sub-tabs: Online | Library | Go to link | Shorts / Reels
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CubicSearchSubTab.entries.forEach { tab ->
                FilterChip(
                    selected = subTab == tab,
                    onClick = { subTab = tab },
                    label = { Text(tab.label, fontWeight = FontWeight.SemiBold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accent,
                        selectedLabelColor = palette.onAccent,
                        containerColor = palette.background2,
                        labelColor = palette.textSecondary,
                    ),
                )
            }
            FilterChip(
                selected = false,
                onClick = { showSongFinderDialog = true },
                leadingIcon = { Icon(Icons.Rounded.Mic, null, modifier = Modifier.size(16.dp), tint = palette.accent) },
                label = { Text("Mic Finder", color = palette.accent) },
            )
        }

        when (subTab) {
            CubicSearchSubTab.ONLINE -> {
                // Filter chips: All / Songs / Videos / Albums / Artists / Playlists
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CubicOnlineFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = onlineFilter == filter,
                            onClick = {
                                onlineFilter = filter
                                if (filter == CubicOnlineFilter.PLAYLISTS && searchBoxText.isNotBlank()) {
                                    onSearchPlaylists(searchBoxText)
                                }
                            },
                            label = { Text(filter.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accent.copy(alpha = 0.22f),
                                selectedLabelColor = palette.accent,
                            ),
                        )
                    }
                }

                // Recent Searches when query is blank
                if (searchBoxText.isBlank() && recentSearches.isNotEmpty()) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Recent Searches", style = MaterialTheme.typography.titleSmall, color = palette.text)
                            TextButton(onClick = onClearRecentSearches) {
                                Text("Clear All", color = palette.accent)
                            }
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            recentSearches.forEach { term ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        searchBoxText = term
                                        onLocalQueryChange(term)
                                        onOnlineQueryChange(term)
                                        onSearchPlaylists(term)
                                    },
                                    leadingIcon = { Icon(Icons.Rounded.History, null, modifier = Modifier.size(15.dp)) },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Rounded.Clear,
                                            contentDescription = "Remove",
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clickable { onRemoveRecentSearch(term) },
                                        )
                                    },
                                    label = { Text(term) },
                                )
                            }
                        }
                    }
                }

                if (isSearchingOnline) {
                    Box(modifier = Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = palette.accent)
                    }
                }

                if (onlineFilter == CubicOnlineFilter.PLAYLISTS) {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(onlinePlaylists, key = { it.id }) { pl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .cubicSectionCard(16.dp)
                                    .clickable { onPlayOnlinePlaylist(pl) }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CubicThumbnail(pl.artworkUrl, pl.title, size = 56.dp, cornerRadius = 14.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pl.title, style = MaterialTheme.typography.titleSmall, color = palette.text, maxLines = 1)
                                    Text("${pl.author} · ${pl.trackCount} tracks", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 1)
                                }
                                Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, null, tint = palette.accent)
                            }
                        }
                    }
                } else {
                    val filteredOnline = remember(onlineResults, onlineFilter) {
                        when (onlineFilter) {
                            CubicOnlineFilter.ALL -> onlineResults
                            CubicOnlineFilter.SONGS -> onlineResults.filter { it.durationMs in 30_000L..600_000L || it.durationMs == 0L }
                            CubicOnlineFilter.VIDEOS -> onlineResults.filter { it.sources.any { s -> s.provider.equals("youtube", true) } }
                            CubicOnlineFilter.ALBUMS -> onlineResults.filter { it.album.isNotBlank() }
                            CubicOnlineFilter.ARTISTS -> onlineResults.distinctBy { it.artist.lowercase() }
                            CubicOnlineFilter.PLAYLISTS -> emptyList()
                        }
                    }

                    if (isGridView) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            itemsIndexed(
                                items = filteredOnline,
                                key = { idx, rec -> "grid_online_${rec.recordingIdentity}_$idx" },
                            ) { _, rec ->
                                Column(
                                    modifier = Modifier
                                        .cubicSectionCard(16.dp)
                                        .clickable {
                                            if (searchBoxText.isNotBlank()) onCommitSearch(searchBoxText)
                                            onPlayOnlineTrack(rec)
                                        }
                                        .padding(10.dp),
                                ) {
                                    CubicThumbnail(rec.artworkUrl, rec.title, size = 140.dp, cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth())
                                    Spacer(Modifier.height(8.dp))
                                    Text(rec.title, style = MaterialTheme.typography.titleSmall, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(rec.artist, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            itemsIndexed(
                                items = filteredOnline,
                                key = { idx, rec -> "list_online_${rec.recordingIdentity}_$idx" },
                            ) { _, rec ->
                                val isDownloaded = rec.recordingIdentity in completedIds ||
                                    rec.sources.any { it.providerTrackId in completedIds }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .cubicSectionCard(16.dp)
                                        .clickable {
                                            if (searchBoxText.isNotBlank()) onCommitSearch(searchBoxText)
                                            onPlayOnlineTrack(rec)
                                        }
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    CubicThumbnail(rec.artworkUrl, rec.title, size = 54.dp, cornerRadius = 14.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rec.title, style = MaterialTheme.typography.titleSmall, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = buildString {
                                                append(rec.artist)
                                                if (rec.durationMs > 0L) append(" · ${formatDurationMs(rec.durationMs)}")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    IconButton(onClick = { onDownloadOnlineTrack(rec) }) {
                                        Icon(
                                            imageVector = if (isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                                            contentDescription = "Download",
                                            tint = if (isDownloaded) Color(0xFF34D399) else palette.accent,
                                        )
                                    }
                                }
                            }
                            if (hasMoreOnline && filteredOnline.isNotEmpty()) {
                                item {
                                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                        if (isSearchingOnlineMore) {
                                            CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(28.dp))
                                        } else {
                                            OutlinedButton(onClick = onLoadMoreOnline) {
                                                Text("Load More Results", color = palette.accent)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            CubicSearchSubTab.LIBRARY -> {
                if (isGridView) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        itemsIndexed(
                            items = localResults,
                            key = { idx, track -> "grid_local_${track.uri}_$idx" },
                        ) { _, track ->
                            Column(
                                modifier = Modifier
                                    .cubicSectionCard(16.dp)
                                    .clickable { onPlayLocalTrack(track, localResults) }
                                    .padding(10.dp),
                            ) {
                                CubicThumbnail(track.artworkUri, track.title, size = 140.dp, cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth())
                                Spacer(Modifier.height(8.dp))
                                Text(track.title, style = MaterialTheme.typography.titleSmall, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(track.artist, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(
                            items = localResults,
                            key = { idx, track -> "list_local_${track.uri}_$idx" },
                        ) { _, track ->
                            val fav = track.uri in favorites
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .cubicSectionCard(16.dp)
                                    .clickable { onPlayLocalTrack(track, localResults) }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CubicThumbnail(track.artworkUri, track.title, size = 54.dp, cornerRadius = 14.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(track.title, style = MaterialTheme.typography.titleSmall, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${track.artist} · ${formatDurationMs(track.durationMs)}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 1)
                                }
                                IconButton(onClick = { onToggleFavorite(track.uri) }) {
                                    Icon(
                                        imageVector = if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = "Favorite",
                                        tint = if (fav) palette.accent else palette.textSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            CubicSearchSubTab.GO_TO_LINK -> {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .cubicSectionCard(20.dp)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Link, null, tint = palette.accent)
                                Spacer(Modifier.width(8.dp))
                                Text("Go to Link", style = MaterialTheme.typography.titleLarge, color = palette.text)
                            }
                            Text(
                                text = "Paste a YouTube, YouTube Music, Shorts, or direct audio link to inspect metadata and stream.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                            )
                            OutlinedTextField(
                                value = linkInput,
                                onValueChange = { linkInput = it },
                                label = { Text("https://music.youtube.com/watch?v=...") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onResolveSharedUrl(linkInput, false) },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Inspect Link")
                                }
                                Button(
                                    onClick = { onResolveSharedUrl(linkInput, true) },
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Inspect & Play", fontWeight = FontWeight.Bold)
                                }
                            }
                            if (isResolvingSharedUrl) {
                                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(28.dp))
                                }
                            }
                        }
                    }

                    sharedUrlResolution?.let { res ->
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .cubicFrostedCard(16.dp)
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (res.errorMessage != null) {
                                    Text("Resolution Error: ${res.errorMessage}", color = palette.red, style = MaterialTheme.typography.titleSmall)
                                } else {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CubicThumbnail(res.artworkUrl, res.title, size = 64.dp, cornerRadius = 16.dp)
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(res.title ?: "Resolved Media", style = MaterialTheme.typography.titleMedium, color = palette.text)
                                            Text("${res.artist ?: res.provider} · ${res.provider.uppercase()}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                                            if (res.durationMs > 0L) {
                                                Text(formatDurationMs(res.durationMs), style = MaterialTheme.typography.labelSmall, color = palette.accent)
                                            }
                                        }
                                    }
                                    Button(
                                        onClick = { onResolveSharedUrl(res.rawUrl, true) },
                                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Play Now", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            CubicSearchSubTab.SHORTS -> {
                CubicShortsPager(
                    onlineResults = onlineResults,
                    onPlayOnlineTrack = onPlayOnlineTrack,
                    onDownloadOnlineTrack = onDownloadOnlineTrack,
                    onOpenCommentsForId = onOpenCommentsForId,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }

    if (showSongFinderDialog) {
        CubicSongFinderDialog(
            onMatchQuery = { detected ->
                showSongFinderDialog = false
                searchBoxText = detected
                subTab = CubicSearchSubTab.ONLINE
                onOnlineQueryChange(detected)
                onCommitSearch(detected)
            },
            onDismiss = { showSongFinderDialog = false },
        )
    }
}

@Composable
private fun CubicShortsPager(
    onlineResults: List<CanonicalRecording>,
    onPlayOnlineTrack: (CanonicalRecording) -> Unit,
    onDownloadOnlineTrack: (CanonicalRecording) -> Unit,
    onOpenCommentsForId: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCubicPalette.current
    if (onlineResults.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.MusicNote, null, tint = palette.accent, modifier = Modifier.size(44.dp))
                Text("Search online to browse 9:16 Music Reels", style = MaterialTheme.typography.titleMedium, color = palette.text)
                Text("Swipe vertically between tracks like Cubic Shorts.", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            }
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { onlineResults.size })
    VerticalPager(
        state = pagerState,
        modifier = modifier.padding(bottom = 86.dp),
        beyondViewportPageCount = 1,
    ) { page ->
        val rec = onlineResults[page]
        val ytId = rec.sources.firstOrNull { it.provider.equals("youtube", true) }?.providerTrackId
        Box(
            modifier = Modifier
                .fillMaxSize()
                .aspectRatio(9f / 16f, matchHeightConstraintsFirst = true)
                .clip(RoundedCornerShape(24.dp))
                .background(palette.background1),
        ) {
            AnimatedShaderBackground(
                style = BackdropShaderStyle.BlurredCover,
                artworkUri = rec.artworkUrl,
                isPlaying = true,
                scrimAlpha = 0.45f,
                modifier = Modifier.matchParentSize(),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "REEL ${page + 1} / ${onlineResults.size}",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.35f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = { onDownloadOnlineTrack(rec) },
                            modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.35f)),
                        ) {
                            Icon(Icons.Rounded.Download, "Download", tint = Color.White)
                        }
                        IconButton(
                            onClick = { onOpenCommentsForId(ytId) },
                            modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.35f)),
                        ) {
                            Icon(Icons.Rounded.Comment, "Comments", tint = Color.White)
                        }
                    }
                }

                Box(modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    CubicThumbnail(rec.artworkUrl, rec.title, size = 210.dp, cornerRadius = 22.dp)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(rec.title, color = Color.White, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(rec.artist, color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                    Button(
                        onClick = { onPlayOnlineTrack(rec) },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Play Full Track", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun CubicSongFinderDialog(
    onMatchQuery: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalCubicPalette.current
    val pulse = rememberInfiniteTransition(label = "finderPulse").animateFloat(
        initialValue = 0.92f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "finderScale",
    )
    var hummedHint by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.background1,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("Cubic Song Finder", style = MaterialTheme.typography.titleLarge, color = palette.text)
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .scale(pulse.value)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(palette.accent.copy(alpha = 0.45f), palette.accent.copy(alpha = 0.12f)),
                            ),
                        )
                        .border(2.dp, palette.accent, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Mic, null, tint = palette.accent, modifier = Modifier.size(38.dp))
                }
                Text(
                    text = "Listening for ambient audio… or enter a remembered lyric / melody hint to search immediately:",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
                OutlinedTextField(
                    value = hummedHint,
                    onValueChange = { hummedHint = it },
                    label = { Text("Lyric snippet or song title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = { onMatchQuery(hummedHint.ifBlank { "trending music" }) },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Match Song", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
