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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import dev.auralis.studio.core.model.MoodGenreCard
import dev.auralis.studio.core.model.SmartPlaylistKind
import dev.auralis.studio.core.model.SmartPlaylistPreset
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.online.CanonicalRecording

@Composable
fun BitChordHomeScreen(
    brandName: String,
    tracks: List<Track>,
    favorites: Set<String>,
    historyUris: List<String>,
    smartPlaylists: List<SmartPlaylistPreset>,
    moodCards: List<MoodGenreCard>,
    offlineRecommendations: List<Track>,
    onlineRecommendations: List<CanonicalRecording>,
    isLoadingRecommendations: Boolean = false,
    activeTrackUri: String?,
    isPlaying: Boolean,
    downloadedCount: Int,
    listState: LazyListState = rememberLazyListState(),
    bottomPadding: androidx.compose.ui.unit.Dp = 150.dp,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onPlayOnlineTrack: (CanonicalRecording) -> Unit,
    onRefreshOnlineRecommendations: () -> Unit = {},
    onPlaySmartPlaylist: (SmartPlaylistPreset) -> Unit,
    onQuickMix: () -> Unit,
    onOpenMood: (MoodGenreCard) -> Unit,
    onOpenServiceShortcut: (BitChordHomeShortcut) -> Unit,
    onOpenAlbum: (String, List<Track>) -> Unit,
    onOpenArtist: (String, List<Track>) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenReplay: () -> Unit,
    isPodcastMode: Boolean = false,
    onSelectPodcastMode: (Boolean) -> Unit = {},
    podcastContent: (@Composable () -> Unit)? = null,
    discoveryContent: (@Composable () -> Unit)? = null,
) {
    val colors = LocalBitChordColors.current

    val recentTracks = remember(historyUris, tracks) {
        val byUri = tracks.associateBy { it.uri }
        val fromHistory = historyUris.mapNotNull { byUri[it] }.distinctBy { it.uri }
        if (fromHistory.isNotEmpty()) fromHistory.take(16)
        else tracks.sortedByDescending { it.dateAddedSeconds }.take(16)
    }

    val albumGroups = remember(tracks) {
        tracks.filter { it.album.isNotBlank() }
            .groupBy { it.album }
            .entries
            .sortedByDescending { it.value.size }
            .take(12)
            .map { (album, list) ->
                album to list
            }
    }

    val artistGroups = remember(tracks) {
        tracks.filter { it.artist.isNotBlank() && !it.artist.equals("<unknown>", ignoreCase = true) }
            .groupBy { it.artist }
            .entries
            .sortedByDescending { it.value.size }
            .take(12)
            .map { (artist, list) ->
                artist to list
            }
    }

    val topPickCards = remember(smartPlaylists, tracks, offlineRecommendations) {
        buildTopPickModels(smartPlaylists, tracks, offlineRecommendations)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(top = 104.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // Brand wordmark header + quick Replay pill
        item(key = "home_wordmark") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BitChordDimens.PageGutter),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = brandName.ifBlank { "BitChord" },
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.onBackground,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${tracks.size} library tracks · ${favorites.size} favorites",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }

                Surface(
                    onClick = onQuickMix,
                    shape = BitChordShapes.SquirclePill,
                    color = colors.accentRed.copy(alpha = 0.14f),
                    border = androidx.compose.foundation.BorderStroke(
                        0.5.dp,
                        colors.accentRed.copy(alpha = 0.35f),
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = null,
                            tint = colors.accentRed,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Quick Mix",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.accentRed,
                        )
                    }
                }
            }
        }

        // Mode Switcher (Music <-> Podcasts & Audiobooks)
        if (podcastContent != null) {
            item(key = "bitchord_mode_switcher") {
                dev.auralis.studio.ui.experience.shared.StudioModeSwitcherBar(
                    isPodcastMode = isPodcastMode,
                    onSelectPodcastMode = onSelectPodcastMode,
                    accentColor = colors.accentRed,
                    containerColor = colors.surfaceVariant,
                    contentColor = colors.onBackground,
                    modifier = Modifier.padding(horizontal = BitChordDimens.PageGutter),
                )
            }
        }

        if (isPodcastMode && podcastContent != null) {
            item(key = "bitchord_podcasts_hub") {
                Box(modifier = Modifier.padding(horizontal = BitChordDimens.PageGutter)) {
                    podcastContent()
                }
            }
        } else {
        // Top Picks 3:4 portrait hero shelf
        item(key = "home_top_picks") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BitChordSectionHeader(
                    title = "Top Picks",
                    actionLabel = "Replay",
                    onAction = onOpenReplay,
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = BitChordDimens.PageGutter),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(topPickCards, key = { it.id }) { card ->
                        TopPickHeroCard(
                            model = card,
                            onClick = {
                                when {
                                    card.preset != null -> onPlaySmartPlaylist(card.preset)
                                    card.tracks.isNotEmpty() -> onPlayTrack(card.tracks.first(), card.tracks)
                                    else -> onQuickMix()
                                }
                            },
                        )
                    }
                }
            }
        }

        // Prominent Online Picks ("Recommended For You") with Refresh + Loading state
        item(key = "home_online_recommended") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = BitChordDimens.PageGutter),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Recommended For You",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.onBackground,
                        )
                        Text(
                            text = "Online Picks",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accentRed,
                        )
                    }
                    Surface(
                        onClick = onRefreshOnlineRecommendations,
                        shape = BitChordShapes.SquirclePill,
                        color = colors.surfaceVariant,
                        border = colors.rimBorder,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (isLoadingRecommendations) {
                                CircularProgressIndicator(
                                    color = colors.accentRed,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(14.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Refresh",
                                    tint = colors.accentRed,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                            Text(
                                text = if (isLoadingRecommendations) "Loading" else "Refresh",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onBackground,
                            )
                        }
                    }
                }

                when {
                    isLoadingRecommendations && onlineRecommendations.isEmpty() -> {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = BitChordDimens.PageGutter),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(5) { idx ->
                                Column(modifier = Modifier.width(BitChordDimens.ShelfCardWidth)) {
                                    Box(
                                        modifier = Modifier
                                            .size(BitChordDimens.ShelfCardWidth)
                                            .clip(BitChordShapes.Sleeve)
                                            .background(colors.surfaceVariant)
                                            .border(0.5.dp, colors.outline, BitChordShapes.Sleeve),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (idx == 0) {
                                            CircularProgressIndicator(
                                                color = colors.accentRed,
                                                strokeWidth = 2.5.dp,
                                                modifier = Modifier.size(24.dp),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(104.dp)
                                            .height(12.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(colors.surfaceVariant),
                                    )
                                }
                            }
                        }
                    }
                    onlineRecommendations.isEmpty() -> {
                        Surface(
                            onClick = onRefreshOnlineRecommendations,
                            shape = BitChordShapes.SettingsGroup,
                            color = colors.surfaceVariant,
                            border = colors.rimBorder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = BitChordDimens.PageGutter),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = colors.accentRed)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("No online picks loaded yet", style = MaterialTheme.typography.titleSmall, color = colors.onBackground)
                                    Text("Tap to fetch fresh streaming recommendations", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                }
                                Icon(Icons.Rounded.Refresh, null, tint = colors.accentRed)
                            }
                        }
                    }
                    else -> {
                        val recs = remember(onlineRecommendations) { onlineRecommendations.distinctBy { it.uiKey }.take(15) }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = BitChordDimens.PageGutter),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(recs, key = { "rec_${it.uiKey}" }) { rec ->
                                Column(
                                    modifier = Modifier
                                        .width(BitChordDimens.ShelfCardWidth)
                                        .clickable { onPlayOnlineTrack(rec) },
                                ) {
                                    Box {
                                        BitChordArtworkImage(
                                            artworkUri = rec.artworkUrl.takeIf { it.isNotBlank() },
                                            contentDescription = rec.title,
                                            shape = BitChordShapes.Sleeve,
                                            modifier = Modifier
                                                .size(BitChordDimens.ShelfCardWidth)
                                                .border(0.5.dp, colors.outline, BitChordShapes.Sleeve),
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(8.dp)
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(colors.accentRed),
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
                            }
                        }
                    }
                }
            }
        }

        // ServiceCard quick gradient shortcuts (Downloads, Local All, Favorites, Smart Mixes)
        item(key = "home_service_cards") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BitChordSectionHeader(title = "Shortcuts")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = BitChordDimens.PageGutter),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val shortcuts = listOf(
                        ServiceShortcutModel(
                            shortcut = BitChordHomeShortcut.DOWNLOADS,
                            title = "Downloads",
                            subtitle = "$downloadedCount saved",
                            icon = Icons.Rounded.Download,
                            gradient = listOf(Color(0xFFFA2D48), Color(0xFFB91C1C)),
                        ),
                        ServiceShortcutModel(
                            shortcut = BitChordHomeShortcut.LOCAL_ALL,
                            title = "Local All",
                            subtitle = "${tracks.size} tracks",
                            icon = Icons.Rounded.LibraryMusic,
                            gradient = listOf(Color(0xFF2563EB), Color(0xFF1D4ED8)),
                        ),
                        ServiceShortcutModel(
                            shortcut = BitChordHomeShortcut.FAVORITES,
                            title = "Favorites",
                            subtitle = "${favorites.size} liked",
                            icon = Icons.Rounded.Favorite,
                            gradient = listOf(Color(0xFFEC4899), Color(0xFF9D174D)),
                        ),
                        ServiceShortcutModel(
                            shortcut = BitChordHomeShortcut.SMART_MIXES,
                            title = "Smart Mixes",
                            subtitle = "${smartPlaylists.size} mixes",
                            icon = Icons.Rounded.AutoAwesome,
                            gradient = listOf(Color(0xFF7C3AED), Color(0xFF4C1D95)),
                        ),
                    )
                    items(shortcuts, key = { it.shortcut.name }) { item ->
                        ServiceShortcutCard(
                            model = item,
                            onClick = { onOpenServiceShortcut(item.shortcut) },
                        )
                    }
                }
            }
        }

        // RecentShelf (4-tracks-per-column horizontal paged LIST)
        if (recentTracks.isNotEmpty()) {
            item(key = "home_recent_shelf") {
                val pages = remember(recentTracks) { recentTracks.chunked(4) }
                val pagerState = rememberPagerState(pageCount = { pages.size })
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BitChordSectionHeader(
                        title = "Recently Played",
                        actionLabel = if (pages.size > 1) "${pagerState.currentPage + 1}/${pages.size}" else null,
                    )
                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = BitChordDimens.PageGutter),
                        pageSpacing = 12.dp,
                    ) { pageIdx ->
                        val columnTracks = pages[pageIdx]
                        Surface(
                            shape = BitChordShapes.SettingsGroup,
                            color = colors.surface,
                            border = colors.rimBorder,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                columnTracks.forEachIndexed { idx, track ->
                                    CompactRecentTrackRow(
                                        track = track,
                                        isActive = track.uri == activeTrackUri,
                                        isPlaying = isPlaying,
                                        isFavorite = track.uri in favorites,
                                        onClick = { onPlayTrack(track, recentTracks) },
                                        onToggleFavorite = { onToggleFavorite(track.uri) },
                                    )
                                    if (idx < columnTracks.lastIndex) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 68.dp, end = 12.dp)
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

        // Find Your Mood chips/shortcuts
        if (moodCards.isNotEmpty()) {
            item(key = "home_mood_chips") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BitChordSectionHeader(title = "Find Your Mood")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = BitChordDimens.PageGutter),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(moodCards, key = { it.id }) { card ->
                            val stripeColor = parseHexColorSafe(card.accentHex)
                            Surface(
                                onClick = { onOpenMood(card) },
                                shape = BitChordShapes.Pill,
                                color = colors.surfaceVariant,
                                border = androidx.compose.foundation.BorderStroke(
                                    0.5.dp,
                                    stripeColor.copy(alpha = 0.40f),
                                ),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(stripeColor),
                                    )
                                    Text(
                                        text = card.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.onBackground,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Albums horizontal shelf
        if (albumGroups.isNotEmpty()) {
            item(key = "home_albums_shelf") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BitChordSectionHeader(title = "Albums For You")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = BitChordDimens.PageGutter),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(albumGroups, key = { it.first }) { (album, albumTracks) ->
                            val lead = albumTracks.firstOrNull()
                            Column(
                                modifier = Modifier
                                    .width(BitChordDimens.ShelfCardWidth)
                                    .clickable { onOpenAlbum(album, albumTracks) },
                            ) {
                                BitChordArtworkImage(
                                    artworkUri = lead?.artworkUri,
                                    contentDescription = album,
                                    shape = BitChordShapes.Sleeve,
                                    modifier = Modifier
                                        .size(BitChordDimens.ShelfCardWidth)
                                        .border(0.5.dp, colors.outline, BitChordShapes.Sleeve),
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = album,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = lead?.artist?.ifBlank { "${albumTracks.size} tracks" }
                                        ?: "${albumTracks.size} tracks",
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

        // Artists horizontal shelf
        if (artistGroups.isNotEmpty()) {
            item(key = "home_artists_shelf") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BitChordSectionHeader(title = "Featured Artists")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = BitChordDimens.PageGutter),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(artistGroups, key = { it.first }) { (artist, artistTracks) ->
                            Column(
                                modifier = Modifier
                                    .width(116.dp)
                                    .clickable { onOpenArtist(artist, artistTracks) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                BitChordArtworkImage(
                                    artworkUri = artistTracks.firstNotNullOfOrNull { it.artworkUri },
                                    contentDescription = artist,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(112.dp)
                                        .border(0.5.dp, colors.outline, CircleShape),
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = artist,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${artistTracks.size} songs",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (discoveryContent != null) {
            item(key = "bitchord_discovery_section") {
                Box(modifier = Modifier.padding(horizontal = BitChordDimens.PageGutter)) {
                    discoveryContent()
                }
            }
        }
        }

    }
}

enum class BitChordHomeShortcut {
    DOWNLOADS,
    LOCAL_ALL,
    FAVORITES,
    SMART_MIXES,
}

private data class TopPickHeroModel(
    val id: String,
    val eyebrow: String,
    val title: String,
    val subtitle: String,
    val artworkUri: String?,
    val gradient: List<Color>,
    val icon: ImageVector,
    val preset: SmartPlaylistPreset? = null,
    val tracks: List<Track> = emptyList(),
)

private data class ServiceShortcutModel(
    val shortcut: BitChordHomeShortcut,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val gradient: List<Color>,
)

private fun buildTopPickModels(
    smartPlaylists: List<SmartPlaylistPreset>,
    tracks: List<Track>,
    offlineRecommendations: List<Track>,
): List<TopPickHeroModel> {
    val result = mutableListOf<TopPickHeroModel>()

    // 1. Quick Mix
    val quickMixTracks = offlineRecommendations.ifEmpty { tracks.shuffled().take(25) }
    result += TopPickHeroModel(
        id = "pick_quick_mix",
        eyebrow = "MADE FOR YOU",
        title = "BitChord Quick Mix",
        subtitle = if (quickMixTracks.isNotEmpty()) "${quickMixTracks.size} tailored tracks" else "Instant smart radio",
        artworkUri = quickMixTracks.firstNotNullOfOrNull { it.artworkUri },
        gradient = listOf(Color(0xFFFA2D48), Color(0xFF7F1D1D)),
        icon = Icons.Rounded.Radio,
        tracks = quickMixTracks,
    )

    // 2. Smart Playlists (Discovery, New Release, Heavy Rotation, Late Night Chill)
    val palettePairs = listOf(
        listOf(Color(0xFF2563EB), Color(0xFF1E1B4B)),
        listOf(Color(0xFF7C3AED), Color(0xFF311042)),
        listOf(Color(0xFFF59E0B), Color(0xFF78350F)),
        listOf(Color(0xFF10B981), Color(0xFF064E3B)),
    )
    smartPlaylists.take(4).forEachIndexed { idx, preset ->
        val eyebrow = when (preset.kind) {
            SmartPlaylistKind.MOST_PLAYED -> "HEAVY ROTATION"
            SmartPlaylistKind.RECENTLY_ADDED -> "NEW RELEASE"
            SmartPlaylistKind.FORGOTTEN_FAVORITES -> "DISCOVERY"
            SmartPlaylistKind.LATE_NIGHT_CHILL -> "MOOD MIX"
            SmartPlaylistKind.HIGH_ENERGY -> "ENERGY"
            SmartPlaylistKind.OFFLINE_READY -> "OFFLINE"
            SmartPlaylistKind.ARTIST_SPOTLIGHT -> "SPOTLIGHT"
        }
        result += TopPickHeroModel(
            id = "pick_${preset.id}",
            eyebrow = eyebrow,
            title = preset.title,
            subtitle = "${preset.trackCount} tracks · ${preset.subtitle}",
            artworkUri = preset.tracks.firstNotNullOfOrNull { it.artworkUri },
            gradient = palettePairs[idx % palettePairs.size],
            icon = Icons.Rounded.QueueMusic,
            preset = preset,
        )
    }

    if (result.size < 3) {
        val newest = tracks.sortedByDescending { it.dateAddedSeconds }.take(20)
        result += TopPickHeroModel(
            id = "pick_new_releases",
            eyebrow = "NEW RELEASE",
            title = "Fresh Additions",
            subtitle = if (newest.isNotEmpty()) "${newest.size} newest tracks" else "Add songs to build mix",
            artworkUri = newest.firstNotNullOfOrNull { it.artworkUri },
            gradient = listOf(Color(0xFF0EA5E9), Color(0xFF0F172A)),
            icon = Icons.Rounded.Bolt,
            tracks = newest,
        )
    }

    return result
}

@Composable
fun BitChordSectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = LocalBitChordColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BitChordDimens.PageGutter),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = colors.onBackground,
        )
        if (!actionLabel.isNullOrBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = if (onAction != null) {
                    Modifier
                        .clip(BitChordShapes.Pill)
                        .clickable(onClick = onAction)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                } else {
                    Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                },
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.accentRed,
                )
                if (onAction != null) {
                    Spacer(Modifier.width(3.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = colors.accentRed,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TopPickHeroCard(
    model: TopPickHeroModel,
    onClick: () -> Unit,
) {
    val colors = LocalBitChordColors.current
    Surface(
        onClick = onClick,
        shape = BitChordShapes.TopPick,
        color = colors.surfaceVariant,
        border = colors.rimBorder,
        modifier = Modifier
            .width(214.dp)
            .aspectRatio(3f / 4f),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Background gradient or artwork
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(model.gradient)),
            )
            if (!model.artworkUri.isNullOrBlank()) {
                AsyncImage(
                    model = model.artworkUri,
                    contentDescription = model.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.25f),
                                    Color.Black.copy(alpha = 0.15f),
                                    Color.Black.copy(alpha = 0.86f),
                                ),
                            ),
                        ),
                )
            }

            // Top eyebrow badge
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = model.icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = model.eyebrow,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
                    color = Color.White.copy(alpha = 0.92f),
                )
            }

            // Bottom title + Play glyph
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = model.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = model.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f))
                        .border(0.5.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Play",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ServiceShortcutCard(
    model: ServiceShortcutModel,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = BitChordShapes.MoodCard,
        border = LocalBitChordColors.current.rimBorder,
        modifier = Modifier
            .width(156.dp)
            .height(92.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(model.gradient))
                .padding(14.dp),
        ) {
            Icon(
                imageVector = model.icon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier
                    .size(22.dp)
                    .align(Alignment.TopEnd),
            )
            Column(modifier = Modifier.align(Alignment.BottomStart)) {
                Text(
                    text = model.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    text = model.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.80f),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun CompactRecentTrackRow(
    track: Track,
    isActive: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val colors = LocalBitChordColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(44.dp)) {
            BitChordArtworkImage(
                artworkUri = track.artworkUri,
                contentDescription = track.title,
                shape = BitChordShapes.MiniArt,
                modifier = Modifier.fillMaxSize(),
            )
            if (isActive) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(BitChordShapes.MiniArt)
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    BitChordPlayingEqIndicator(isPlaying = isPlaying, color = colors.accentRed)
                }
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title.ifBlank { "Untitled" },
                style = MaterialTheme.typography.titleSmall,
                color = if (isActive) colors.accentRed else colors.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist.ifBlank { "Unknown Artist" },
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.size(34.dp),
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.MusicNote,
                contentDescription = "Favorite",
                tint = if (isFavorite) colors.accentRed else colors.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(17.dp),
            )
        }
    }
}
