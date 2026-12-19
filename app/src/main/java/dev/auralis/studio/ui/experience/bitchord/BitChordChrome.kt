package dev.auralis.studio.ui.experience.bitchord

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Queue
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.ui.experience.shared.ArtworkVisualPalette
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class BitChordTab(
    val label: String,
    val icon: ImageVector,
) {
    HOME("Home", Icons.Rounded.Home),
    EXPLORE("Explore", Icons.Rounded.Explore),
    LIBRARY("Library", Icons.Rounded.LibraryMusic),
    SEARCH("Search", Icons.Rounded.Search),
}

@Composable
fun FrostedTopBar(
    title: String,
    subtitle: String? = null,
    showBack: Boolean = false,
    onBack: () -> Unit = {},
    isCollapsed: Boolean = false,
    downloadProgress: Float? = null,
    activeDownloadCount: Int = 0,
    onOpenDownloads: () -> Unit,
    onOpenReplay: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExperiencePicker: () -> Unit,
    onOpenFeaturesHub: (() -> Unit)? = null,
    topPalette: ArtworkVisualPalette? = null,
    modifier: Modifier = Modifier,
) {
    val colors = LocalBitChordColors.current
    val topScrimBrush = remember(colors.background, topPalette, isCollapsed) {
        val tint = topPalette?.topScrim?.copy(alpha = 0.28f)
            ?: colors.background.copy(alpha = 0.94f)
        Brush.verticalGradient(
            colors = listOf(
                tint,
                colors.background.copy(alpha = if (isCollapsed) 0.90f else 0.72f),
                colors.background.copy(alpha = 0f),
            ),
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(topScrimBrush)
            .statusBarsPadding()
            .padding(horizontal = BitChordDimens.PageGutter, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                if (showBack) {
                    FrostedCircleControl(
                        onClick = onBack,
                        contentDescription = "Back",
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.onBackground,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                }

                AnimatedVisibility(
                    visible = isCollapsed || showBack,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(180)),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (!isCollapsed && !showBack) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.displayLarge,
                        color = colors.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            // Right control cluster
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (activeDownloadCount > 0 || downloadProgress != null) {
                    TopBarDownloadButton(
                        progress = downloadProgress ?: 0f,
                        count = activeDownloadCount,
                        onClick = onOpenDownloads,
                    )
                }

                FrostedCircleControl(
                    onClick = onOpenReplay,
                    contentDescription = "BitChord Replay",
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Replay",
                        tint = colors.accentRed,
                        modifier = Modifier.size(19.dp),
                    )
                }

                if (onOpenFeaturesHub != null) {
                    FrostedCircleControl(
                        onClick = onOpenFeaturesHub,
                        contentDescription = "Features Hub",
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DashboardCustomize,
                            contentDescription = "Features Hub",
                            tint = colors.onBackground,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }

                FrostedCircleControl(
                    onClick = onOpenSettings,
                    contentDescription = "Settings",
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = colors.onBackground,
                        modifier = Modifier.size(19.dp),
                    )
                }

                // Experience Switcher / Profile pill
                Surface(
                    onClick = onOpenExperiencePicker,
                    shape = BitChordShapes.SquirclePill,
                    color = colors.glassFill,
                    border = colors.rimBorder,
                    modifier = Modifier.height(BitChordDimens.TopControlSize),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(colors.accentRed),
                        )
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = "Switch Experience",
                            tint = colors.onBackground,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        if (!subtitle.isNullOrBlank() && !isCollapsed) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
fun FrostedCircleControl(
    onClick: () -> Unit,
    contentDescription: String,
    size: Dp = BitChordDimens.TopControlSize,
    content: @Composable () -> Unit,
) {
    val colors = LocalBitChordColors.current
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = colors.glassFill,
        border = colors.rimBorder,
        modifier = Modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
fun TopBarDownloadButton(
    progress: Float,
    count: Int,
    onClick: () -> Unit,
) {
    val colors = LocalBitChordColors.current
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(300),
        label = "dl_ring",
    )
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = colors.glassFill,
        border = colors.rimBorder,
        modifier = Modifier.size(BitChordDimens.TopControlSize),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(30.dp)) {
                val stroke = 2.5.dp.toPx()
                drawArc(
                    color = colors.outline,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = stroke),
                )
                drawArc(
                    color = colors.accentRed,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress.coerceAtLeast(0.08f),
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
            if (count > 1) {
                Text(
                    text = "$count",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground,
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = "Downloads",
                    tint = colors.accentRed,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
fun FloatingBottomBar(
    selectedTab: BitChordTab,
    onSelectTab: (BitChordTab) -> Unit,
    liquidGlassEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalBitChordColors.current
    val tabs = BitChordTab.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)

    val pillFill = when {
        liquidGlassEnabled && colors.isDark -> Color(0xCC18181B)
        liquidGlassEnabled && !colors.isDark -> Color(0xDDF8F8FA)
        colors.isDark -> Color(0xEB131316)
        else -> Color(0xF0F7F7FA)
    }

    val barModifier = modifier
        .widthIn(max = BitChordDimens.FloatingBarMaxWidth)
        .fillMaxWidth()
        .padding(horizontal = BitChordDimens.NavBarGutter)
        .height(64.dp)
        .shadow(
            elevation = 20.dp,
            shape = BitChordShapes.Pill,
            ambientColor = Color.Black.copy(alpha = 0.35f),
            spotColor = Color.Black.copy(alpha = 0.35f),
        )
        .clip(BitChordShapes.Pill)
        .border(0.5.dp, colors.glassRim, BitChordShapes.Pill)

    Box(modifier = barModifier) {
        // Optional subtle Liquid Glass refractive sheen layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (liquidGlassEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Modifier.graphicsLayer {
                            renderEffect = RenderEffect.createBlurEffect(
                                10f,
                                10f,
                                Shader.TileMode.CLAMP,
                            ).asComposeRenderEffect()
                        }
                    } else {
                        Modifier
                    }
                )
                .background(
                    brush = if (liquidGlassEnabled) {
                        Brush.verticalGradient(
                            colors = listOf(
                                pillFill.copy(alpha = 0.88f),
                                pillFill.copy(alpha = 0.96f),
                            ),
                        )
                    } else {
                        Brush.verticalGradient(listOf(pillFill, pillFill))
                    },
                ),
        )

        if (liquidGlassEnabled) {
            // Top specular glass highlight
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = if (colors.isDark) 0.24f else 0.70f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 6.dp),
        ) {
            val slotWidth = maxWidth / tabs.size
            val indicatorOffset by animateDpAsState(
                targetValue = slotWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = 320f,
                ),
                label = "nav_pill_offset",
            )

            // Sliding indicator pill
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .clip(BitChordShapes.Pill)
                    .background(
                        if (colors.isDark) {
                            Color.White.copy(alpha = if (liquidGlassEnabled) 0.14f else 0.11f)
                        } else {
                            Color.Black.copy(alpha = 0.08f)
                        },
                    )
                    .border(
                        width = 0.5.dp,
                        color = if (liquidGlassEnabled) colors.glassRim else Color.Transparent,
                        shape = BitChordShapes.Pill,
                    ),
            )

            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.08f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "tab_scale",
                    )
                    val contentColor = if (isSelected) colors.accentRed else colors.onSurfaceVariant

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(BitChordShapes.Pill)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelectTab(tab) },
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = contentColor,
                            modifier = Modifier
                                .size(24.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            letterSpacing = 0.4.sp,
                            color = contentColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Stacked 56.dp capsule mini-player:
 * - 40.dp rounded 8.dp artwork
 * - Play/Pause + Next ONLY (strictly NO progress bar on mini-player)
 * - Horizontal swipe skips prev/next
 * - Tap or drag up opens Full Player sheet
 */
@Composable
fun BitChordMiniPlayer(
    track: Track,
    isPlaying: Boolean,
    liquidGlassEnabled: Boolean,
    onTogglePlay: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalBitChordColors.current
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 72.dp.toPx() }
    val dragUpThresholdPx = with(density) { 44.dp.toPx() }

    val horizontalDrag = remember { Animatable(0f) }
    var verticalDragAccum by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()

    val capsuleColor = if (colors.isDark) {
        if (liquidGlassEnabled) Color(0xDB1A1A1E) else Color(0xF018181B)
    } else {
        Color(0xF5F5F5F7)
    }

    Surface(
        modifier = modifier
            .widthIn(max = BitChordDimens.FloatingBarMaxWidth)
            .fillMaxWidth()
            .padding(horizontal = BitChordDimens.BarGutter)
            .height(BitChordDimens.MiniPlayerHeight)
            .offset { IntOffset(horizontalDrag.value.roundToInt(), 0) }
            .shadow(
                elevation = 16.dp,
                shape = BitChordShapes.Pill,
                ambientColor = Color.Black.copy(alpha = 0.30f),
                spotColor = Color.Black.copy(alpha = 0.30f),
            )
            .pointerInput(track.uri) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, dragAmount ->
                        scope.launch {
                            horizontalDrag.snapTo((horizontalDrag.value + dragAmount).coerceIn(-220f, 220f))
                        }
                    },
                    onDragEnd = {
                        val delta = horizontalDrag.value
                        if (delta <= -swipeThresholdPx) {
                            onSkipNext()
                        } else if (delta >= swipeThresholdPx) {
                            onSkipPrevious()
                        }
                        scope.launch {
                            horizontalDrag.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                        }
                    },
                    onDragCancel = {
                        scope.launch { horizontalDrag.animateTo(0f) }
                    },
                )
            }
            .pointerInput(track.uri) {
                detectVerticalDragGestures(
                    onDragStart = { verticalDragAccum = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        verticalDragAccum += dragAmount
                    },
                    onDragEnd = {
                        if (verticalDragAccum < -dragUpThresholdPx) {
                            onExpand()
                        }
                        verticalDragAccum = 0f
                    },
                    onDragCancel = { verticalDragAccum = 0f },
                )
            },
        shape = BitChordShapes.Pill,
        color = capsuleColor,
        border = colors.rimBorder,
        onClick = onExpand,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 10.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BitChordArtworkImage(
                artworkUri = track.artworkUri,
                contentDescription = track.title,
                modifier = Modifier
                    .size(BitChordDimens.MiniArtSize)
                    .clip(BitChordShapes.MiniArt),
            )

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title.ifBlank { "Untitled Track" },
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (track.artist.isNotBlank()) {
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            IconButton(
                onClick = onTogglePlay,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = colors.onBackground,
                    modifier = Modifier.size(28.dp),
                )
            }

            IconButton(
                onClick = onSkipNext,
                modifier = Modifier.size(38.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = colors.onBackground,
                    modifier = Modifier
                        .size(25.dp)
                        .graphicsLayer { scaleY = 0.88f },
                )
            }
        }
    }
}

@Composable
fun BitChordArtworkImage(
    artworkUri: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp),
    placeholderTint: Color = LocalBitChordColors.current.accentRed,
) {
    val colors = LocalBitChordColors.current
    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (!artworkUri.isNullOrBlank()) {
            AsyncImage(
                model = artworkUri,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = contentDescription,
                tint = placeholderTint.copy(alpha = 0.85f),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
fun BitChordPlayingEqIndicator(
    isPlaying: Boolean,
    color: Color = LocalBitChordColors.current.accentRed,
    modifier: Modifier = Modifier,
) {
    val bars = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "eq_bars")
        val bar1 by transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
            label = "b1",
        )
        val bar2 by transition.animateFloat(
            initialValue = 0.9f,
            targetValue = 0.3f,
            animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
            label = "b2",
        )
        val bar3 by transition.animateFloat(
            initialValue = 0.4f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(tween(360), RepeatMode.Reverse),
            label = "b3",
        )
        listOf(bar1, bar2, bar3)
    } else {
        listOf(0.3f, 0.3f, 0.3f)
    }

    Row(
        modifier = modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        bars.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight(frac)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(color),
            )
        }
    }
}

@Composable
fun BitChordTrackRow(
    track: Track,
    isActive: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    isDownloaded: Boolean = false,
    trackNumber: Int? = null,
    onClick: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDeleteDownload: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = LocalBitChordColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BitChordDimens.PageGutter, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (trackNumber != null) {
                Box(
                    modifier = Modifier.width(28.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (isActive) {
                        BitChordPlayingEqIndicator(isPlaying = isPlaying, color = colors.accentRed)
                    } else {
                        Text(
                            text = "$trackNumber",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
            } else {
                Box(modifier = Modifier.size(52.dp)) {
                    BitChordArtworkImage(
                        artworkUri = track.artworkUri,
                        contentDescription = track.title,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (isActive) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            BitChordPlayingEqIndicator(isPlaying = isPlaying, color = colors.accentRed)
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title.ifBlank { "Untitled" },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isActive) colors.accentRed else colors.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isDownloaded) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Downloaded",
                            tint = colors.accentRed,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Text(
                        text = buildString {
                            append(track.artist.ifBlank { "Unknown Artist" })
                            if (track.durationMs > 0L) {
                                append(" · ")
                                append(formatBitChordDuration(track.durationMs))
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (isFavorite) colors.accentRed else colors.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More options",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(19.dp),
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = colors.surfaceVariant,
                ) {
                    DropdownMenuItem(
                        text = { Text("Play Next") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, null) },
                        onClick = {
                            menuExpanded = false
                            onPlayNext()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Add to Queue") },
                        leadingIcon = { Icon(Icons.Rounded.Queue, null) },
                        onClick = {
                            menuExpanded = false
                            onAddToQueue()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Add to Playlist") },
                        leadingIcon = { Icon(Icons.Rounded.PlaylistAdd, null) },
                        onClick = {
                            menuExpanded = false
                            onAddToPlaylist()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(if (isFavorite) "Remove Favorite" else "Add to Favorites") },
                        leadingIcon = {
                            Icon(
                                if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                null,
                                tint = colors.accentRed,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onToggleFavorite()
                        },
                    )
                    if (onDeleteDownload != null) {
                        DropdownMenuItem(
                            text = { Text("Delete Download", color = colors.accentRed) },
                            onClick = {
                                menuExpanded = false
                                onDeleteDownload()
                            },
                        )
                    }
                }
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(
                start = if (trackNumber != null) 52.dp else 80.dp,
                end = BitChordDimens.PageGutter,
            ),
            color = colors.divider,
        )
    }
}

fun formatBitChordDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%d:%02d", mins, secs)
    }
}

fun parseHexColorSafe(hex: String, fallback: Color = BitChordPaletteTokens.AccentRed): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrElse { fallback }
}
