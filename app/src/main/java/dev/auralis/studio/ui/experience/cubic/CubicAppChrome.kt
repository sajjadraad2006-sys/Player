package dev.auralis.studio.ui.experience.cubic

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.ImportExport
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.auralis.studio.core.model.Track

enum class CubicTab(val label: String, val shortLabel: String, val icon: ImageVector) {
    QUICK_PICKS("Quick Picks", "Home", Icons.Rounded.Home),
    SONGS("Songs", "Songs", Icons.Rounded.MusicNote),
    ARTISTS("Artists", "Artists", Icons.Rounded.Person),
    ALBUMS("Albums", "Albums", Icons.Rounded.Album),
    PLAYLISTS("Playlists", "Lists", Icons.AutoMirrored.Rounded.PlaylistPlay),
    EXPORTIFY("Exportify", "Discover", Icons.Rounded.ImportExport),
}

enum class CubicOverlayRoute(val title: String) {
    NONE(""),
    SEARCH("Search & Discover"),
    HISTORY("Playback History"),
    STATISTICS("Listening Statistics"),
    SETTINGS("Cubic Settings"),
}

@Composable
fun CubicAppHeader(
    displayName: String,
    overlayRoute: CubicOverlayRoute,
    onBackFromOverlay: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenDrawer: () -> Unit,
    onTriggerSnakeGame: () -> Unit,
    onOpenRescueDiagnostics: () -> Unit,
    onOpenFeaturesHub: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCubicPalette.current
    val context = LocalContext.current
    val networkKind = remember(overlayRoute) { detectCubicNetworkKind(context) }
    var logoTapCount by remember { mutableIntStateOf(0) }

    val headerShape = RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)
    val headerBrush = Brush.verticalGradient(
        listOf(
            palette.background1.copy(alpha = 0.96f),
            palette.background1.copy(alpha = 0.88f),
        ),
    )

    Surface(
        shape = headerShape,
        color = Color.Transparent,
        shadowElevation = 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .shadow(8.dp, headerShape, clip = false)
            .clip(headerShape)
            .background(headerBrush),
    ) {
        Row(
            modifier = Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (overlayRoute != CubicOverlayRoute.NONE) {
                IconButton(onClick = onBackFromOverlay) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = palette.text,
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = overlayRoute.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            } else {
                // Brand Logo: 10 taps opens SnakeMiniGameDialog Easter egg
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(palette.accent, palette.accent.copy(alpha = 0.72f)),
                            ),
                        )
                        .clickable {
                            val next = logoTapCount + 1
                            if (next >= 10) {
                                logoTapCount = 0
                                onTriggerSnakeGame()
                            } else {
                                logoTapCount = next
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = "Cubic Logo",
                        tint = palette.onAccent,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Spacer(Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = displayName.ifBlank { "Cubic Music" },
                            style = MaterialTheme.typography.titleLarge,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(8.dp))
                        NetworkStatusChip(networkKind = networkKind)
                    }
                    if (logoTapCount in 5..9) {
                        Text(
                            text = "Tap ${10 - logoTapCount} more for Snake",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent,
                        )
                    }
                }
            }

            if (overlayRoute != CubicOverlayRoute.SEARCH) {
                IconButton(onClick = onOpenSearch) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search",
                        tint = palette.text,
                    )
                }
            }

            if (onOpenFeaturesHub != null) {
                IconButton(onClick = onOpenFeaturesHub) {
                    Icon(
                        imageVector = Icons.Rounded.DashboardCustomize,
                        contentDescription = "Studio Features Hub",
                        tint = palette.accent,
                    )
                }
            }

            IconButton(onClick = onOpenRescueDiagnostics) {
                Icon(
                    imageVector = Icons.Rounded.BugReport,
                    contentDescription = "Rescue Diagnostics",
                    tint = palette.textSecondary,
                )
            }

            IconButton(onClick = onOpenDrawer) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = "Menu",
                    tint = palette.text,
                )
            }
        }
    }
}

@Composable
private fun NetworkStatusChip(networkKind: CubicNetworkKind) {
    val palette = LocalCubicPalette.current
    val (icon, tint, label) = when (networkKind) {
        CubicNetworkKind.WIFI -> Triple(Icons.Rounded.Wifi, Color(0xFF34D399), "Wi-Fi")
        CubicNetworkKind.CELLULAR -> Triple(Icons.Rounded.CellTower, palette.accent, "Mobile")
        CubicNetworkKind.OFFLINE -> Triple(Icons.Rounded.WifiOff, palette.red, "Offline")
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(tint.copy(alpha = 0.14f))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun CubicNavigationBarHorizontal(
    selectedTab: CubicTab,
    onSelectTab: (CubicTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCubicPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(58.dp)
            .background(palette.background1.copy(alpha = 0.96f))
            .border(0.6.dp, Color.White.copy(alpha = if (palette.isDark) 0.08f else 0.18f))
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        CubicTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            val tint = if (selected) palette.accent else palette.textSecondary
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) palette.accent.copy(alpha = 0.13f) else Color.Transparent)
                    .clickable { onSelectTab(tab) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(tab.icon, contentDescription = tab.label, tint = tint, modifier = Modifier.size(20.dp))
                Spacer(Modifier.height(2.dp))
                Text(
                    text = tab.shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun CubicNavigationRailVertical(
    selectedTab: CubicTab,
    onSelectTab: (CubicTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCubicPalette.current
    Column(
        modifier = modifier
            .width(64.dp)
            .fillMaxHeight()
            .background(palette.background1.copy(alpha = 0.96f))
            .border(0.6.dp, Color.White.copy(alpha = if (palette.isDark) 0.08f else 0.18f))
            .verticalScroll(rememberScrollState())
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CubicTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            val tint = if (selected) palette.accent else palette.textSecondary
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) palette.accent.copy(alpha = 0.14f) else Color.Transparent)
                    .clickable { onSelectTab(tab) }
                    .padding(vertical = 8.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(tab.icon, contentDescription = tab.label, tint = tint, modifier = Modifier.size(20.dp))
                Spacer(Modifier.height(3.dp))
                Text(
                    text = tab.shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    color = tint,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CubicMiniPlayer(
    track: Track?,
    isPlaying: Boolean,
    isFavorite: Boolean,
    progress: Float,
    onTogglePlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onExpand: () -> Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (track == null) return
    val palette = LocalCubicPalette.current
    var dragAccumX by remember { mutableFloatStateOf(0f) }
    var dragAccumY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .cubicFrostedCard(cornerRadius = 12.dp)
            .pointerInput(track.uri) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccumX = 0f },
                    onHorizontalDrag = { _, dragAmount -> dragAccumX += dragAmount },
                    onDragEnd = {
                        if (dragAccumX > 70f) onPrevious()
                        else if (dragAccumX < -70f) onNext()
                        dragAccumX = 0f
                    },
                )
            }
            .pointerInput(track.uri) {
                detectVerticalDragGestures(
                    onDragStart = { dragAccumY = 0f },
                    onVerticalDrag = { _, dragAmount -> dragAccumY += dragAmount },
                    onDragEnd = {
                        if (dragAccumY < -45f) onExpand()
                        dragAccumY = 0f
                    },
                )
            }
            .combinedClickable(
                onClick = onExpand,
                onLongClick = onOpenQueue,
            )
            .padding(horizontal = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Artwork with NowPlayingProgressOutline rainbow perimeter ring
            Box(
                modifier = Modifier.size(52.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 2.6.dp.toPx()
                    drawRoundRect(
                        color = palette.textDisabled.copy(alpha = 0.25f),
                        topLeft = Offset(stroke / 2f, stroke / 2f),
                        size = Size(size.width - stroke, size.height - stroke),
                        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                        style = Stroke(width = stroke),
                    )
                    val clamped = progress.coerceIn(0f, 1f)
                    if (clamped > 0.005f) {
                        drawArc(
                            brush = Brush.sweepGradient(CubicRainbowColors),
                            startAngle = -90f,
                            sweepAngle = 360f * clamped,
                            useCenter = false,
                            topLeft = Offset(stroke / 2f, stroke / 2f),
                            size = Size(size.width - stroke, size.height - stroke),
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                    }
                }
                CubicThumbnail(
                    artworkUri = track.artworkUri,
                    contentDescription = track.title,
                    size = 44.dp,
                    cornerRadius = 10.dp,
                )
            }

            Spacer(Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title.ifBlank { "Untitled Track" },
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.text,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(),
                )
                Text(
                    text = track.artist.ifBlank { "Unknown Artist" },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(),
                )
            }

            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (isFavorite) palette.accent else palette.textSecondary,
                    modifier = Modifier.size(19.dp),
                )
            }

            IconButton(onClick = onPrevious, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = palette.text,
                    modifier = Modifier.size(21.dp),
                )
            }

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(palette.accent)
                    .clickable(onClick = onTogglePlay),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = palette.onAccent,
                    modifier = Modifier.size(20.dp),
                )
            }

            IconButton(onClick = onNext, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = palette.text,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
}

@Composable
fun CubicHamburgerDrawer(
    visible: Boolean,
    displayName: String,
    activeThemeMode: CubicThemeMode,
    totalTracksCount: Int,
    onDismiss: () -> Unit,
    onNavigateHome: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenStatistics: () -> Unit,
    onOpenRewind: () -> Unit,
    onOpenRescueDiagnostics: () -> Unit,
    onOpenExperienceSwitcher: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFeaturesHub: (() -> Unit)? = null,
    onOpenCustomization: (() -> Unit)? = null,
    onOpenDualDeck: (() -> Unit)? = null,
    onOpenEqualizer: (() -> Unit)? = null,
    eightDActive: Boolean = false,
    deckBPlaying: Boolean = false,
) {
    val palette = LocalCubicPalette.current
    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(180)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.56f))
                    .clickable(onClick = onDismiss),
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(tween(240)) { it },
            exit = slideOutHorizontally(tween(200)) { it },
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            Column(
                modifier = Modifier
                    .width(260.dp)
                    .fillMaxHeight()
                    .background(palette.background1)
                    .border(0.7.dp, Color.White.copy(alpha = 0.1f))
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = displayName.ifBlank { "Cubic Music" },
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.text,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = "${activeThemeMode.label} · $totalTracksCount tracks",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Menu", tint = palette.textSecondary)
                    }
                }

                HorizontalDivider(color = palette.background3.copy(alpha = 0.4f))

                DrawerNavItem(Icons.Rounded.Home, "Quick Picks & Home", palette.accent) {
                    onDismiss()
                    onNavigateHome()
                }
                DrawerNavItem(Icons.Rounded.History, "Listening History", palette.text) {
                    onDismiss()
                    onOpenHistory()
                }
                DrawerNavItem(Icons.Rounded.BarChart, "Statistics & Insights", palette.text) {
                    onDismiss()
                    onOpenStatistics()
                }
                DrawerNavItem(Icons.Rounded.AutoAwesome, "Cubic Rewind Story", Color(0xFFF59E0B)) {
                    onDismiss()
                    onOpenRewind()
                }
                DrawerNavItem(Icons.Rounded.BugReport, "Rescue & Diagnostics", Color(0xFF38BDF8)) {
                    onDismiss()
                    onOpenRescueDiagnostics()
                }

                HorizontalDivider(color = palette.background3.copy(alpha = 0.4f))

                if (onOpenFeaturesHub != null) {
                    DrawerNavItem(Icons.Rounded.DashboardCustomize, "Studio Features Hub", palette.accent) {
                        onDismiss()
                        onOpenFeaturesHub()
                    }
                }
                if (onOpenCustomization != null) {
                    DrawerNavItem(Icons.Rounded.Palette, "Studio Customization", palette.accent) {
                        onDismiss()
                        onOpenCustomization()
                    }
                }
                if (onOpenDualDeck != null) {
                    DrawerNavItem(
                        Icons.Rounded.Equalizer,
                        if (deckBPlaying) "Dual-Deck DJ Mix · LIVE" else "Dual-Deck DJ Mix",
                        if (deckBPlaying) Color(0xFFEC4899) else palette.text,
                    ) {
                        onDismiss()
                        onOpenDualDeck()
                    }
                }
                if (onOpenEqualizer != null) {
                    DrawerNavItem(
                        Icons.Rounded.Headphones,
                        if (eightDActive) "8D Spatial & Equalizer · ON" else "8D Spatial & Equalizer",
                        if (eightDActive) Color(0xFF38BDF8) else palette.text,
                    ) {
                        onDismiss()
                        onOpenEqualizer()
                    }
                }

                DrawerNavItem(Icons.Rounded.SwapHoriz, "Switch App Experience", palette.accent) {
                    onDismiss()
                    onOpenExperienceSwitcher()
                }
                DrawerNavItem(Icons.Rounded.Settings, "Cubic Settings", palette.text) {
                    onDismiss()
                    onOpenSettings()
                }
            }
        }
    }
}

@Composable
private fun DrawerNavItem(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    val palette = LocalCubicPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.background2.copy(alpha = 0.42f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.titleSmall, color = palette.text)
    }
}
