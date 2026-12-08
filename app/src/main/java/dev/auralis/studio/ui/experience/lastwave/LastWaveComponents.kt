package dev.auralis.studio.ui.experience.lastwave

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import dev.auralis.studio.core.database.PlaylistEntity
import dev.auralis.studio.core.model.LastWaveNavMode
import dev.auralis.studio.core.model.SharedUrlResolution
import dev.auralis.studio.core.model.Track
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class LastWaveTab(val label: String, val icon: ImageVector) {
    FEED("Feed", Icons.Rounded.Home),
    STATS("Stats", Icons.Rounded.BarChart),
    PLAYLISTS("Playlists", Icons.Rounded.LibraryMusic),
}

// ── Time Helpers ─────────────────────────────────────────────────────────────

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%d:%02d", m, s)
    }
}

fun timeOfDayGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Late night"
    }
}

// ── Artwork Thumbnail ────────────────────────────────────────────────────────

@Composable
fun TrackArtwork(
    artworkUri: String?,
    modifier: Modifier = Modifier,
    shape: Shape = LastWaveShapes.Artwork,
    placeholderTint: Color = MaterialTheme.colorScheme.primary,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.surfaceContainerHighest,
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = placeholderTint.copy(alpha = 0.65f),
            modifier = Modifier.size(22.dp),
        )
        if (!artworkUri.isNullOrBlank()) {
            AsyncImage(
                model = artworkUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

// ── ExpressiveHeader (24dp bottom corners, Greeting, Search, Mic, Sleep Badge, Quick Actions) ──

@Composable
fun ExpressiveHeader(
    brandTitle: String,
    subtitle: String,
    sleepTimerRemainingMs: Long?,
    onOpenSearch: () -> Unit,
    onVoiceOrRecognize: (String?) -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenQuickActions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalLastWaveTokens.current
    val context = LocalContext.current
    var showRecognitionFallback by remember { mutableStateOf(false) }

    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                onVoiceOrRecognize(spoken)
            }
        }
    }

    Surface(
        shape = LastWaveShapes.HeaderBottom,
        color = tokens.glassWash,
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = tokens.borderSubtle,
                shape = LastWaveShapes.HeaderBottom,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = brandTitle.ifBlank { "LastWave" },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (sleepTimerRemainingMs != null && sleepTimerRemainingMs > 0L) {
                        Surface(
                            onClick = onOpenSleepTimer,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.height(34.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Timer,
                                    contentDescription = "Sleep Timer",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = formatDuration(sleepTimerRemainingMs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    HeaderActionCircle(
                        icon = Icons.Rounded.Search,
                        contentDescription = "Search",
                        onClick = onOpenSearch,
                    )

                    HeaderActionCircle(
                        icon = Icons.Rounded.Mic,
                        contentDescription = "Voice & Audio Recognition",
                        onClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak track, artist, or mood")
                            }
                            if (intent.resolveActivity(context.packageManager) != null) {
                                voiceLauncher.launch(intent)
                            } else {
                                showRecognitionFallback = true
                            }
                        },
                    )

                    Surface(
                        onClick = onOpenQuickActions,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(38.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = "Quick Actions",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRecognitionFallback) {
        VoiceRecognitionDialog(
            onQuerySubmit = { q ->
                showRecognitionFallback = false
                onVoiceOrRecognize(q)
            },
            onDismiss = { showRecognitionFallback = false },
        )
    }
}

@Composable
private fun HeaderActionCircle(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val tokens = LocalLastWaveTokens.current
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .size(38.dp)
            .border(1.dp, tokens.borderSubtle, CircleShape),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

// ── Voice / Audio Recognition Quick Dialog ───────────────────────────────────

@Composable
fun VoiceRecognitionDialog(
    onQuerySubmit: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var manualPrompt by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.GraphicEq, null, tint = MaterialTheme.colorScheme.primary)
                Text("Audio & Voice Match", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Type lyrics, hummed title, or mood keywords to jump straight into search across local & online providers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = manualPrompt,
                    onValueChange = { manualPrompt = it },
                    placeholder = { Text("e.g. midnight synthwave, lo-fi rain") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (manualPrompt.isNotBlank()) onQuerySubmit(manualPrompt.trim()) },
                enabled = manualPrompt.isNotBlank(),
            ) {
                Text("Find Track")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

// ── LiquidNavigationBar (3 modes: LIQUID_PILL, FLOATING_DOCK, CLASSIC_BAR) ──

@Composable
fun LiquidNavigationBar(
    selectedTab: LastWaveTab,
    navMode: LastWaveNavMode,
    onSelectTab: (LastWaveTab) -> Unit,
    currentTrack: Track?,
    isPlaying: Boolean,
    progress: Float,
    isLiked: Boolean,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenPlayer: () -> Unit,
    showMiniPlayer: Boolean,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalLastWaveTokens.current
    val haptic = LocalHapticFeedback.current
    val tabs = LastWaveTab.entries

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (navMode) {
            LastWaveNavMode.FLOATING_DOCK -> {
                // Collapsed Dock: compact nav pill on the left + docked LastWaveMiniPlayer beside it!
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = tokens.surfaceContainer.copy(alpha = 0.94f),
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .height(60.dp)
                            .border(1.dp, tokens.borderSubtle, CircleShape),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            tabs.forEach { tab ->
                                val active = tab == selectedTab
                                Surface(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectTab(tab)
                                    },
                                    shape = CircleShape,
                                    color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    modifier = Modifier.size(44.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = tab.label,
                                            tint = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(21.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (showMiniPlayer && currentTrack != null) {
                        LastWaveMiniPlayer(
                            track = currentTrack,
                            isPlaying = isPlaying,
                            progress = progress,
                            isLiked = isLiked,
                            compactDock = true,
                            onTogglePlay = onTogglePlay,
                            onNext = onNext,
                            onPrevious = onPrevious,
                            onToggleLike = onToggleLike,
                            onExpand = onOpenPlayer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            LastWaveNavMode.CLASSIC_BAR -> {
                // Compact M3 Pill with expanding active label
                if (showMiniPlayer && currentTrack != null) {
                    LastWaveMiniPlayer(
                        track = currentTrack,
                        isPlaying = isPlaying,
                        progress = progress,
                        isLiked = isLiked,
                        compactDock = false,
                        onTogglePlay = onTogglePlay,
                        onNext = onNext,
                        onPrevious = onPrevious,
                        onToggleLike = onToggleLike,
                        onExpand = onOpenPlayer,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = tokens.surfaceContainer.copy(alpha = 0.96f),
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .border(1.dp, tokens.borderSubtle, RoundedCornerShape(30.dp)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        tabs.forEach { tab ->
                            val active = tab == selectedTab
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTab(tab)
                                },
                                shape = CircleShape,
                                color = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                modifier = Modifier.height(44.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = if (active) 18.dp else 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(21.dp),
                                    )
                                    AnimatedVisibility(visible = active) {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            LastWaveNavMode.LIQUID_PILL -> {
                // Liquid Glass 64dp floating pill with continuous sliding & scrubbable liquid bubble highlight
                if (showMiniPlayer && currentTrack != null) {
                    LastWaveMiniPlayer(
                        track = currentTrack,
                        isPlaying = isPlaying,
                        progress = progress,
                        isLiked = isLiked,
                        compactDock = false,
                        onTogglePlay = onTogglePlay,
                        onNext = onNext,
                        onPrevious = onPrevious,
                        onToggleLike = onToggleLike,
                        onExpand = onOpenPlayer,
                    )
                }
                LiquidGlassPillNav(
                    tabs = tabs,
                    selectedTab = selectedTab,
                    onSelectTab = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(it)
                    },
                )
            }
        }
    }
}

@Composable
private fun LiquidGlassPillNav(
    tabs: List<LastWaveTab>,
    selectedTab: LastWaveTab,
    onSelectTab: (LastWaveTab) -> Unit,
) {
    val tokens = LocalLastWaveTokens.current
    var dragFrac by remember { mutableStateOf<Float?>(null) }
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)

    val bubbleFraction by animateFloatAsState(
        targetValue = dragFrac ?: selectedIndex.toFloat(),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "liquidBubbleIndex",
    )

    val railTint = if (tokens.isDark) {
        tokens.surfaceLow.copy(alpha = 0.84f)
    } else {
        Color.White.copy(alpha = 0.88f)
    }

    Surface(
        shape = CircleShape,
        color = railTint,
        shadowElevation = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (tokens.isDark) 0.22f else 0.7f),
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                    ),
                ),
                shape = CircleShape,
            ),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp)
                .pointerInput(tabs.size) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val targetIdx = (dragFrac ?: selectedIndex.toFloat())
                                .roundToInt()
                                .coerceIn(0, tabs.lastIndex)
                            dragFrac = null
                            onSelectTab(tabs[targetIdx])
                        },
                        onDragCancel = { dragFrac = null },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val slotW = size.width.toFloat() / tabs.size
                            val idxFloat = ((change.position.x / slotW) - 0.5f)
                                .coerceIn(-0.18f, tabs.lastIndex + 0.18f)
                            dragFrac = idxFloat
                        },
                    )
                },
        ) {
            val slotWidth = maxWidth / tabs.size
            val bubbleOffset by animateDpAsState(
                targetValue = slotWidth * bubbleFraction.coerceIn(0f, tabs.lastIndex.toFloat()),
                animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium),
                label = "bubbleOffset",
            )

            // Sliding convex liquid bubble highlight
            Box(
                modifier = Modifier
                    .offset(x = bubbleOffset)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f),
                            ),
                        ),
                    )
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                        shape = CircleShape,
                    ),
            )

            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEachIndexed { idx, tab ->
                    val isSelected = idx == selectedIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable { onSelectTab(tab) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
    }
}

// ── LastWaveMiniPlayer ───────────────────────────────────────────────────────

@Composable
fun LastWaveMiniPlayer(
    track: Track,
    isPlaying: Boolean,
    progress: Float,
    isLiked: Boolean,
    compactDock: Boolean,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleLike: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalLastWaveTokens.current
    val haptic = LocalHapticFeedback.current
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    Surface(
        shape = RoundedCornerShape(if (compactDock) 28.dp else 22.dp),
        color = tokens.surfaceHigh.copy(alpha = 0.96f),
        shadowElevation = 10.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp)
            .graphicsLayer { translationX = dragOffsetX * 0.35f }
            .border(1.dp, tokens.borderSubtle, RoundedCornerShape(if (compactDock) 28.dp else 22.dp))
            .pointerInput(track.uri) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (dragOffsetX < -60f) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNext()
                        } else if (dragOffsetX > 60f) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPrevious()
                        }
                        dragOffsetX = 0f
                    },
                    onDragCancel = { dragOffsetX = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        dragOffsetX += dragAmount
                    },
                )
            }
            .pointerInput(track.uri) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (dragOffsetY < -40f) onExpand()
                        dragOffsetY = 0f
                    },
                    onDragCancel = { dragOffsetY = 0f },
                    onVerticalDrag = { _, dragAmount -> dragOffsetY += dragAmount },
                )
            }
            .clickable { onExpand() },
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrackArtwork(
                    artworkUri = track.artworkUri,
                    modifier = Modifier.size(42.dp),
                    shape = RoundedCornerShape(if (compactDock) 21.dp else 12.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title.ifBlank { "Untitled Track" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(),
                    )
                    Text(
                        text = track.artist.ifBlank { "Unknown Artist" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!compactDock) {
                    IconButton(onClick = onToggleLike, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Like",
                            tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
                Surface(
                    onClick = onTogglePlay,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play or Pause",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                if (!compactDock) {
                    IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
            }

            // Thin bottom progress indicator
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.Transparent,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .height(2.5.dp)
                    .clip(CircleShape),
            )
        }
    }
}

// ── DraggableNowPlayingButton (64dp Floating Circular Art Orb) ───────────────

@Composable
fun DraggableNowPlayingButton(
    track: Track,
    isPlaying: Boolean,
    progress: Float,
    onClick: () -> Unit,
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    var offsetX by remember { mutableFloatStateOf(with(density) { 16.dp.toPx() }) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)

    Box(
        modifier = modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .size(64.dp)
            .shadow(12.dp, CircleShape)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    offsetX = (offsetX + dragAmount.x).coerceIn(0f, 900f)
                    offsetY = (offsetY + dragAmount.y).coerceIn(-1200f, 220f)
                }
            }
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        TrackArtwork(
            artworkUri = track.artworkUri,
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape),
            shape = CircleShape,
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 3.5.dp.toPx()
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = primaryColor,
                startAngle = -90f,
                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Surface(
            onClick = onTogglePlay,
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.52f),
            modifier = Modifier.size(26.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

// ── LastWaveTrackRow (16dp expressive row) ───────────────────────────────────

@Composable
fun LastWaveTrackRow(
    track: Track,
    isPlayingCurrent: Boolean,
    isLiked: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingBadge: String? = null,
) {
    val tokens = LocalLastWaveTokens.current
    Surface(
        onClick = onClick,
        shape = LastWaveShapes.TrackRow,
        color = if (isPlayingCurrent) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        } else {
            tokens.surfaceContainer
        },
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = if (isPlayingCurrent) 1.dp else 0.5.dp,
                color = if (isPlayingCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else tokens.borderSubtle,
                shape = LastWaveShapes.TrackRow,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TrackArtwork(
                artworkUri = track.artworkUri,
                modifier = Modifier.size(48.dp),
                shape = LastWaveShapes.Artwork,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title.ifBlank { "Untitled Track" },
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isPlayingCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = buildString {
                            append(track.artist.ifBlank { "Unknown Artist" })
                            if (track.durationMs > 0L) {
                                append(" · ")
                                append(formatDuration(track.durationMs))
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (trailingBadge != null) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = trailingBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
            if (isLiked) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(16.dp),
                )
            }
            IconButton(onClick = onMoreClick, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Track options",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

// ── Quick Actions Sheet ──────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LastWaveQuickActionsSheet(
    sleepTimerRemainingMs: Long?,
    onOpenSettings: () -> Unit,
    onOpenCustomization: () -> Unit = onOpenSettings,
    onOpenFeaturesHub: () -> Unit = onOpenSettings,
    onOpenStats: () -> Unit,
    onOpenRewind: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenExperiencePicker: () -> Unit,
    onOpenLinkResolver: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "LastWave Quick Actions",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
            )
            QuickActionRow(
                icon = Icons.Rounded.DashboardCustomize,
                title = "Unified Features Hub",
                subtitle = "Dual-Deck DJ Mix, 8D Spatial Studio, Signal Path & Tools",
                onClick = { onDismiss(); onOpenFeaturesHub() },
            )
            QuickActionRow(
                icon = Icons.Rounded.Settings,
                title = "Unified Customization Studio",
                subtitle = "Player shapes, 9 seekbars, shaders, lyrics & dynamic colors",
                onClick = { onDismiss(); onOpenCustomization() },
            )
            QuickActionRow(
                icon = Icons.Rounded.Style,
                title = "Switch App Experience",
                subtitle = "Try Lyrune, BitChord, Cubic, or LastWave",
                onClick = { onDismiss(); onOpenExperiencePicker() },
            )
            QuickActionRow(
                icon = Icons.Rounded.AutoAwesome,
                title = "Rewind Story Deck",
                subtitle = "Interactive summary of your listening journey",
                onClick = { onDismiss(); onOpenRewind() },
            )
            QuickActionRow(
                icon = Icons.Rounded.BarChart,
                title = "Listening Statistics",
                subtitle = "Consistency ring, weekly rhythm & records",
                onClick = { onDismiss(); onOpenStats() },
            )
            QuickActionRow(
                icon = Icons.Rounded.Timer,
                title = "Sleep Timer",
                subtitle = sleepTimerRemainingMs?.let { "Active · ${formatDuration(it)} left" } ?: "Set timer or end-of-track stop",
                onClick = { onDismiss(); onOpenSleepTimer() },
            )
            QuickActionRow(
                icon = Icons.Rounded.Link,
                title = "Resolve Shared Media Link",
                subtitle = "Paste a YouTube or stream URL to inspect & play",
                onClick = { onDismiss(); onOpenLinkResolver() },
            )
            QuickActionRow(
                icon = Icons.Rounded.Settings,
                title = "Settings & Customization",
                subtitle = "Theme presets, DSP engine, library & backups",
                onClick = { onDismiss(); onOpenSettings() },
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun QuickActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = LastWaveShapes.TrackRow,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ── Track Context Menu Sheet & Playlist Picker ───────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackContextMenuSheet(
    track: Track,
    isLiked: Boolean,
    onToggleLike: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDeleteDownload: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TrackArtwork(track.artworkUri, modifier = Modifier.size(48.dp))
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(track.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(track.artist.ifBlank { "Unknown Artist" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            QuickActionRow(
                icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                title = if (isLiked) "Remove from Favorites" else "Add to Favorites",
                subtitle = "Update your favorite tracks",
                onClick = { onToggleLike(); onDismiss() },
            )
            QuickActionRow(
                icon = Icons.Rounded.QueuePlayNext,
                title = "Play Next",
                subtitle = "Insert right after current track",
                onClick = { onPlayNext(); onDismiss() },
            )
            QuickActionRow(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                title = "Add to Queue",
                subtitle = "Append to end of playback queue",
                onClick = { onAddToQueue(); onDismiss() },
            )
            QuickActionRow(
                icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                title = "Add to Playlist",
                subtitle = "Save into a local playlist",
                onClick = { onDismiss(); onAddToPlaylist() },
            )
            if (onDeleteDownload != null) {
                QuickActionRow(
                    icon = Icons.Rounded.DeleteOutline,
                    title = "Delete Downloaded File",
                    subtitle = "Remove audio file and download record",
                    onClick = { onDeleteDownload(); onDismiss() },
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun PlaylistPickerDialog(
    track: Track,
    playlists: List<PlaylistEntity>,
    onSelectPlaylist: (Long) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to Playlist", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Adding \"${track.title}\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = { Text("New playlist name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            if (newName.isNotBlank()) {
                                onCreatePlaylist(newName.trim())
                                newName = ""
                            }
                        },
                        enabled = newName.isNotBlank(),
                    ) {
                        Text("Create")
                    }
                }
                LazyColumn(
                    modifier = Modifier.height(180.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(playlists, key = { it.id }) { pl ->
                        Surface(
                            onClick = {
                                onSelectPlaylist(pl.id)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.LibraryMusic, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(pl.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

// ── Sleep Timer Dialog ───────────────────────────────────────────────────────

@Composable
fun SleepTimerDialog(
    remainingMs: Long?,
    onStartMinutes: (Int) -> Unit,
    onEndOfTrack: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Timer, null, tint = MaterialTheme.colorScheme.primary)
                Text("Sleep Timer", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (remainingMs != null && remainingMs > 0L) {
                    Text(
                        "Time remaining: ${formatDuration(remainingMs)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 45, 60).forEach { mins ->
                        FilterChip(
                            selected = false,
                            onClick = { onStartMinutes(mins); onDismiss() },
                            label = { Text("${mins}m") },
                        )
                    }
                }
                OutlinedButton(
                    onClick = { onEndOfTrack(); onDismiss() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Stop at End of Current Track")
                }
                if (remainingMs != null) {
                    TextButton(
                        onClick = { onCancel(); onDismiss() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Turn Off Timer", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
    )
}

// ── Shared URL Resolver Dialog ───────────────────────────────────────────────

@Composable
fun SharedUrlResolverDialog(
    resolution: SharedUrlResolution?,
    isResolving: Boolean,
    onResolve: (String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var urlInput by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Resolve Media Link", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    placeholder = { Text("https://youtu.be/... or playlist URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isResolving) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Inspecting stream...", style = MaterialTheme.typography.bodySmall)
                    }
                }
                resolution?.let { res ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = res.title ?: res.errorMessage ?: "Resolved",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            res.artist?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = "Provider: ${res.provider}${if (res.isPlaylist) " · Playlist" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (urlInput.isNotBlank()) onResolve(urlInput.trim(), true) },
                enabled = urlInput.isNotBlank() && !isResolving,
            ) {
                Text("Inspect & Play")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
