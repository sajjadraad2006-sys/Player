package dev.auralis.studio.ui.experience.cubic

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Comment
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import dev.auralis.studio.core.model.AudioDspState
import dev.auralis.studio.core.model.CubicAnimatedShader
import dev.auralis.studio.core.model.CubicPlayerSurface
import dev.auralis.studio.core.model.CubicSeekbarType
import dev.auralis.studio.core.model.ExperienceUiPreferences
import dev.auralis.studio.core.model.LastWaveLyricsStyle
import dev.auralis.studio.core.model.LyricsLine
import dev.auralis.studio.core.model.LyricsUiState
import dev.auralis.studio.core.model.PlayerSurfaceMode
import dev.auralis.studio.core.model.SyncedLyrics
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.core.model.VideoCommentItem
import dev.auralis.studio.lyrics.LrclibTrack
import dev.auralis.studio.lyrics.LyricsClock
import dev.auralis.studio.online.CanonicalRecording
import dev.auralis.studio.ui.experience.shared.AnimatedShaderBackground
import dev.auralis.studio.ui.experience.shared.ArcTouchSeekbar
import dev.auralis.studio.ui.experience.shared.BackdropShaderStyle
import dev.auralis.studio.ui.experience.shared.CassetteTapeSurface
import dev.auralis.studio.ui.experience.shared.ExperienceSeekbar
import dev.auralis.studio.ui.experience.shared.LyricsEditorDialog
import dev.auralis.studio.ui.experience.shared.LyricsShareCardDialog
import dev.auralis.studio.ui.experience.shared.RingProgressSurface
import dev.auralis.studio.ui.experience.shared.SeekbarStyle
import dev.auralis.studio.ui.experience.shared.VinylTurntableSurface
import dev.auralis.studio.ui.experience.shared.rememberArtworkVisualPalette
import kotlinx.coroutines.delay

@Composable
fun CubicPlayerScreen(
    track: Track?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    isFavorite: Boolean,
    uiPrefs: ExperienceUiPreferences,
    dspState: AudioDspState,
    sleepTimerRemainingMs: Long?,
    lyricsState: LyricsUiState,
    lyricsClock: LyricsClock,
    lyricsCandidates: List<LrclibTrack>,
    isSearchingLyricsCandidates: Boolean,
    videoComments: List<VideoCommentItem>,
    isLoadingVideoComments: Boolean,
    queueItems: List<MediaItem>,
    currentQueueIndex: Int,
    onlineUpNext: List<CanonicalRecording>,
    autoplayEnabled: Boolean,
    onCollapse: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSurfaceChange: (CubicPlayerSurface) -> Unit,
    onUnifiedSurfaceChange: ((PlayerSurfaceMode) -> Unit)? = null,
    onSeekbarChange: (CubicSeekbarType) -> Unit,
    onShaderChange: (CubicAnimatedShader) -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSignalPath: () -> Unit,
    onOpenDualDeck: (() -> Unit)? = null,
    onOpenCustomization: (() -> Unit)? = null,
    onOpenFeaturesHub: (() -> Unit)? = null,
    deckBPlaying: Boolean = false,
    onTranslateLyrics: () -> Unit,
    onUpdateLyricsOffset: (Long) -> Unit,
    onRetryLyrics: () -> Unit,
    onEditLyricsLines: (List<LyricsLine>) -> Unit,
    onLoadLyricsCandidates: () -> Unit,
    onSelectLyricsCandidate: (LrclibTrack) -> Unit,
    onSearchLyricsManually: (String) -> Unit,
    onFetchComments: () -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onToggleAutoplay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCubicPalette.current
    val artworkPalette = rememberArtworkVisualPalette(track?.artworkUri)
    val backdropStyle = remember(uiPrefs.backdropStyle, uiPrefs.cubicAnimatedShader) {
        if (uiPrefs.cubicAnimatedShader == CubicAnimatedShader.NONE) {
            null
        } else {
            BackdropShaderStyle.entries.firstOrNull { it.name.equals(uiPrefs.backdropStyle, ignoreCase = true) }
                ?: uiPrefs.cubicAnimatedShader.toBackdropStyle()
        }
    }
    val activeSeekbarStyle = remember(uiPrefs.seekbarStyle, uiPrefs.cubicSeekbarType) {
        SeekbarStyle.entries.firstOrNull { it.name.equals(uiPrefs.seekbarStyle, ignoreCase = true) }
            ?: uiPrefs.cubicSeekbarType.toSharedSeekbarStyle()
    }
    val activeSurfaceMode = uiPrefs.playerSurfaceMode

    var showVinylInStandard by remember { mutableStateOf(false) }
    var showLyricsPanel by remember { mutableStateOf(false) }
    var showStylePickerSheet by remember { mutableStateOf(false) }
    var showCommentsDialog by remember { mutableStateOf(false) }
    var showQueueDialog by remember { mutableStateOf(false) }
    var showLyricsEditor by remember { mutableStateOf(false) }
    var showLyricsShare by remember { mutableStateOf(false) }
    var showLyricsCandidates by remember { mutableStateOf(false) }
    var dragDownAccum by remember { mutableFloatStateOf(0f) }

    // Smooth interpolated position via LyricsClock
    var livePosMs by remember(positionMs) { mutableLongStateOf(positionMs) }
    LaunchedEffect(isPlaying, positionMs) {
        if (!isPlaying) {
            livePosMs = positionMs
            return@LaunchedEffect
        }
        while (true) {
            withFrameNanos { livePosMs = lyricsClock.currentPositionMs() }
            delay(32L)
        }
    }

    val safeDuration = durationMs.coerceAtLeast(1L)
    var userScrubFraction by remember { mutableStateOf<Float?>(null) }
    val progressFraction = userScrubFraction ?: (livePosMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val displayPosMs = userScrubFraction?.let { (it * safeDuration).toLong() } ?: livePosMs

    val foundLyrics = (lyricsState as? LyricsUiState.Found)?.lyrics
    val activeLyricIndex = remember(foundLyrics, displayPosMs) {
        foundLyrics?.activeIndex(displayPosMs) ?: -1
    }
    val activeLyricLine = foundLyrics?.lines?.getOrNull(activeLyricIndex)

    val activeAccent = if (backdropStyle != null) artworkPalette.vibrant else palette.accent
    val fgColor = if (backdropStyle != null || palette.isDark) Color.White else palette.text
    val fgSecondary = fgColor.copy(alpha = 0.72f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background0)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { dragDownAccum = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        if (dragAmount > 0f) dragDownAccum += dragAmount
                    },
                    onDragEnd = {
                        if (dragDownAccum > 130f) onCollapse()
                        dragDownAccum = 0f
                    },
                )
            },
    ) {
        // Backdrop: Animated Shader or Cubic Gradient
        if (backdropStyle != null) {
            AnimatedShaderBackground(
                style = backdropStyle,
                artworkUri = track?.artworkUri,
                palette = artworkPalette,
                isPlaying = isPlaying,
                scrimAlpha = 0.44f,
                modifier = Modifier.matchParentSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(palette.background2, palette.background0),
                        ),
                    ),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 8.dp),
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onCollapse) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "Collapse Player", tint = fgColor, modifier = Modifier.size(30.dp))
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { showStylePickerSheet = true }
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = activeSurfaceMode.name.replace('_', ' '),
                        style = MaterialTheme.typography.labelSmall,
                        color = activeAccent,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Tap to switch Surface · Seekbar · Shader",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = fgSecondary,
                    )
                }
                Row {
                    IconButton(onClick = {
                        onFetchComments()
                        showCommentsDialog = true
                    }) {
                        Icon(Icons.Rounded.Comment, "YouTube Comments", tint = fgColor)
                    }
                    IconButton(onClick = { showQueueDialog = true }) {
                        Icon(Icons.AutoMirrored.Rounded.QueueMusic, "Queue", tint = fgColor)
                    }
                }
            }

            // Quick Surface Selector Strip (all 6 unified shapes including VINYL)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PlayerSurfaceMode.entries.forEach { mode ->
                    val selected = activeSurfaceMode == mode
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) activeAccent else Color.White.copy(alpha = 0.12f))
                            .clickable {
                                if (onUnifiedSurfaceChange != null) {
                                    onUnifiedSurfaceChange(mode)
                                } else {
                                    val mapped = when (mode) {
                                        PlayerSurfaceMode.STANDARD -> CubicPlayerSurface.STANDARD
                                        PlayerSurfaceMode.VINYL, PlayerSurfaceMode.RING -> CubicPlayerSurface.RING
                                        PlayerSurfaceMode.LIQUID_ARC -> CubicPlayerSurface.LIQUID_ARC
                                        PlayerSurfaceMode.CASSETTE -> CubicPlayerSurface.CASSETTE
                                        PlayerSurfaceMode.SCROLLABLE -> CubicPlayerSurface.SCROLLABLE
                                    }
                                    onSurfaceChange(mapped)
                                }
                            }
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = when (mode) {
                                PlayerSurfaceMode.STANDARD -> "Standard"
                                PlayerSurfaceMode.VINYL -> "Vinyl"
                                PlayerSurfaceMode.LIQUID_ARC -> "Liquid Arc"
                                PlayerSurfaceMode.RING -> "Ring"
                                PlayerSurfaceMode.CASSETTE -> "Cassette"
                                PlayerSurfaceMode.SCROLLABLE -> "Scrollable"
                            },
                            color = if (selected) Color.Black else fgColor,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Main Surface Area (or Scrollable Spotify-style Surface)
            if (showLyricsPanel) {
                CubicLyricsFullPanel(
                    track = track,
                    lyricsState = lyricsState,
                    activeIndex = activeLyricIndex,
                    positionMs = positionMs,
                    fgColor = fgColor,
                    fgSecondary = fgSecondary,
                    accent = activeAccent,
                    lyricsStyle = uiPrefs.lyricsStyle,
                    fontScale = uiPrefs.lyricsFontScale,
                    onSeekTo = onSeekTo,
                    onTranslate = onTranslateLyrics,
                    onUpdateOffset = onUpdateLyricsOffset,
                    onRetry = onRetryLyrics,
                    onOpenEditor = { showLyricsEditor = true },
                    onOpenShareCard = { showLyricsShare = true },
                    onOpenCandidates = {
                        onLoadLyricsCandidates()
                        showLyricsCandidates = true
                    },
                    onClose = { showLyricsPanel = false },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            } else if (activeSurfaceMode == PlayerSurfaceMode.SCROLLABLE) {
                CubicScrollablePlayerBody(
                    track = track,
                    isPlaying = isPlaying,
                    progressFraction = progressFraction,
                    displayPosMs = displayPosMs,
                    durationMs = durationMs,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    isFavorite = isFavorite,
                    seekbarStyle = activeSeekbarStyle,
                    activeAccent = activeAccent,
                    fgColor = fgColor,
                    fgSecondary = fgSecondary,
                    activeLyricLine = activeLyricLine,
                    foundLyrics = foundLyrics,
                    onSeekFraction = { userScrubFraction = it },
                    onSeekFinished = {
                        userScrubFraction?.let { onSeekTo((it * safeDuration).toLong()) }
                        userScrubFraction = null
                    },
                    onPlayPause = onPlayPause,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onToggleShuffle = onToggleShuffle,
                    onCycleRepeat = onCycleRepeat,
                    onToggleFavorite = onToggleFavorite,
                    onOpenLyrics = { showLyricsPanel = true },
                    onOpenEqualizer = onOpenEqualizer,
                    onOpenSignalPath = onOpenSignalPath,
                    onOpenComments = {
                        onFetchComments()
                        showCommentsDialog = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            } else {
                // Non-scrollable surfaces: STANDARD, VINYL, LIQUID_ARC, RING, CASSETTE
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Spacer(Modifier.height(6.dp))

                    // Surface Renderer
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        when (activeSurfaceMode) {
                            PlayerSurfaceMode.STANDARD -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    if (showVinylInStandard) {
                                        VinylTurntableSurface(
                                            artworkUri = track?.artworkUri,
                                            isPlaying = isPlaying,
                                            accentColor = activeAccent,
                                            onTogglePlay = onPlayPause,
                                            modifier = Modifier.size(275.dp),
                                        )
                                    } else {
                                        CubicThumbnail(
                                            artworkUri = track?.artworkUri,
                                            contentDescription = track?.title,
                                            size = 275.dp,
                                            cornerRadius = 22.dp,
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(Color.White.copy(alpha = 0.12f))
                                            .clickable { showVinylInStandard = !showVinylInStandard }
                                            .padding(horizontal = 12.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Rounded.Album, null, tint = activeAccent, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = if (showVinylInStandard) "Switch to Cover Art" else "Switch to Vinyl Turntable",
                                            color = fgColor,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                }
                            }

                            PlayerSurfaceMode.VINYL -> {
                                VinylTurntableSurface(
                                    artworkUri = track?.artworkUri,
                                    isPlaying = isPlaying,
                                    accentColor = activeAccent,
                                    onTogglePlay = onPlayPause,
                                    modifier = Modifier.size(280.dp),
                                )
                            }

                            PlayerSurfaceMode.LIQUID_ARC -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier.size(275.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        CubicThumbnail(
                                            artworkUri = track?.artworkUri,
                                            contentDescription = track?.title,
                                            size = 220.dp,
                                            cornerRadius = 26.dp,
                                        )
                                        ArcTouchSeekbar(
                                            progress = progressFraction,
                                            onSeek = { userScrubFraction = it },
                                            onSeekFinished = {
                                                userScrubFraction?.let { onSeekTo((it * safeDuration).toLong()) }
                                                userScrubFraction = null
                                            },
                                            activeColor = activeAccent,
                                            inactiveColor = Color.White.copy(alpha = 0.24f),
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    if (activeLyricLine != null) {
                                        Text(
                                            text = activeLyricLine.text,
                                            color = fgColor,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(Color.Black.copy(alpha = 0.28f))
                                                .clickable { showLyricsPanel = true }
                                                .padding(horizontal = 14.dp, vertical = 8.dp),
                                        )
                                    }
                                }
                            }

                            PlayerSurfaceMode.RING -> {
                                RingProgressSurface(
                                    artworkUri = track?.artworkUri,
                                    progress = progressFraction,
                                    onSeek = { frac ->
                                        onSeekTo((frac * safeDuration).toLong())
                                    },
                                    rainbowColors = CubicRainbowColors,
                                    modifier = Modifier.size(280.dp),
                                )
                            }

                            PlayerSurfaceMode.CASSETTE -> {
                                CassetteTapeSurface(
                                    artworkUri = track?.artworkUri,
                                    progress = progressFraction,
                                    isPlaying = isPlaying,
                                    accentColor = activeAccent,
                                    sideLabel = "A",
                                    tapeBadge = "90",
                                    showWaveformCard = true,
                                    positionLabel = formatDurationMs(displayPosMs),
                                    durationLabel = formatDurationMs(durationMs),
                                    onSeek = { frac -> onSeekTo((frac * safeDuration).toLong()) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp),
                                )
                            }

                            PlayerSurfaceMode.SCROLLABLE -> Unit
                        }
                    }

                    // Track Metadata + Favorite + DSP pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track?.title?.ifBlank { "No Track Playing" } ?: "No Track Playing",
                                style = MaterialTheme.typography.headlineSmall,
                                color = fgColor,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = track?.artist?.ifBlank { "Unknown Artist" } ?: "Choose a track to start",
                                style = MaterialTheme.typography.bodyMedium,
                                color = fgSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (isFavorite) activeAccent else fgSecondary,
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // Unified 9-style Seekbar
                    ExperienceSeekbar(
                        style = activeSeekbarStyle,
                        progress = progressFraction,
                        onSeek = { userScrubFraction = it },
                        onSeekFinished = {
                            userScrubFraction?.let { onSeekTo((it * safeDuration).toLong()) }
                            userScrubFraction = null
                        },
                        isPlaying = isPlaying,
                        activeColor = activeAccent,
                        secondaryColor = palette.blue,
                        tertiaryColor = Color(0xFFEC4899),
                        inactiveColor = fgColor.copy(alpha = 0.24f),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(formatDurationMs(displayPosMs), style = MaterialTheme.typography.labelSmall, color = fgSecondary)
                        Text(formatDurationMs(durationMs), style = MaterialTheme.typography.labelSmall, color = fgSecondary)
                    }

                    Spacer(Modifier.height(6.dp))

                    // Transport Controls
                    CubicTransportRow(
                        isPlaying = isPlaying,
                        shuffleEnabled = shuffleEnabled,
                        repeatMode = repeatMode,
                        activeAccent = activeAccent,
                        fgColor = fgColor,
                        onToggleShuffle = onToggleShuffle,
                        onPrevious = onPrevious,
                        onPlayPause = onPlayPause,
                        onNext = onNext,
                        onCycleRepeat = onCycleRepeat,
                    )

                    Spacer(Modifier.height(8.dp))

                    // Bottom Action Pills: Lyrics | EQ & 8D | Dual-Deck | Signal Path | Timer | Customize | Hub
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PlayerActionPill(Icons.Rounded.Lyrics, "Lyrics", fgColor, activeAccent.takeIf { foundLyrics != null }) {
                            showLyricsPanel = true
                        }
                        val eqLabel = buildString {
                            if (dspState.eightDEnabled) append("8D · ")
                            if (dspState.speed != 1f) append("${String.format(java.util.Locale.US, "%.2fx", dspState.speed)} · ")
                            append("EQ & DSP")
                        }
                        PlayerActionPill(
                            if (dspState.eightDEnabled) Icons.Rounded.Headphones else Icons.Rounded.Equalizer,
                            eqLabel,
                            fgColor,
                            activeAccent.takeIf { dspState.eightDEnabled || dspState.eqEnabled || dspState.speed != 1f },
                            onOpenEqualizer,
                        )
                        if (onOpenDualDeck != null) {
                            PlayerActionPill(
                                Icons.Rounded.Equalizer,
                                if (deckBPlaying) "Dual-Deck · LIVE" else "Dual-Deck",
                                fgColor,
                                activeAccent.takeIf { deckBPlaying },
                                onOpenDualDeck,
                            )
                        }
                        PlayerActionPill(Icons.Rounded.GraphicEq, "Signal Path", fgColor, null, onOpenSignalPath)
                        if (sleepTimerRemainingMs != null && sleepTimerRemainingMs > 0L) {
                            PlayerActionPill(
                                Icons.Rounded.Timer,
                                formatDurationMs(sleepTimerRemainingMs),
                                fgColor,
                                activeAccent,
                                onOpenEqualizer,
                            )
                        }
                        if (onOpenCustomization != null) {
                            PlayerActionPill(Icons.Rounded.Palette, "Customize", fgColor, null, onOpenCustomization)
                        }
                        if (onOpenFeaturesHub != null) {
                            PlayerActionPill(Icons.Rounded.DashboardCustomize, "Studio Hub", fgColor, null, onOpenFeaturesHub)
                        }
                        PlayerActionPill(Icons.Rounded.Tune, "Styles", fgColor, null) {
                            showStylePickerSheet = true
                        }
                    }
                }
            }
        }
    }

    // Style Picker Dialog (5 Surfaces, 8 Seekbars, 8 Shaders)
    if (showStylePickerSheet) {
        CubicPlayerPresetsDialog(
            currentSurface = uiPrefs.cubicPlayerSurface,
            currentSeekbar = uiPrefs.cubicSeekbarType,
            currentShader = uiPrefs.cubicAnimatedShader,
            onSelectSurface = onSurfaceChange,
            onSelectSeekbar = onSeekbarChange,
            onSelectShader = onShaderChange,
            onDismiss = { showStylePickerSheet = false },
        )
    }

    if (showCommentsDialog) {
        CubicCommentsDialog(
            comments = videoComments,
            isLoading = isLoadingVideoComments,
            onRefresh = onFetchComments,
            onDismiss = { showCommentsDialog = false },
        )
    }

    if (showQueueDialog) {
        CubicQueueDialog(
            queueItems = queueItems,
            currentIndex = currentQueueIndex,
            onlineUpNext = onlineUpNext,
            autoplayEnabled = autoplayEnabled,
            onPlayIndex = onPlayQueueIndex,
            onMoveItem = onMoveQueueItem,
            onRemoveItem = onRemoveQueueItem,
            onClearQueue = onClearQueue,
            onToggleAutoplay = onToggleAutoplay,
            onDismiss = { showQueueDialog = false },
        )
    }

    if (showLyricsEditor) {
        LyricsEditorDialog(
            trackTitle = track?.title ?: "Track",
            initialLines = foundLyrics?.lines.orEmpty(),
            onSave = { edited ->
                onEditLyricsLines(edited)
                showLyricsEditor = false
            },
            onDismiss = { showLyricsEditor = false },
        )
    }

    if (showLyricsShare && foundLyrics != null) {
        LyricsShareCardDialog(
            trackTitle = track?.title ?: "Track",
            artist = track?.artist ?: "Artist",
            artworkUri = track?.artworkUri,
            lines = foundLyrics.lines,
            initialSelectedIndex = activeLyricIndex.coerceAtLeast(0),
            onDismiss = { showLyricsShare = false },
        )
    }

    if (showLyricsCandidates) {
        CubicLyricsSearchDialog(
            candidates = lyricsCandidates,
            isLoading = isSearchingLyricsCandidates,
            initialQuery = "${track?.title.orEmpty()} ${track?.artist.orEmpty()}".trim(),
            onSearchManual = onSearchLyricsManually,
            onSelectCandidate = {
                onSelectLyricsCandidate(it)
                showLyricsCandidates = false
            },
            onDismiss = { showLyricsCandidates = false },
        )
    }
}

@Composable
private fun CubicScrollablePlayerBody(
    track: Track?,
    isPlaying: Boolean,
    progressFraction: Float,
    displayPosMs: Long,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    isFavorite: Boolean,
    seekbarStyle: SeekbarStyle,
    activeAccent: Color,
    fgColor: Color,
    fgSecondary: Color,
    activeLyricLine: LyricsLine?,
    foundLyrics: SyncedLyrics?,
    onSeekFraction: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSignalPath: () -> Unit,
    onOpenComments: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCubicPalette.current
    val cardColor = lerp(Color(0xFF15191B), activeAccent, 0.42f)

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            CubicThumbnail(
                artworkUri = track?.artworkUri,
                contentDescription = track?.title,
                size = 285.dp,
                cornerRadius = 20.dp,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track?.title ?: "No Track Playing",
                    style = MaterialTheme.typography.headlineMedium,
                    color = fgColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track?.artist ?: "Unknown Artist",
                    style = MaterialTheme.typography.bodyLarge,
                    color = fgSecondary,
                    maxLines = 1,
                )
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (isFavorite) activeAccent else fgSecondary,
                )
            }
        }

        ExperienceSeekbar(
            style = seekbarStyle,
            progress = progressFraction,
            onSeek = onSeekFraction,
            onSeekFinished = onSeekFinished,
            isPlaying = isPlaying,
            activeColor = activeAccent,
            secondaryColor = palette.blue,
            inactiveColor = fgColor.copy(alpha = 0.24f),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatDurationMs(displayPosMs), style = MaterialTheme.typography.labelSmall, color = fgSecondary)
            Text(formatDurationMs(durationMs), style = MaterialTheme.typography.labelSmall, color = fgSecondary)
        }

        CubicTransportRow(
            isPlaying = isPlaying,
            shuffleEnabled = shuffleEnabled,
            repeatMode = repeatMode,
            activeAccent = activeAccent,
            fgColor = fgColor,
            onToggleShuffle = onToggleShuffle,
            onPrevious = onPrevious,
            onPlayPause = onPlayPause,
            onNext = onNext,
            onCycleRepeat = onCycleRepeat,
        )

        // Spotify-style Accent Lyrics Preview Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(cardColor)
                .clickable(onClick = onOpenLyrics)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Lyrics Preview", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                Text(
                    text = "Expand →",
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            val previewText = when {
                activeLyricLine != null -> activeLyricLine.text
                foundLyrics != null && foundLyrics.lines.isNotEmpty() -> foundLyrics.lines.take(3).joinToString("\n") { it.text }
                else -> "Tap to search, edit, or translate synced lyrics for this track."
            }
            Text(
                text = previewText,
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                lineHeight = 28.sp,
            )
        }

        // Artist & Audio Info Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Black.copy(alpha = 0.36f))
                .border(0.7.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("About Track & Signal", color = fgColor, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = "Artist: ${track?.artist?.ifBlank { "Unknown" } ?: "—"} · Album: ${track?.album?.ifBlank { "Single" } ?: "—"}",
                color = fgSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenEqualizer, modifier = Modifier.weight(1f)) {
                    Text("EQ & Speed", color = fgColor)
                }
                OutlinedButton(onClick = onOpenSignalPath, modifier = Modifier.weight(1f)) {
                    Text("Signal Path", color = fgColor)
                }
                OutlinedButton(onClick = onOpenComments, modifier = Modifier.weight(1f)) {
                    Text("Comments", color = fgColor)
                }
            }
        }
    }
}

@Composable
private fun CubicTransportRow(
    isPlaying: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    activeAccent: Color,
    fgColor: Color,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        IconButton(onClick = onToggleShuffle) {
            Icon(
                Icons.Rounded.Shuffle,
                contentDescription = "Shuffle",
                tint = if (shuffleEnabled) activeAccent else fgColor.copy(alpha = 0.65f),
            )
        }
        IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.SkipPrevious, "Previous", tint = fgColor, modifier = Modifier.size(34.dp))
        }
        Box(
            modifier = Modifier
                .size(66.dp)
                .clip(CircleShape)
                .background(activeAccent)
                .clickable(onClick = onPlayPause),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = Color.White,
                modifier = Modifier.size(36.dp),
            )
        }
        IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.SkipNext, "Next", tint = fgColor, modifier = Modifier.size(34.dp))
        }
        IconButton(onClick = onCycleRepeat) {
            Icon(
                imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                contentDescription = "Repeat",
                tint = if (repeatMode != Player.REPEAT_MODE_OFF) activeAccent else fgColor.copy(alpha = 0.65f),
            )
        }
    }
}

@Composable
private fun PlayerActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    fgColor: Color,
    highlightTint: Color?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background((highlightTint ?: Color.White).copy(alpha = if (highlightTint != null) 0.22f else 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = highlightTint ?: fgColor, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text(label, color = fgColor, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun CubicLyricsFullPanel(
    track: Track?,
    lyricsState: LyricsUiState,
    activeIndex: Int,
    positionMs: Long,
    fgColor: Color,
    fgSecondary: Color,
    accent: Color,
    lyricsStyle: LastWaveLyricsStyle = LastWaveLyricsStyle.FLOW,
    fontScale: Float,
    onSeekTo: (Long) -> Unit,
    onTranslate: () -> Unit,
    onUpdateOffset: (Long) -> Unit,
    onRetry: () -> Unit,
    onOpenEditor: () -> Unit,
    onOpenShareCard: () -> Unit,
    onOpenCandidates: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val found = remember(lyricsState) {
        (lyricsState as? LyricsUiState.Found)?.lyrics?.withSynthesizedWordTimings()
    }
    var autoFollow by remember(found?.source, found?.lines?.size) { mutableStateOf(true) }

    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is androidx.compose.foundation.interaction.DragInteraction.Start) {
                autoFollow = false
            }
        }
    }

    LaunchedEffect(activeIndex, autoFollow) {
        if (activeIndex >= 0 && autoFollow) {
            runCatching { listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0)) }
        }
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.Black.copy(alpha = 0.42f))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(track?.title ?: "Lyrics", style = MaterialTheme.typography.titleMedium, color = fgColor, maxLines = 1)
                Text(
                    text = if (found != null) "Source: ${found.source.name} · Offset ${found.offsetMs}ms" else "Lyrics Studio",
                    style = MaterialTheme.typography.labelSmall,
                    color = fgSecondary,
                )
            }
            Row {
                IconButton(onClick = onOpenCandidates) {
                    Icon(Icons.Rounded.Search, "Search Lyrics", tint = fgColor)
                }
                IconButton(onClick = onTranslate) {
                    Icon(Icons.Rounded.Translate, "Translate Lyrics", tint = accent)
                }
                IconButton(onClick = onOpenEditor) {
                    Icon(Icons.Rounded.Edit, "Edit Lyrics", tint = fgColor)
                }
                if (found != null) {
                    IconButton(onClick = onOpenShareCard) {
                        Icon(Icons.Rounded.Share, "Share Card", tint = accent)
                    }
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, "Close Lyrics", tint = fgColor)
                }
            }
        }

        // ±120s Offset Controls
        if (found != null && found.synced) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Sync Offset (±120s)", style = MaterialTheme.typography.labelMedium, color = fgSecondary)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = { onUpdateOffset(found.offsetMs - 500L) }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Remove, "-0.5s", tint = fgColor, modifier = Modifier.size(16.dp))
                    }
                    Text("${found.offsetMs / 1000f}s", style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { onUpdateOffset(found.offsetMs + 500L) }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Add, "+0.5s", tint = fgColor, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when (lyricsState) {
                LyricsUiState.Loading -> CircularProgressIndicator(color = accent)
                LyricsUiState.NotFound, LyricsUiState.Offline -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (lyricsState is LyricsUiState.Offline) "Offline — cannot fetch lyrics" else "No lyrics found",
                            color = fgColor,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onRetry) { Text("Retry", color = fgColor) }
                            Button(onClick = onOpenCandidates) { Text("Search LRCLIB") }
                        }
                    }
                }
                is LyricsUiState.Error -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(lyricsState.message, color = Color(0xFFFB7185))
                        Button(onClick = onRetry) { Text("Retry") }
                    }
                }
                is LyricsUiState.Found -> {
                    val syncedLyrics = found ?: lyricsState.lyrics.withSynthesizedWordTimings()
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(vertical = 24.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        itemsIndexed(syncedLyrics.lines) { idx, line ->
                            val isActive = idx == activeIndex
                            val distance = if (activeIndex >= 0) kotlin.math.abs(idx - activeIndex) else 1
                            val lineAlpha = when {
                                !syncedLyrics.synced -> 0.92f
                                isActive -> 1.0f
                                distance == 1 -> 0.72f
                                distance == 2 -> 0.52f
                                else -> 0.36f
                            }
                            val lineScale by animateFloatAsState(
                                targetValue = when {
                                    isActive && lyricsStyle == LastWaveLyricsStyle.FLOW -> 1.05f
                                    isActive && lyricsStyle == LastWaveLyricsStyle.HALO -> 1.03f
                                    isActive && lyricsStyle == LastWaveLyricsStyle.SWEPT -> 1.04f
                                    else -> 1.0f
                                },
                                animationSpec = spring(stiffness = 380f),
                                label = "lyricScale",
                            )
                            val lineBg = when {
                                isActive && lyricsStyle == LastWaveLyricsStyle.HALO -> accent.copy(alpha = 0.28f)
                                isActive && lyricsStyle == LastWaveLyricsStyle.SWEPT -> accent.copy(alpha = 0.22f)
                                isActive -> accent.copy(alpha = 0.16f)
                                else -> Color.Transparent
                            }
                            val lineBorder = if (isActive && lyricsStyle == LastWaveLyricsStyle.HALO) {
                                Modifier.border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                            } else {
                                Modifier
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .scale(lineScale)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(lineBg)
                                    .then(lineBorder)
                                    .clickable(enabled = syncedLyrics.synced && line.timeMs >= 0L) {
                                        onSeekTo(syncedLyrics.seekPositionFor(line))
                                        autoFollow = true
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                val wordAnnotated = if (isActive && line.hasWordTiming) {
                                    dev.auralis.studio.ui.experience.shared.buildKaraokeLineAnnotatedString(
                                        line = line,
                                        activeWordIdx = syncedLyrics.activeWordIndex(idx, positionMs),
                                        positionMs = positionMs,
                                        offsetMs = syncedLyrics.offsetMs,
                                        activeColor = if (lyricsStyle == LastWaveLyricsStyle.SWEPT) accent else Color.White,
                                        passedColor = Color.White.copy(alpha = 0.88f),
                                        upcomingColor = fgSecondary.copy(alpha = 0.48f),
                                    )
                                } else null

                                if (wordAnnotated != null) {
                                    Text(
                                        text = wordAnnotated,
                                        style = androidx.compose.ui.text.TextStyle(
                                            fontSize = (21f * fontScale).sp,
                                            lineHeight = (29f * fontScale).sp,
                                            textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                                        ),
                                    )
                                } else {
                                    val textColor = when {
                                        isActive && lyricsStyle == LastWaveLyricsStyle.SWEPT -> accent
                                        isActive -> Color.White
                                        else -> fgSecondary.copy(alpha = lineAlpha)
                                    }
                                    Text(
                                        text = line.text.ifBlank { "..." },
                                        color = textColor,
                                        style = androidx.compose.ui.text.TextStyle(
                                            fontSize = ((if (isActive) 21f else 17f) * fontScale).sp,
                                            fontWeight = if (isActive) FontWeight.Black else FontWeight.Medium,
                                            textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                                        ),
                                    )
                                }
                                line.translation?.takeIf { it.isNotBlank() }?.let { translated ->
                                    Text(
                                        text = translated,
                                        color = accent.copy(alpha = if (isActive) 0.92f else 0.56f),
                                        style = androidx.compose.ui.text.TextStyle(
                                            fontSize = (14f * fontScale).sp,
                                            textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                                        ),
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                    if (syncedLyrics.synced && !autoFollow && activeIndex >= 0) {
                        androidx.compose.material3.FilledTonalButton(
                            onClick = { autoFollow = true },
                            modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp),
                        ) {
                            Text(androidx.compose.ui.res.stringResource(dev.auralis.studio.R.string.lyrics_resume_sync))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CubicPlayerPresetsDialog(
    currentSurface: CubicPlayerSurface,
    currentSeekbar: CubicSeekbarType,
    currentShader: CubicAnimatedShader,
    onSelectSurface: (CubicPlayerSurface) -> Unit,
    onSelectSeekbar: (CubicSeekbarType) -> Unit,
    onSelectShader: (CubicAnimatedShader) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalCubicPalette.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.background1,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 680.dp),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Cubic Player Studio", style = MaterialTheme.typography.titleLarge, color = palette.text)
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close", tint = palette.textSecondary) }
                }

                Text("5 Player Surfaces", style = MaterialTheme.typography.titleSmall, color = palette.accent)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CubicPlayerSurface.entries.forEach { surf ->
                        FilterChip(
                            selected = surf == currentSurface,
                            onClick = { onSelectSurface(surf) },
                            label = { Text(surf.name.replace('_', ' ')) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = palette.accent, selectedLabelColor = palette.onAccent),
                        )
                    }
                }

                Text("8 Seekbar Types", style = MaterialTheme.typography.titleSmall, color = palette.accent)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CubicSeekbarType.entries.forEach { sb ->
                        FilterChip(
                            selected = sb == currentSeekbar,
                            onClick = { onSelectSeekbar(sb) },
                            label = { Text(sb.name.replace('_', ' ')) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = palette.accent, selectedLabelColor = palette.onAccent),
                        )
                    }
                }

                Text("Animated Shader Backgrounds", style = MaterialTheme.typography.titleSmall, color = palette.accent)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CubicAnimatedShader.entries.forEach { sh ->
                        FilterChip(
                            selected = sh == currentShader,
                            onClick = { onSelectShader(sh) },
                            label = { Text(sh.name.replace('_', ' ')) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = palette.accent, selectedLabelColor = palette.onAccent),
                        )
                    }
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CubicCommentsDialog(
    comments: List<VideoCommentItem>,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalCubicPalette.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.background1,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 640.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("YouTube Comments", style = MaterialTheme.typography.titleLarge, color = palette.text)
                    Row {
                        IconButton(onClick = onRefresh) { Icon(Icons.Rounded.Refresh, "Refresh", tint = palette.accent) }
                        IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close", tint = palette.textSecondary) }
                    }
                }
                if (isLoading) {
                    Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = palette.accent)
                    }
                } else if (comments.isEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No YouTube comments available for this track.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 500.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(comments, key = { _, c -> c.id }) { _, c ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .cubicSectionCard(14.dp)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(c.author, style = MaterialTheme.typography.labelLarge, color = palette.accent)
                                    Text(c.publishedText, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                }
                                Text(c.text, style = MaterialTheme.typography.bodySmall, color = palette.text)
                                if (c.likeCountText.isNotBlank()) {
                                    Text("${c.likeCountText} likes", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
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
fun CubicQueueDialog(
    queueItems: List<MediaItem>,
    currentIndex: Int,
    onlineUpNext: List<CanonicalRecording>,
    autoplayEnabled: Boolean,
    onPlayIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalCubicPalette.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.background1,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 660.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Queue Manager (${queueItems.size})", style = MaterialTheme.typography.titleLarge, color = palette.text)
                    Row {
                        TextButton(onClick = onClearQueue) { Text("Clear", color = palette.red) }
                        IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close", tint = palette.textSecondary) }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .cubicSectionCard(14.dp)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Infinite Smart Autoplay", style = MaterialTheme.typography.titleSmall, color = palette.text)
                    Switch(checked = autoplayEnabled, onCheckedChange = { onToggleAutoplay() })
                }

                LazyColumn(
                    modifier = Modifier.heightIn(max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(queueItems) { idx, item ->
                        val active = idx == currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .cubicSectionCard(14.dp)
                                .clickable { onPlayIndex(idx) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.mediaMetadata.title?.toString() ?: item.mediaId,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (active) palette.accent else palette.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = item.mediaMetadata.artist?.toString().orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                )
                            }
                            if (idx > 0) {
                                IconButton(onClick = { onMoveItem(idx, idx - 1) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.ArrowUpward, "Up", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                            if (idx < queueItems.lastIndex) {
                                IconButton(onClick = { onMoveItem(idx, idx + 1) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.ArrowDownward, "Down", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                            IconButton(onClick = { onRemoveItem(idx) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.Delete, "Remove", tint = palette.red, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    if (onlineUpNext.isNotEmpty()) {
                        item {
                            Text("Up Next Radio (${onlineUpNext.size})", style = MaterialTheme.typography.labelLarge, color = palette.accent)
                        }
                        itemsIndexed(onlineUpNext.take(10)) { _, rec ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .cubicSectionCard(12.dp)
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CubicThumbnail(rec.artworkUrl, rec.title, size = 40.dp, cornerRadius = 10.dp)
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rec.title, style = MaterialTheme.typography.bodyMedium, color = palette.text, maxLines = 1)
                                    Text(rec.artist, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 1)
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
private fun CubicLyricsSearchDialog(
    candidates: List<LrclibTrack>,
    isLoading: Boolean,
    initialQuery: String,
    onSearchManual: (String) -> Unit,
    onSelectCandidate: (LrclibTrack) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalCubicPalette.current
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.background1,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 600.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Search Lyrics (LRCLIB)", style = MaterialTheme.typography.titleLarge, color = palette.text)
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close", tint = palette.textSecondary) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Artist - Track") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = { onSearchManual(query) },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                    ) {
                        Text("Find")
                    }
                }
                if (isLoading) {
                    Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = palette.accent)
                    }
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(candidates) { _, cand ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .cubicSectionCard(14.dp)
                                    .clickable { onSelectCandidate(cand) }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cand.trackName, style = MaterialTheme.typography.titleSmall, color = palette.text)
                                    Text(
                                        text = "${cand.artistName} · ${if (!cand.syncedLyrics.isNullOrBlank()) "Synced" else "Plain"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary,
                                    )
                                }
                                Icon(Icons.Rounded.Check, null, tint = palette.accent)
                            }
                        }
                    }
                }
            }
        }
    }
}
