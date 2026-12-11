package dev.auralis.studio.ui.experience.lastwave

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.auralis.studio.core.model.HomeLayoutSettings
import dev.auralis.studio.core.model.ListeningStatsSummary
import dev.auralis.studio.core.model.MoodGenreCard
import dev.auralis.studio.core.model.SmartPlaylistPreset
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.online.CanonicalRecording
import dev.auralis.studio.online.OnlinePlaylist

enum class FeedChipSection(val label: String, val icon: ImageVector) {
    DISCOVER("Discover", Icons.Rounded.Explore),
    MOODS("Moods", Icons.Rounded.Mood),
    GENRES("Genres", Icons.Rounded.Tag),
    NEW_RELEASES("New Releases", Icons.Rounded.NewReleases),
    SMART_MIXES("Smart Mixes", Icons.Rounded.AutoAwesome),
}

@Composable
fun LastWaveFeedScreen(
    tracks: List<Track>,
    favorites: Set<String>,
    historyUris: List<String>,
    currentTrack: Track?,
    isPlaying: Boolean,
    autoplayEnabled: Boolean,
    homeLayout: HomeLayoutSettings,
    offlineRecommendations: List<Track>,
    onlineRecommendations: List<CanonicalRecording>,
    isLoadingRecommendations: Boolean,
    smartPresets: List<SmartPlaylistPreset>,
    moodGenreCards: List<MoodGenreCard>,
    listeningStats: ListeningStatsSummary,
    onlineResults: List<CanonicalRecording>,
    onlinePlaylists: List<OnlinePlaylist>,
    isSearchingOnline: Boolean,
    hasAudioPermission: Boolean,
    onRequestPermission: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onPlayOnlineTrack: (CanonicalRecording) -> Unit,
    onDownloadOnlineTrack: (CanonicalRecording) -> Unit,
    onPlayOnlinePlaylist: (OnlinePlaylist) -> Unit,
    onPlaySmartPreset: (SmartPlaylistPreset, Boolean) -> Unit,
    onShuffleAll: (List<Track>) -> Unit,
    onToggleAutoplay: () -> Unit,
    onRefreshOnlineRecommendations: () -> Unit,
    onSearchOnline: (String) -> Unit,
    onSearchPlaylists: (String) -> Unit,
    onTrackMore: (Track) -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
    isPodcastMode: Boolean = false,
    onSelectPodcastMode: (Boolean) -> Unit = {},
    podcastContent: (@Composable () -> Unit)? = null,
    discoveryContent: (@Composable () -> Unit)? = null,
) {
    val tokens = LocalLastWaveTokens.current
    var selectedSection by remember { mutableStateOf<FeedChipSection?>(null) }
    var activeMoodSheet by remember { mutableStateOf<MoodGenreCard?>(null) }
    var showDiscoverModal by remember { mutableStateOf(false) }

    val trackByUri = remember(tracks) { tracks.associateBy { it.uri } }
    val recentTracks = remember(historyUris, trackByUri, tracks) {
        val fromHistory = historyUris.mapNotNull { trackByUri[it] }
        if (fromHistory.isNotEmpty()) fromHistory.take(12) else tracks.take(12)
    }
    val favoriteTracks = remember(favorites, tracks) {
        tracks.filter { it.uri in favorites }
    }
    val quickPickPool = remember(offlineRecommendations, tracks, recentTracks) {
        (offlineRecommendations + recentTracks + tracks).distinctBy { it.uri }.take(18)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 180.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        if (podcastContent != null) {
            item(key = "lastwave_mode_switcher") {
                dev.auralis.studio.ui.experience.shared.StudioModeSwitcherBar(
                    isPodcastMode = isPodcastMode,
                    onSelectPodcastMode = onSelectPodcastMode,
                    accentColor = MaterialTheme.colorScheme.primary,
                    containerColor = Color.White.copy(alpha = 0.08f),
                    contentColor = Color.White,
                )
            }
        }

        if (isPodcastMode && podcastContent != null) {
            item(key = "lastwave_podcasts_hub") {
                podcastContent()
            }
        } else {
        // Permission banner if local audio permission missing
        if (!hasAudioPermission && tracks.isEmpty()) {
            item {
                Surface(
                    shape = LastWaveShapes.Inner,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Rounded.LibraryMusic, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Grant Audio Library Access", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text("Unlock local FLAC/MP3 scans, smart mixes & stats.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f))
                        }
                        Button(onClick = onRequestPermission) { Text("Allow") }
                    }
                }
            }
        }

        // PinnedChipsBar
        if (homeLayout.showFilterChips) {
            item {
                PinnedChipsBar(
                    selected = selectedSection,
                    onSelect = { chip ->
                        selectedSection = if (selectedSection == chip) null else chip
                        when (chip) {
                            FeedChipSection.DISCOVER -> {
                                onSearchOnline("top music mixes electronic indie")
                                onSearchPlaylists("mixes")
                                showDiscoverModal = true
                            }
                            FeedChipSection.NEW_RELEASES -> {
                                onSearchOnline("new music releases 2026")
                                showDiscoverModal = true
                            }
                            else -> Unit
                        }
                    },
                )
            }
        }

        // Inline Moods / Genres / Smart Mixes Explorer when chip selected
        if (selectedSection == FeedChipSection.MOODS || selectedSection == FeedChipSection.GENRES) {
            item {
                MoodsAndGenresInlineExplorer(
                    title = if (selectedSection == FeedChipSection.MOODS) "Moods & Vibes" else "Genres Explorer",
                    cards = moodGenreCards,
                    onCardClick = { card ->
                        onSearchOnline(card.query)
                        activeMoodSheet = card
                    },
                )
            }
        }

        if (selectedSection == FeedChipSection.SMART_MIXES && smartPresets.isNotEmpty()) {
            item {
                SmartMixesInlineStrip(
                    presets = smartPresets,
                    onPlayPreset = { onPlaySmartPreset(it, false) },
                )
            }
        }

        // InfiniteRadioHero (32dp expressive featured radio card)
        item {
            InfiniteRadioHero(
                currentTrack = currentTrack ?: recentTracks.firstOrNull(),
                isPlaying = isPlaying,
                autoplayEnabled = autoplayEnabled,
                totalTrackCount = tracks.size,
                onToggleAutoplay = onToggleAutoplay,
                onStartRadio = {
                    val pool = quickPickPool.ifEmpty { tracks }
                    if (pool.isNotEmpty()) {
                        onShuffleAll(pool)
                    } else {
                        onSearchOnline("chillwave synth electronic mix")
                        showDiscoverModal = true
                    }
                },
                onOpenDiscover = {
                    onSearchOnline("trending music mix")
                    showDiscoverModal = true
                },
            )
        }

        // QuickTilesGrid (2-column recent/pinned squares)
        if (homeLayout.showQuickCategories) {
            item {
                SectionHeaderRow(
                    title = "Quick Tiles",
                    actionLabel = "Search",
                    onAction = onOpenSearch,
                )
                Spacer(Modifier.height(10.dp))
                QuickTilesGrid(
                    recentTracks = recentTracks,
                    favoriteTracks = favoriteTracks,
                    smartPresets = smartPresets,
                    allTracks = tracks,
                    onPlayTrack = onPlayTrack,
                    onPlayPreset = { onPlaySmartPreset(it, true) },
                    onOpenMood = { card ->
                        onSearchOnline(card.query)
                        activeMoodSheet = card
                    },
                    firstMood = moodGenreCards.firstOrNull(),
                )
            }
        }

        // QuickPicksRows (3-row horizontal snap list)
        if (quickPickPool.isNotEmpty() && homeLayout.showRecommendations) {
            item {
                SectionHeaderRow(
                    title = "Quick Picks",
                    actionLabel = "Shuffle",
                    onAction = { onShuffleAll(quickPickPool) },
                )
                Spacer(Modifier.height(10.dp))
                QuickPicksRows(
                    tracks = quickPickPool,
                    currentTrackUri = currentTrack?.uri,
                    favorites = favorites,
                    onPlay = { t -> onPlayTrack(t, quickPickPool) },
                    onMore = onTrackMore,
                )
            }
        }

        // TasteStrip
        item {
            TasteStrip(
                stats = listeningStats,
                moodCards = moodGenreCards,
                onMoodTap = { card ->
                    onSearchOnline(card.query)
                    activeMoodSheet = card
                },
            )
        }

        // SpotlightPager
        if (smartPresets.isNotEmpty() || onlineRecommendations.isNotEmpty()) {
            item {
                SectionHeaderRow(title = "Spotlight Mixes")
                Spacer(Modifier.height(10.dp))
                SpotlightPager(
                    presets = smartPresets,
                    onlineRecs = onlineRecommendations,
                    onPlayPreset = { onPlaySmartPreset(it, false) },
                    onPlayOnline = onPlayOnlineTrack,
                )
            }
        }

        // Online Discovery / Recommended For You Shelf
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Recommended For You",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        text = "Online Discovery · Tap any track to stream",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (isLoadingRecommendations) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        IconButton(onClick = onRefreshOnlineRecommendations) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = "Refresh Online Recommendations",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    TextButton(onClick = { showDiscoverModal = true }) {
                        Text("Explore", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            when {
                isLoadingRecommendations && onlineRecommendations.isEmpty() -> {
                    Surface(
                        shape = LastWaveShapes.Inner,
                        color = tokens.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(
                                "Curating online discovery tracks...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                onlineRecommendations.isEmpty() -> {
                    Surface(
                        onClick = onRefreshOnlineRecommendations,
                        shape = LastWaveShapes.Inner,
                        color = tokens.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.5.dp, tokens.borderSubtle, LastWaveShapes.Inner),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Online Discovery",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "Tap Refresh to load personalized online tracks",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            FilledTonalButton(onClick = onRefreshOnlineRecommendations) {
                                Text("Refresh")
                            }
                        }
                    }
                }
                else -> {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(onlineRecommendations.take(15), key = { "rec_${it.uiKey}" }) { rec ->
                            OnlineRecordingCard(
                                recording = rec,
                                onPlay = { onPlayOnlineTrack(rec) },
                                onDownload = { onDownloadOnlineTrack(rec) },
                            )
                        }
                    }
                }
            }
        }

        // Recently Played vertical list
        if (recentTracks.isNotEmpty() && homeLayout.showRecentTracks) {
            item {
                SectionHeaderRow(
                    title = "Recently Played & Local",
                    actionLabel = "Play All",
                    onAction = { onPlayTrack(recentTracks.first(), recentTracks) },
                )
            }
            items(recentTracks.take(8), key = { it.uri }) { track ->
                LastWaveTrackRow(
                    track = track,
                    isPlayingCurrent = track.uri == currentTrack?.uri,
                    isLiked = track.uri in favorites,
                    onClick = { onPlayTrack(track, recentTracks) },
                    onMoreClick = { onTrackMore(track) },
                )
            }
        }

        if (discoveryContent != null) {
            item(key = "lastwave_discovery_section") {
                discoveryContent()
            }
        }
        }
    }

    // Mood / Genre Detail Sheet with Live Results
    activeMoodSheet?.let { card ->
        MoodGenreExplorerSheet(
            card = card,
            localTracks = tracks,
            onlineResults = onlineResults,
            isSearching = isSearchingOnline,
            onPlayLocal = { t, list -> onPlayTrack(t, list) },
            onPlayOnline = onPlayOnlineTrack,
            onDownloadOnline = onDownloadOnlineTrack,
            onDismiss = { activeMoodSheet = null },
        )
    }

    // Discover & New Releases Explorer Modal
    if (showDiscoverModal) {
        DiscoverExplorerSheet(
            moodCards = moodGenreCards,
            onlineResults = onlineResults,
            onlinePlaylists = onlinePlaylists,
            isSearching = isSearchingOnline,
            onSearchQuery = { q ->
                onSearchOnline(q)
                onSearchPlaylists(q)
            },
            onPlayOnline = onPlayOnlineTrack,
            onDownloadOnline = onDownloadOnlineTrack,
            onPlayOnlinePlaylist = onPlayOnlinePlaylist,
            onDismiss = { showDiscoverModal = false },
        )
    }
}

@Composable
private fun PinnedChipsBar(
    selected: FeedChipSection?,
    onSelect: (FeedChipSection) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FeedChipSection.entries.forEach { chip ->
            val isSelected = chip == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(chip) },
                leadingIcon = {
                    Icon(
                        imageVector = chip.icon,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                label = { Text(chip.label, fontWeight = FontWeight.SemiBold) },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        }
    }
}

@Composable
private fun InfiniteRadioHero(
    currentTrack: Track?,
    isPlaying: Boolean,
    autoplayEnabled: Boolean,
    totalTrackCount: Int,
    onToggleAutoplay: () -> Unit,
    onStartRadio: () -> Unit,
    onOpenDiscover: () -> Unit,
) {
    val tokens = LocalLastWaveTokens.current
    Surface(
        shape = LastWaveShapes.Hero,
        color = tokens.surfaceHigh,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f), LastWaveShapes.Hero),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                            tokens.surfaceContainer,
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        ),
                    ),
                )
                .padding(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Radio, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                            Text(
                                "INFINITE RADIO",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp,
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (autoplayEnabled) "Auto-Queue On" else "Auto-Queue Off",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Switch(
                            checked = autoplayEnabled,
                            onCheckedChange = { onToggleAutoplay() },
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    TrackArtwork(
                        artworkUri = currentTrack?.artworkUri,
                        modifier = Modifier.size(72.dp),
                        shape = LastWaveShapes.NowPlayingCard,
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = if (currentTrack != null) "Tuned to ${currentTrack.title}" else "Endless Sonic Stream",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (currentTrack != null) {
                                "${currentTrack.artist.ifBlank { "Library" }} · ${if (isPlaying) "Live mixing" else "Ready to resume"}"
                            } else {
                                "$totalTrackCount local tracks + live online discovery"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onStartRadio,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Start Radio", fontWeight = FontWeight.Bold)
                    }
                    FilledTonalButton(
                        onClick = onOpenDiscover,
                        shape = CircleShape,
                    ) {
                        Icon(Icons.Rounded.Explore, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Explore")
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickTilesGrid(
    recentTracks: List<Track>,
    favoriteTracks: List<Track>,
    smartPresets: List<SmartPlaylistPreset>,
    allTracks: List<Track>,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onPlayPreset: (SmartPlaylistPreset) -> Unit,
    onOpenMood: (MoodGenreCard) -> Unit,
    firstMood: MoodGenreCard?,
) {
    val tile1Title = recentTracks.firstOrNull()?.title ?: "Recent Play"
    val tile1Sub = recentTracks.firstOrNull()?.artist?.ifBlank { "Library" } ?: "Tap to start"
    val tile2Title = if (favoriteTracks.isNotEmpty()) "Favorites (${favoriteTracks.size})" else "Liked Cuts"
    val tile2Sub = favoriteTracks.firstOrNull()?.title ?: "Heart tracks to save"
    val firstPreset = smartPresets.firstOrNull()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickTileCard(
                title = tile1Title,
                subtitle = tile1Sub,
                artworkUri = recentTracks.firstOrNull()?.artworkUri,
                icon = Icons.Rounded.History,
                accent = MaterialTheme.colorScheme.primary,
                onClick = { recentTracks.firstOrNull()?.let { onPlayTrack(it, recentTracks) } },
                modifier = Modifier.weight(1f),
            )
            QuickTileCard(
                title = tile2Title,
                subtitle = tile2Sub,
                artworkUri = favoriteTracks.firstOrNull()?.artworkUri,
                icon = Icons.Rounded.Favorite,
                accent = MaterialTheme.colorScheme.secondary,
                onClick = { favoriteTracks.firstOrNull()?.let { onPlayTrack(it, favoriteTracks) } },
                modifier = Modifier.weight(1f),
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickTileCard(
                title = firstPreset?.title ?: "Smart Mix",
                subtitle = firstPreset?.subtitle ?: "${allTracks.size} tracks ready",
                artworkUri = firstPreset?.tracks?.firstOrNull()?.artworkUri,
                icon = Icons.Rounded.AutoAwesome,
                accent = MaterialTheme.colorScheme.tertiary,
                onClick = {
                    if (firstPreset != null) onPlayPreset(firstPreset)
                    else allTracks.firstOrNull()?.let { onPlayTrack(it, allTracks) }
                },
                modifier = Modifier.weight(1f),
            )
            QuickTileCard(
                title = firstMood?.title ?: "Mood Wave",
                subtitle = firstMood?.subtitle ?: "Discover online sounds",
                artworkUri = null,
                icon = Icons.Rounded.Podcasts,
                accent = MaterialTheme.colorScheme.primary,
                onClick = { firstMood?.let(onOpenMood) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun QuickTileCard(
    title: String,
    subtitle: String,
    artworkUri: String?,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalLastWaveTokens.current
    Surface(
        onClick = onClick,
        shape = LastWaveShapes.TrackRow,
        color = tokens.surfaceContainer,
        modifier = modifier.border(1.dp, tokens.borderSubtle, LastWaveShapes.TrackRow),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!artworkUri.isNullOrBlank()) {
                TrackArtwork(artworkUri, modifier = Modifier.size(44.dp), shape = RoundedCornerShape(10.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, null, tint = accent, modifier = Modifier.size(22.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun QuickPicksRows(
    tracks: List<Track>,
    currentTrackUri: String?,
    favorites: Set<String>,
    onPlay: (Track) -> Unit,
    onMore: (Track) -> Unit,
) {
    val columns = remember(tracks) { tracks.chunked(3) }
    val listState = rememberLazyListState()
    val fling = rememberSnapFlingBehavior(lazyListState = listState)

    LazyRow(
        state = listState,
        flingBehavior = fling,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(columns) { col ->
            Column(
                modifier = Modifier.width(288.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                col.forEach { track ->
                    LastWaveTrackRow(
                        track = track,
                        isPlayingCurrent = track.uri == currentTrackUri,
                        isLiked = track.uri in favorites,
                        onClick = { onPlay(track) },
                        onMoreClick = { onMore(track) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TasteStrip(
    stats: ListeningStatsSummary,
    moodCards: List<MoodGenreCard>,
    onMoodTap: (MoodGenreCard) -> Unit,
) {
    val tokens = LocalLastWaveTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeaderRow(title = "Your Sonic Taste")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            stats.topArtists.take(4).forEach { artist ->
                Surface(
                    shape = CircleShape,
                    color = tokens.surfaceHigh,
                    modifier = Modifier.border(1.dp, tokens.borderSubtle, CircleShape),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.GraphicEq, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Text(artist.artist, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text("${artist.playCount}x", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            moodCards.take(5).forEach { card ->
                val accent = parseHexColor(card.accentHex, MaterialTheme.colorScheme.secondary)
                Surface(
                    onClick = { onMoodTap(card) },
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.16f),
                    modifier = Modifier.border(1.dp, accent.copy(alpha = 0.4f), CircleShape),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.Bolt, null, tint = accent, modifier = Modifier.size(15.dp))
                        Text(card.title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotlightPager(
    presets: List<SmartPlaylistPreset>,
    onlineRecs: List<CanonicalRecording>,
    onPlayPreset: (SmartPlaylistPreset) -> Unit,
    onPlayOnline: (CanonicalRecording) -> Unit,
) {
    val pageCount = (presets.size + onlineRecs.take(3).size).coerceAtLeast(1)
    val pagerState = rememberPagerState(pageCount = { pageCount })

    HorizontalPager(
        state = pagerState,
        contentPadding = PaddingValues(end = 36.dp),
        pageSpacing = 12.dp,
    ) { page ->
        if (page < presets.size) {
            val preset = presets[page]
            val accent = parseHexColor(preset.accentHex, MaterialTheme.colorScheme.primary)
            Surface(
                onClick = { onPlayPreset(preset) },
                shape = LastWaveShapes.Inner,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(142.dp)
                    .border(1.dp, accent.copy(alpha = 0.45f), LastWaveShapes.Inner),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.26f), Color.Transparent)))
                        .padding(18.dp),
                ) {
                    Column(modifier = Modifier.align(Alignment.CenterStart), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("SMART MIX · ${preset.trackCount} TRACKS", style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        Text(preset.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                        Text(preset.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Surface(
                        shape = CircleShape,
                        color = accent,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(42.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = Color.Black)
                        }
                    }
                }
            }
        } else {
            val rec = onlineRecs.getOrNull(page - presets.size)
            if (rec != null) {
                Surface(
                    onClick = { onPlayOnline(rec) },
                    shape = LastWaveShapes.Inner,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(142.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        TrackArtwork(rec.artworkUrl.takeIf { it.isNotBlank() }, modifier = Modifier.size(96.dp), shape = LastWaveShapes.NowPlayingCard)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("SPOTLIGHT STREAM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Black)
                            Text(rec.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(rec.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoodsAndGenresInlineExplorer(
    title: String,
    cards: List<MoodGenreCard>,
    onCardClick: (MoodGenreCard) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeaderRow(title = title)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(cards, key = { it.id }) { card ->
                val accent = parseHexColor(card.accentHex, MaterialTheme.colorScheme.primary)
                val sec = parseHexColor(card.secondaryHex, MaterialTheme.colorScheme.surfaceContainerHigh)
                Surface(
                    onClick = { onCardClick(card) },
                    shape = LastWaveShapes.Inner,
                    color = sec,
                    modifier = Modifier
                        .width(172.dp)
                        .height(106.dp)
                        .border(1.dp, accent.copy(alpha = 0.5f), LastWaveShapes.Inner),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.30f), Color.Transparent)))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(card.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black, color = Color.White)
                        Text(card.subtitle, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartMixesInlineStrip(
    presets: List<SmartPlaylistPreset>,
    onPlayPreset: (SmartPlaylistPreset) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeaderRow(title = "Smart Mixes")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(presets, key = { it.id }) { preset ->
                val accent = parseHexColor(preset.accentHex, MaterialTheme.colorScheme.primary)
                Surface(
                    onClick = { onPlayPreset(preset) },
                    shape = LastWaveShapes.TrackRow,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .width(184.dp)
                        .border(1.dp, accent.copy(alpha = 0.45f), LastWaveShapes.TrackRow),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(preset.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${preset.trackCount} tracks · Tap to play", style = MaterialTheme.typography.labelSmall, color = accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun OnlineRecordingCard(
    recording: CanonicalRecording,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
) {
    val tokens = LocalLastWaveTokens.current
    Surface(
        onClick = onPlay,
        shape = LastWaveShapes.NowPlayingCard,
        color = tokens.surfaceContainer,
        modifier = Modifier
            .width(156.dp)
            .border(1.dp, tokens.borderSubtle, LastWaveShapes.NowPlayingCard),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box {
                TrackArtwork(
                    artworkUri = recording.artworkUrl.takeIf { it.isNotBlank() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp),
                    shape = RoundedCornerShape(12.dp),
                )
                Surface(
                    onClick = onDownload,
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.62f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(30.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Download, contentDescription = "Download", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
            Text(recording.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(recording.artist, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoodGenreExplorerSheet(
    card: MoodGenreCard,
    localTracks: List<Track>,
    onlineResults: List<CanonicalRecording>,
    isSearching: Boolean,
    onPlayLocal: (Track, List<Track>) -> Unit,
    onPlayOnline: (CanonicalRecording) -> Unit,
    onDownloadOnline: (CanonicalRecording) -> Unit,
    onDismiss: () -> Unit,
) {
    val localMatches = remember(card, localTracks) {
        localTracks.filter { t ->
            val hay = "${t.title} ${t.artist} ${t.album}".lowercase()
            card.keywords.any { kw -> hay.contains(kw.lowercase()) }
        }.take(12)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height(520.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(card.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                Text(card.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (localMatches.isNotEmpty()) {
                item {
                    Text("In Your Library (${localMatches.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
                items(localMatches, key = { "loc_${it.uri}" }) { t ->
                    LastWaveTrackRow(
                        track = t,
                        isPlayingCurrent = false,
                        isLiked = false,
                        onClick = { onPlayLocal(t, localMatches) },
                        onMoreClick = {},
                    )
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Online Mixes & Streams", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                    if (isSearching) CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                }
            }
            items(onlineResults.take(15), key = { "onl_${it.uiKey}" }) { rec ->
                OnlineTrackRow(
                    recording = rec,
                    onPlay = { onPlayOnline(rec) },
                    onDownload = { onDownloadOnline(rec) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiscoverExplorerSheet(
    moodCards: List<MoodGenreCard>,
    onlineResults: List<CanonicalRecording>,
    onlinePlaylists: List<OnlinePlaylist>,
    isSearching: Boolean,
    onSearchQuery: (String) -> Unit,
    onPlayOnline: (CanonicalRecording) -> Unit,
    onDownloadOnline: (CanonicalRecording) -> Unit,
    onPlayOnlinePlaylist: (OnlinePlaylist) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height(580.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text("Discover & New Releases", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search artists, genres, releases...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(onClick = { if (query.isNotBlank()) onSearchQuery(query.trim()) }) {
                        Text("Go")
                    }
                }
            }
            item {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    moodCards.forEach { card ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                query = card.query
                                onSearchQuery(card.query)
                            },
                            label = { Text(card.title) },
                        )
                    }
                }
            }
            if (onlinePlaylists.isNotEmpty()) {
                item { Text("Featured Playlists", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(onlinePlaylists, key = { it.id }) { pl ->
                            Surface(
                                onClick = { onPlayOnlinePlaylist(pl) },
                                shape = LastWaveShapes.TrackRow,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.width(164.dp),
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TrackArtwork(pl.artworkUrl.takeIf { it.isNotBlank() }, modifier = Modifier.fillMaxWidth().height(90.dp))
                                    Text(pl.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(pl.author, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Streams & Releases", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (isSearching) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                }
            }
            items(onlineResults, key = { it.uiKey }) { rec ->
                OnlineTrackRow(
                    recording = rec,
                    onPlay = { onPlayOnline(rec) },
                    onDownload = { onDownloadOnline(rec) },
                )
            }
        }
    }
}

// ── Dedicated Search Screen Overlay (Local + Online + Recent Searches) ───────

enum class SearchFilterScope(val label: String) {
    ALL("All"),
    LOCAL("Local"),
    TRACKS("Online Tracks"),
    PLAYLISTS("Playlists"),
}

@Composable
fun LastWaveSearchScreen(
    localQuery: String,
    localResults: List<Track>,
    onlineResults: List<CanonicalRecording>,
    onlinePlaylists: List<OnlinePlaylist>,
    isSearchingOnline: Boolean,
    hasMoreOnline: Boolean,
    recentSearches: List<String>,
    favorites: Set<String>,
    currentTrackUri: String?,
    onQueryChange: (String) -> Unit,
    onCommitSearch: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearRecent: () -> Unit,
    onLoadMoreOnline: () -> Unit,
    onPlayLocal: (Track, List<Track>) -> Unit,
    onPlayOnline: (CanonicalRecording) -> Unit,
    onDownloadOnline: (CanonicalRecording) -> Unit,
    onPlayOnlinePlaylist: (OnlinePlaylist) -> Unit,
    onTrackMore: (Track) -> Unit,
    onClose: () -> Unit,
) {
    var scope by remember { mutableStateOf(SearchFilterScope.ALL) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = localQuery,
                onValueChange = { onQueryChange(it) },
                placeholder = { Text("Search tracks, artists, playlists...") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (localQuery.isNotBlank()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onCommitSearch(localQuery) }),
                shape = CircleShape,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onClose) { Text("Done", fontWeight = FontWeight.Bold) }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SearchFilterScope.entries.forEach { s ->
                FilterChip(
                    selected = scope == s,
                    onClick = { scope = s },
                    label = { Text(s.label) },
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (localQuery.isBlank() && recentSearches.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Recent Searches", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        TextButton(onClick = onClearRecent) { Text("Clear") }
                    }
                }
                items(recentSearches) { item ->
                    Surface(
                        onClick = { onQueryChange(item); onCommitSearch(item) },
                        shape = LastWaveShapes.TrackRow,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(item, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            IconButton(onClick = { onRemoveRecent(item) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            if ((scope == SearchFilterScope.ALL || scope == SearchFilterScope.LOCAL) && localResults.isNotEmpty()) {
                item {
                    Text("Local Library (${localResults.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
                items(localResults.take(25), key = { "loc_${it.uri}" }) { track ->
                    LastWaveTrackRow(
                        track = track,
                        isPlayingCurrent = track.uri == currentTrackUri,
                        isLiked = track.uri in favorites,
                        onClick = {
                            onCommitSearch(localQuery)
                            onPlayLocal(track, localResults)
                        },
                        onMoreClick = { onTrackMore(track) },
                    )
                }
            }

            if ((scope == SearchFilterScope.ALL || scope == SearchFilterScope.PLAYLISTS) && onlinePlaylists.isNotEmpty()) {
                item {
                    Text("Online Playlists", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                }
                items(onlinePlaylists.take(10), key = { "pl_${it.id}" }) { pl ->
                    Surface(
                        onClick = { onPlayOnlinePlaylist(pl) },
                        shape = LastWaveShapes.TrackRow,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TrackArtwork(pl.artworkUrl.takeIf { it.isNotBlank() }, modifier = Modifier.size(46.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pl.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${pl.author} · ${pl.trackCount} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            if (scope == SearchFilterScope.ALL || scope == SearchFilterScope.TRACKS) {
                if (isSearchingOnline) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text("Searching online providers...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (onlineResults.isNotEmpty()) {
                    item {
                        Text("Online Streams (${onlineResults.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                    }
                    itemsIndexed(onlineResults, key = { idx, it -> "on_${idx}_${it.uiKey}" }) { _, rec ->
                        OnlineTrackRow(
                            recording = rec,
                            onPlay = {
                                if (localQuery.isNotBlank()) onCommitSearch(localQuery)
                                onPlayOnline(rec)
                            },
                            onDownload = { onDownloadOnline(rec) },
                        )
                    }
                    if (hasMoreOnline) {
                        item {
                            OutlinedButton(
                                onClick = onLoadMoreOnline,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Load More Online Results")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OnlineTrackRow(
    recording: CanonicalRecording,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
) {
    val tokens = LocalLastWaveTokens.current
    Surface(
        onClick = onPlay,
        shape = LastWaveShapes.TrackRow,
        color = tokens.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(0.5.dp, tokens.borderSubtle, LastWaveShapes.TrackRow),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TrackArtwork(
                artworkUri = recording.artworkUrl.takeIf { it.isNotBlank() },
                modifier = Modifier.size(48.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(recording.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = buildString {
                        append(recording.artist)
                        if (recording.durationMs > 0L) append(" · ${formatDuration(recording.durationMs)}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onDownload, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.Download, contentDescription = "Download", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
fun SectionHeaderRow(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Black,
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

fun parseHexColor(hex: String, fallback: Color): Color = runCatching {
    val cleaned = hex.removePrefix("#")
    val value = cleaned.toLong(16)
    when (cleaned.length) {
        6 -> Color((0xFF000000L or value).toInt())
        8 -> Color(value.toInt())
        else -> fallback
    }
}.getOrDefault(fallback)
