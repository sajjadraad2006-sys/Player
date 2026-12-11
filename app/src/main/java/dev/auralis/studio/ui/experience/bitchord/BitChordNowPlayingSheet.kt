package dev.auralis.studio.ui.experience.bitchord

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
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
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import dev.auralis.studio.core.model.AudioDspState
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
import dev.auralis.studio.playback.PlaybackUiState
import dev.auralis.studio.ui.experience.shared.AnimatedShaderBackground
import dev.auralis.studio.ui.experience.shared.ArcTouchSeekbar
import dev.auralis.studio.ui.experience.shared.ArtworkMeshBackdrop
import dev.auralis.studio.ui.experience.shared.BackdropShaderStyle
import dev.auralis.studio.ui.experience.shared.CassetteTapeSurface
import dev.auralis.studio.ui.experience.shared.ExperienceSeekbar
import dev.auralis.studio.ui.experience.shared.LyricsEditorDialog
import dev.auralis.studio.ui.experience.shared.LyricsShareCardDialog
import dev.auralis.studio.ui.experience.shared.RingProgressSurface
import dev.auralis.studio.ui.experience.shared.SeekbarStyle
import dev.auralis.studio.ui.experience.shared.ThinCapsuleSeekbar
import dev.auralis.studio.ui.experience.shared.VinylTurntableSurface
import dev.auralis.studio.ui.experience.shared.rememberArtworkVisualPalette
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

enum class BitChordPlayerDeck {
    ARTWORK,
    LYRICS,
    QUEUE,
}

@Composable
fun BitChordNowPlayingSheet(
    track: Track,
    playbackState: PlaybackUiState,
    dspState: AudioDspState,
    lyricsState: LyricsUiState,
    lyricsClock: LyricsClock,
    lyricsCandidates: List<LrclibTrack>,
    isSearchingCandidates: Boolean,
    onlineUpNextQueue: List<CanonicalRecording>,
    autoplayEnabled: Boolean,
    sleepTimerRemainingMs: Long?,
    artworkMeshEnabled: Boolean,
    lyricsFontScale: Float,
    playerSurfaceMode: PlayerSurfaceMode = PlayerSurfaceMode.STANDARD,
    seekbarStyleName: String = "WavyRolling",
    backdropStyleName: String = "ArtworkMesh",
    lyricsStyle: LastWaveLyricsStyle = LastWaveLyricsStyle.FLOW,
    accentColor: Color = BitChordPaletteTokens.AccentRed,
    isFavorite: Boolean,
    videoComments: List<VideoCommentItem>,
    isLoadingComments: Boolean,
    onDismiss: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onJumpQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onPlayOnlineNext: (CanonicalRecording) -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSignalPath: () -> Unit,
    onOpenDualDeck: () -> Unit,
    onOpenCustomization: () -> Unit = {},
    onStartSleepTimer: (Int) -> Unit,
    onStartSleepEndOfTrack: () -> Unit,
    onCancelSleepTimer: () -> Unit,
    onRetryLyrics: () -> Unit,
    onTranslateLyrics: () -> Unit,
    onUpdateLyricsOffset: (Long) -> Unit,
    onEditLyrics: (List<LyricsLine>) -> Unit,
    onLoadLyricsCandidates: () -> Unit,
    onSelectLyricsCandidate: (LrclibTrack) -> Unit,
    onSearchLyricsManually: (String) -> Unit,
    onFetchComments: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val visualPalette = rememberArtworkVisualPalette(track.artworkUri)

    var activeDeck by remember { mutableStateOf(BitChordPlayerDeck.ARTWORK) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showCommentsDialog by remember { mutableStateOf(false) }
    var showLyricsSearchDialog by remember { mutableStateOf(false) }
    var showLyricsOffsetDialog by remember { mutableStateOf(false) }
    var showLyricsEditorDialog by remember { mutableStateOf(false) }
    var shareCardLineIndex by remember { mutableStateOf<Int?>(null) }

    val sheetOffsetY = remember { Animatable(0f) }
    val dismissThresholdPx = with(density) { 140.dp.toPx() }
    val swipeSkipThresholdPx = with(density) { 72.dp.toPx() }
    val artworkSwipeX = remember { Animatable(0f) }

    // AudioManager volume state
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxVol = remember(audioManager) {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }
    var volumeFraction by remember {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol)
    }

    val durationMs = playbackState.durationMs.coerceAtLeast(track.durationMs).coerceAtLeast(1L)
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    val liveProgress = if (isScrubbing) {
        scrubFraction
    } else {
        (playbackState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }

    // Smooth 60fps interpolated position when Lyrics view is visible
    var clockPositionMs by remember { mutableLongStateOf(playbackState.positionMs) }
    LaunchedEffect(activeDeck, playbackState.isPlaying, playbackState.positionMs) {
        if (activeDeck == BitChordPlayerDeck.LYRICS) {
            while (isActive) {
                clockPositionMs = lyricsClock.currentPositionMs()
                withFrameMillis { }
            }
        } else {
            clockPositionMs = playbackState.positionMs
        }
    }

    val sleeveScale by animateFloatAsState(
        targetValue = if (playbackState.isPlaying) 1.0f else 0.88f,
        animationSpec = tween(durationMillis = 500),
        label = "sleeve_pause_scale",
    )

    val qualityBadgeText = remember(dspState, track) {
        val khz = dspState.sampleRateHz / 1000.0
        val khzStr = if (khz % 1.0 == 0.0) "${khz.toInt()} kHz" else String.format(Locale.US, "%.1f kHz", khz)
        val codec = when {
            track.mimeType?.contains("flac", true) == true -> "FLAC"
            track.mimeType?.contains("wav", true) == true -> "PCM"
            track.uri.startsWith("http") -> "STREAM"
            else -> "LOSSLESS"
        }
        "$codec · ${dspState.bitDepth}-bit / $khzStr"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, sheetOffsetY.value.roundToInt().coerceAtLeast(0)) }
            .background(BitChordPaletteTokens.PlayerFallbackBackdrop),
    ) {
        // Backdrop: Resolved BackdropShaderStyle (ArtworkMesh, FluidWave, BlurredCover, etc.)
        val resolvedBackdropStyle = remember(backdropStyleName, artworkMeshEnabled) {
            BackdropShaderStyle.entries.firstOrNull { it.name.equals(backdropStyleName, ignoreCase = true) }
                ?: if (artworkMeshEnabled) BackdropShaderStyle.ArtworkMesh else BackdropShaderStyle.BlurredCover
        }
        AnimatedShaderBackground(
            style = resolvedBackdropStyle,
            artworkUri = track.artworkUri,
            palette = visualPalette,
            isPlaying = playbackState.isPlaying,
            scrimAlpha = 0.44f,
            modifier = Modifier.fillMaxSize(),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top 32.dp dismiss handle & header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { _, dragAmount ->
                                scope.launch {
                                    sheetOffsetY.snapTo((sheetOffsetY.value + dragAmount).coerceAtLeast(0f))
                                }
                            },
                            onDragEnd = {
                                if (sheetOffsetY.value > dismissThresholdPx) {
                                    onDismiss()
                                } else {
                                    scope.launch { sheetOffsetY.animateTo(0f, spring()) }
                                }
                            },
                            onDragCancel = {
                                scope.launch { sheetOffsetY.animateTo(0f, spring()) }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.40f)),
                )
            }

            // Header bar with collapse, origin label, and overflow
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Minimize",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(26.dp),
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = when (activeDeck) {
                            BitChordPlayerDeck.ARTWORK -> if (track.album.isNotBlank()) track.album else "NOW PLAYING"
                            BitChordPlayerDeck.LYRICS -> "LYRICS"
                            BitChordPlayerDeck.QUEUE -> "UP NEXT"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box {
                    IconButton(onClick = { showOverflowMenu = true }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "More",
                            tint = Color.White.copy(alpha = 0.85f),
                        )
                    }
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                        containerColor = Color(0xFF1E1E22),
                    ) {
                        DropdownMenuItem(
                            text = { Text("Add to Playlist", color = Color.White) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null, tint = Color.White) },
                            onClick = {
                                showOverflowMenu = false
                                onAddToPlaylist()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Signal Path & Fidelity", color = Color.White) },
                            leadingIcon = { Icon(Icons.Rounded.GraphicEq, null, tint = BitChordPaletteTokens.AccentRed) },
                            onClick = {
                                showOverflowMenu = false
                                onOpenSignalPath()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("EQ, 8D Audio & Tone Pad", color = Color.White) },
                            leadingIcon = { Icon(Icons.Rounded.Equalizer, null, tint = if (dspState.eightDEnabled) accentColor else Color.White) },
                            onClick = {
                                showOverflowMenu = false
                                onOpenEqualizer()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Studio Customization", color = Color.White) },
                            leadingIcon = { Icon(Icons.Rounded.Palette, null, tint = accentColor) },
                            onClick = {
                                showOverflowMenu = false
                                onOpenCustomization()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Dual-Deck Automix", color = Color.White) },
                            leadingIcon = { Icon(Icons.Rounded.Tune, null, tint = Color.White) },
                            onClick = {
                                showOverflowMenu = false
                                onOpenDualDeck()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Sleep Timer", color = Color.White) },
                            leadingIcon = { Icon(Icons.Rounded.Timer, null, tint = Color.White) },
                            onClick = {
                                showOverflowMenu = false
                                showSleepTimerDialog = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Video & Comments", color = Color.White) },
                            leadingIcon = { Icon(Icons.Rounded.ChatBubbleOutline, null, tint = Color.White) },
                            onClick = {
                                showOverflowMenu = false
                                onFetchComments()
                                showCommentsDialog = true
                            },
                        )
                    }
                }
            }

            // Center Deck (Artwork / Lyrics / Queue)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
            ) {
                AnimatedContent(
                    targetState = activeDeck,
                    transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(200)) },
                    label = "player_deck",
                ) { deck ->
                    when (deck) {
                        BitChordPlayerDeck.ARTWORK -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceEvenly,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                // Player Surface Mode (STANDARD / VINYL / LIQUID_ARC / RING / CASSETTE / SCROLLABLE)
                                when (playerSurfaceMode) {
                                    PlayerSurfaceMode.VINYL -> {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f, fill = false)
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            VinylTurntableSurface(
                                                artworkUri = track.artworkUri,
                                                isPlaying = playbackState.isPlaying,
                                                accentColor = accentColor,
                                                onTogglePlay = onPlayPause,
                                                modifier = Modifier
                                                    .fillMaxWidth(0.86f)
                                                    .aspectRatio(1f),
                                            )
                                        }
                                    }

                                    PlayerSurfaceMode.LIQUID_ARC -> {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f, fill = false)
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                        ) {
                                            BitChordArtworkImage(
                                                artworkUri = track.artworkUri,
                                                contentDescription = track.title,
                                                shape = CircleShape,
                                                modifier = Modifier
                                                    .fillMaxWidth(0.68f)
                                                    .aspectRatio(1f)
                                                    .graphicsLayer {
                                                        scaleX = sleeveScale
                                                        scaleY = sleeveScale
                                                    }
                                                    .shadow(
                                                        elevation = if (playbackState.isPlaying) 24.dp else 10.dp,
                                                        shape = CircleShape,
                                                        ambientColor = Color.Black.copy(alpha = 0.55f),
                                                        spotColor = Color.Black.copy(alpha = 0.55f),
                                                    ),
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            ArcTouchSeekbar(
                                                progress = liveProgress,
                                                onSeek = { frac ->
                                                    isScrubbing = true
                                                    scrubFraction = frac.coerceIn(0f, 1f)
                                                },
                                                onSeekFinished = {
                                                    onSeekTo((scrubFraction * durationMs).roundToInt().toLong())
                                                    isScrubbing = false
                                                },
                                                activeColor = accentColor,
                                                inactiveColor = Color.White.copy(alpha = 0.24f),
                                            )
                                        }
                                    }

                                    PlayerSurfaceMode.RING -> {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f, fill = false)
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            RingProgressSurface(
                                                artworkUri = track.artworkUri,
                                                progress = liveProgress,
                                                onSeek = { frac ->
                                                    onSeekTo((frac.coerceIn(0f, 1f) * durationMs).roundToInt().toLong())
                                                },
                                                modifier = Modifier.fillMaxWidth(0.82f),
                                            )
                                        }
                                    }

                                    PlayerSurfaceMode.CASSETTE -> {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f, fill = false)
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            val elapsedMs = if (isScrubbing) (scrubFraction * durationMs).toLong() else playbackState.positionMs
                                            CassetteTapeSurface(
                                                artworkUri = track.artworkUri,
                                                progress = liveProgress,
                                                isPlaying = playbackState.isPlaying,
                                                accentColor = accentColor,
                                                positionLabel = formatBitChordDuration(elapsedMs),
                                                durationLabel = formatBitChordDuration(durationMs),
                                                onSeek = { frac ->
                                                    onSeekTo((frac.coerceIn(0f, 1f) * durationMs).roundToInt().toLong())
                                                },
                                                modifier = Modifier.fillMaxWidth(0.95f),
                                            )
                                        }
                                    }

                                    PlayerSurfaceMode.SCROLLABLE -> {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f, fill = false)
                                                .fillMaxWidth()
                                                .verticalScroll(rememberScrollState())
                                                .padding(vertical = 8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            BitChordArtworkImage(
                                                artworkUri = track.artworkUri,
                                                contentDescription = track.title,
                                                shape = BitChordShapes.Sleeve,
                                                modifier = Modifier
                                                    .fillMaxWidth(0.76f)
                                                    .aspectRatio(1f)
                                                    .graphicsLayer {
                                                        scaleX = sleeveScale
                                                        scaleY = sleeveScale
                                                    },
                                            )
                                            if (lyricsState is LyricsUiState.Found && lyricsState.lyrics.lines.isNotEmpty()) {
                                                val activeIdx = lyricsState.lyrics.activeIndex(clockPositionMs).coerceAtLeast(0)
                                                val previewLines = lyricsState.lyrics.lines
                                                    .drop((activeIdx - 1).coerceAtLeast(0))
                                                    .take(4)
                                                Surface(
                                                    onClick = { activeDeck = BitChordPlayerDeck.LYRICS },
                                                    shape = RoundedCornerShape(16.dp),
                                                    color = Color.White.copy(alpha = 0.08f),
                                                    modifier = Modifier.fillMaxWidth(),
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(12.dp),
                                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                                    ) {
                                                        previewLines.forEach { line ->
                                                            Text(
                                                                text = line.text.ifBlank { "..." },
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                color = Color.White.copy(alpha = 0.85f),
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    PlayerSurfaceMode.STANDARD -> {
                                        // Framed 12.dp Artwork Sleeve (scales to 0.88f when paused!)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f, fill = false)
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp)
                                                .offset { IntOffset(artworkSwipeX.value.roundToInt(), 0) }
                                                .pointerInput(track.uri) {
                                                    detectHorizontalDragGestures(
                                                        onHorizontalDrag = { _, drag ->
                                                            scope.launch {
                                                                artworkSwipeX.snapTo((artworkSwipeX.value + drag).coerceIn(-260f, 260f))
                                                            }
                                                        },
                                                        onDragEnd = {
                                                            val d = artworkSwipeX.value
                                                            if (d <= -swipeSkipThresholdPx) onSkipNext()
                                                            else if (d >= swipeSkipThresholdPx) onSkipPrevious()
                                                            scope.launch { artworkSwipeX.animateTo(0f, spring()) }
                                                        },
                                                        onDragCancel = {
                                                            scope.launch { artworkSwipeX.animateTo(0f, spring()) }
                                                        },
                                                    )
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            BitChordArtworkImage(
                                                artworkUri = track.artworkUri,
                                                contentDescription = track.title,
                                                shape = BitChordShapes.Sleeve,
                                                modifier = Modifier
                                                    .fillMaxWidth(0.92f)
                                                    .aspectRatio(1f)
                                                    .graphicsLayer {
                                                        scaleX = sleeveScale
                                                        scaleY = sleeveScale
                                                    }
                                                    .shadow(
                                                        elevation = if (playbackState.isPlaying) 28.dp else 10.dp,
                                                        shape = BitChordShapes.Sleeve,
                                                        ambientColor = Color.Black.copy(alpha = 0.60f),
                                                        spotColor = Color.Black.copy(alpha = 0.60f),
                                                    ),
                                            )
                                        }
                                    }
                                }

                                // Title, Artist & Star/Heart Like
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = track.title.ifBlank { "Untitled Track" },
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = track.artist.ifBlank { "Unknown Artist" },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White.copy(alpha = 0.72f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }

                                    IconButton(
                                        onClick = onToggleFavorite,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.12f)),
                                    ) {
                                        Icon(
                                            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                            contentDescription = "Favorite",
                                            tint = if (isFavorite) BitChordPaletteTokens.AccentRed else Color.White,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }

                        BitChordPlayerDeck.LYRICS -> {
                            BitChordLyricsPanel(
                                track = track,
                                lyricsState = lyricsState,
                                positionMs = clockPositionMs,
                                fontScale = lyricsFontScale,
                                lyricsStyle = lyricsStyle,
                                accentColor = accentColor,
                                onSeekTo = onSeekTo,
                                onRetry = onRetryLyrics,
                                onTranslate = onTranslateLyrics,
                                onOpenOffset = { showLyricsOffsetDialog = true },
                                onOpenSearch = {
                                    onLoadLyricsCandidates()
                                    showLyricsSearchDialog = true
                                },
                                onOpenEditor = { showLyricsEditorDialog = true },
                                onShareLine = { idx -> shareCardLineIndex = idx },
                            )
                        }

                        BitChordPlayerDeck.QUEUE -> {
                            BitChordQueuePanel(
                                queue = playbackState.queue,
                                currentIndex = playbackState.currentIndex,
                                shuffleEnabled = playbackState.shuffleEnabled,
                                repeatMode = playbackState.repeatMode,
                                autoplayEnabled = autoplayEnabled,
                                onlineUpNextQueue = onlineUpNextQueue,
                                onToggleShuffle = onToggleShuffle,
                                onCycleRepeat = onCycleRepeat,
                                onToggleAutoplay = onToggleAutoplay,
                                onJumpIndex = onJumpQueueIndex,
                                onMoveItem = onMoveQueueItem,
                                onRemoveItem = onRemoveQueueItem,
                                onClearQueue = onClearQueue,
                                onPlayOnlineNext = onPlayOnlineNext,
                                onOpenDualDeck = onOpenDualDeck,
                                onOpenEq = onOpenEqualizer,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // ExperienceSeekbar (supports all 9 styles) + PlaybackQualityBadge
            val resolvedSeekbarStyle = remember(seekbarStyleName) {
                SeekbarStyle.entries.firstOrNull { it.name.equals(seekbarStyleName, ignoreCase = true) }
                    ?: SeekbarStyle.WavyRolling
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ExperienceSeekbar(
                    style = resolvedSeekbarStyle,
                    progress = liveProgress,
                    onSeek = { frac ->
                        isScrubbing = true
                        scrubFraction = frac.coerceIn(0f, 1f)
                    },
                    onSeekFinished = {
                        onSeekTo((scrubFraction * durationMs).roundToInt().toLong())
                        isScrubbing = false
                    },
                    isPlaying = playbackState.isPlaying,
                    activeColor = accentColor,
                    secondaryColor = visualPalette.vibrant,
                    tertiaryColor = visualPalette.dominant,
                    inactiveColor = Color.White.copy(alpha = 0.24f),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val elapsedMs = if (isScrubbing) (scrubFraction * durationMs).toLong() else playbackState.positionMs
                    Text(
                        text = formatBitChordDuration(elapsedMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.68f),
                    )

                    // Tappable PlaybackQualityBadge -> SignalPathDialog
                    Surface(
                        onClick = onOpenSignalPath,
                        shape = BitChordShapes.Pill,
                        color = Color.White.copy(alpha = 0.12f),
                        border = androidx.compose.foundation.BorderStroke(
                            0.5.dp,
                            Color.White.copy(alpha = 0.16f),
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = BitChordPaletteTokens.AccentRed,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = qualityBadgeText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.90f),
                            )
                        }
                    }

                    Text(
                        text = "-" + formatBitChordDuration((durationMs - elapsedMs).coerceAtLeast(0L)),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.68f),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Transport controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier.size(54.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        tint = Color.White,
                        modifier = Modifier.size(40.dp),
                    )
                }

                IconButton(
                    onClick = onPlayPause,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f)),
                ) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(44.dp),
                    )
                }

                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier.size(54.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = Color.White,
                        modifier = Modifier.size(40.dp),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Volume & Audio Output Route row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.65f),
                    modifier = Modifier.size(16.dp),
                )
                Slider(
                    value = volumeFraction,
                    onValueChange = { frac ->
                        volumeFraction = frac
                        val target = (frac * maxVol).roundToInt().coerceIn(0, maxVol)
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White.copy(alpha = 0.85f),
                        inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(24.dp),
                )
                Surface(
                    onClick = onOpenSignalPath,
                    shape = BitChordShapes.Pill,
                    color = Color.White.copy(alpha = 0.10f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Headphones, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(13.dp))
                        Text(
                            text = dspState.outputRouteLabel,
                            fontSize = 10.sp,
                            color = Color.White.copy(alpha = 0.82f),
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Bottom action pills (Lyrics, Queue, EQ/DSP, Dual-Deck Mix, Sleep Timer, Video/More)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PlayerActionPill(
                    icon = Icons.Rounded.Lyrics,
                    label = "Lyrics",
                    active = activeDeck == BitChordPlayerDeck.LYRICS,
                    onClick = {
                        activeDeck = if (activeDeck == BitChordPlayerDeck.LYRICS) {
                            BitChordPlayerDeck.ARTWORK
                        } else {
                            BitChordPlayerDeck.LYRICS
                        }
                    },
                )
                PlayerActionPill(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    label = "Queue",
                    active = activeDeck == BitChordPlayerDeck.QUEUE,
                    onClick = {
                        activeDeck = if (activeDeck == BitChordPlayerDeck.QUEUE) {
                            BitChordPlayerDeck.ARTWORK
                        } else {
                            BitChordPlayerDeck.QUEUE
                        }
                    },
                )
                PlayerActionPill(
                    icon = Icons.Rounded.Equalizer,
                    label = if (dspState.eqEnabled) "EQ · On" else "EQ/DSP",
                    active = dspState.eqEnabled,
                    onClick = onOpenEqualizer,
                )
                PlayerActionPill(
                    icon = Icons.Rounded.Tune,
                    label = "Dual-Deck Mix",
                    active = false,
                    onClick = onOpenDualDeck,
                )
                PlayerActionPill(
                    icon = Icons.Rounded.Timer,
                    label = sleepTimerRemainingMs?.let { "${(it / 60_000L) + 1}m" } ?: "Sleep Timer",
                    active = sleepTimerRemainingMs != null,
                    onClick = { showSleepTimerDialog = true },
                )
                PlayerActionPill(
                    icon = Icons.Rounded.ChatBubbleOutline,
                    label = "Video/More",
                    active = false,
                    onClick = {
                        onFetchComments()
                        showCommentsDialog = true
                    },
                )
            }
        }
    }

    // Sleep Timer Dialog
    if (showSleepTimerDialog) {
        AlertDialog(
            onDismissRequest = { showSleepTimerDialog = false },
            containerColor = Color(0xFF1C1C1E),
            title = { Text("Sleep Timer", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10, 15, 30, 45, 60).forEach { mins ->
                        Surface(
                            onClick = {
                                onStartSleepTimer(mins)
                                showSleepTimerDialog = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.08f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "$mins minutes",
                                color = Color.White,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            onStartSleepEndOfTrack()
                            showSleepTimerDialog = false
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "End of current track",
                            color = Color.White,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            },
            confirmButton = {
                if (sleepTimerRemainingMs != null || dspState.sleepAfterCurrentTrack) {
                    TextButton(onClick = {
                        onCancelSleepTimer()
                        showSleepTimerDialog = false
                    }) {
                        Text("Turn Off Timer", color = BitChordPaletteTokens.AccentRed)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showSleepTimerDialog = false }) {
                    Text("Close", color = Color.White)
                }
            },
        )
    }

    // Video Comments & Track Info Dialog
    if (showCommentsDialog) {
        Dialog(
            onDismissRequest = { showCommentsDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .heightIn(max = 680.dp),
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF18181B),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Track Details & Comments", style = MaterialTheme.typography.titleLarge, color = Color.White)
                        IconButton(onClick = { showCommentsDialog = false }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }

                    Surface(
                        shape = BitChordShapes.SettingsGroup,
                        color = Color.White.copy(alpha = 0.07f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(track.title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text("${track.artist} · ${track.album.ifBlank { "Single" }}", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f))
                            Text(qualityBadgeText, style = MaterialTheme.typography.labelSmall, color = BitChordPaletteTokens.AccentRed)
                        }
                    }

                    if (isLoadingComments) {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = BitChordPaletteTokens.AccentRed)
                        }
                    } else if (videoComments.isEmpty()) {
                        Text(
                            text = "No online video comments found for this track.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.65f),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 380.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            itemsIndexed(videoComments, key = { idx, item -> "${item.id}_$idx" }) { _, comment ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White.copy(alpha = 0.06f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(comment.author, style = MaterialTheme.typography.labelMedium, color = BitChordPaletteTokens.AccentRed)
                                            Text(comment.publishedText, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.5f))
                                        }
                                        Text(comment.text, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Lyrics Offset Dialog (±120s)
    if (showLyricsOffsetDialog) {
        val found = (lyricsState as? LyricsUiState.Found)?.lyrics
        if (found != null) {
            var offsetMs by remember(found.offsetMs) { mutableLongStateOf(found.offsetMs) }
            AlertDialog(
                onDismissRequest = { showLyricsOffsetDialog = false },
                containerColor = Color(0xFF1C1C1E),
                title = { Text("Lyrics Timing Offset (±120s)", color = Color.White) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = String.format(Locale.US, "%+.2f s (%+d ms)", offsetMs / 1000f, offsetMs),
                            style = MaterialTheme.typography.titleMedium,
                            color = BitChordPaletteTokens.AccentRed,
                        )
                        Slider(
                            value = offsetMs.toFloat(),
                            onValueChange = {
                                offsetMs = it.roundToInt().toLong().coerceIn(SyncedLyrics.MIN_OFFSET_MS, SyncedLyrics.MAX_OFFSET_MS)
                                onUpdateLyricsOffset(offsetMs)
                            },
                            valueRange = SyncedLyrics.MIN_OFFSET_MS.toFloat()..SyncedLyrics.MAX_OFFSET_MS.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = BitChordPaletteTokens.AccentRed,
                                activeTrackColor = BitChordPaletteTokens.AccentRed,
                            ),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(-500L, -100L, 100L, 500L).forEach { step ->
                                OutlinedButton(
                                    onClick = {
                                        offsetMs = (offsetMs + step).coerceIn(SyncedLyrics.MIN_OFFSET_MS, SyncedLyrics.MAX_OFFSET_MS)
                                        onUpdateLyricsOffset(offsetMs)
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(if (step > 0) "+${step}ms" else "${step}ms", fontSize = 11.sp, color = Color.White)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        offsetMs = 0L
                        onUpdateLyricsOffset(0L)
                    }) {
                        Text("Reset", color = BitChordPaletteTokens.AccentRed)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showLyricsOffsetDialog = false }) {
                        Text("Done", color = Color.White)
                    }
                },
            )
        }
    }

    // Lyrics Search & Candidates Dialog
    if (showLyricsSearchDialog) {
        var manualQuery by remember(track.title) { mutableStateOf("${track.title} - ${track.artist}") }
        Dialog(
            onDismissRequest = { showLyricsSearchDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .heightIn(max = 680.dp),
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF18181B),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Search & Match Lyrics", style = MaterialTheme.typography.titleLarge, color = Color.White)
                        IconButton(onClick = { showLyricsSearchDialog = false }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = manualQuery,
                            onValueChange = { manualQuery = it },
                            label = { Text("Title - Artist") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                onSearchLyricsManually(manualQuery)
                                showLyricsSearchDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BitChordPaletteTokens.AccentRed),
                        ) {
                            Icon(Icons.Rounded.Search, null)
                        }
                    }

                    if (isSearchingCandidates) {
                        Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = BitChordPaletteTokens.AccentRed)
                        }
                    } else if (lyricsCandidates.isEmpty()) {
                        Text("No LRCLIB candidates returned yet.", color = Color.White.copy(alpha = 0.7f))
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            itemsIndexed(lyricsCandidates, key = { idx, c -> "${c.id}_$idx" }) { _, cand ->
                                Surface(
                                    onClick = {
                                        onSelectLyricsCandidate(cand)
                                        showLyricsSearchDialog = false
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White.copy(alpha = 0.07f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(cand.trackName.ifBlank { "Untitled" }, color = Color.White, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = buildString {
                                                append(cand.artistName)
                                                if (!cand.syncedLyrics.isNullOrBlank()) append(" · Synced")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.7f),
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

    // LyricsShareCardDialog
    val foundLyrics = (lyricsState as? LyricsUiState.Found)?.lyrics
    if (shareCardLineIndex != null && foundLyrics != null) {
        LyricsShareCardDialog(
            trackTitle = track.title,
            artist = track.artist,
            artworkUri = track.artworkUri,
            lines = foundLyrics.lines,
            initialSelectedIndex = shareCardLineIndex ?: 0,
            onDismiss = { shareCardLineIndex = null },
        )
    }

    // LyricsEditorDialog
    if (showLyricsEditorDialog) {
        LyricsEditorDialog(
            trackTitle = track.title,
            initialLines = foundLyrics?.lines ?: emptyList(),
            onSave = { edited ->
                onEditLyrics(edited)
                showLyricsEditorDialog = false
            },
            onDismiss = { showLyricsEditorDialog = false },
        )
    }
}

@Composable
private fun PlayerActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = BitChordShapes.Pill,
        color = if (active) BitChordPaletteTokens.AccentRed else Color.White.copy(alpha = 0.12f),
        border = androidx.compose.foundation.BorderStroke(
            0.5.dp,
            if (active) BitChordPaletteTokens.AccentRed else Color.White.copy(alpha = 0.18f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun BitChordLyricsPanel(
    track: Track,
    lyricsState: LyricsUiState,
    positionMs: Long,
    fontScale: Float,
    lyricsStyle: LastWaveLyricsStyle = LastWaveLyricsStyle.FLOW,
    accentColor: Color = BitChordPaletteTokens.AccentRed,
    onSeekTo: (Long) -> Unit,
    onRetry: () -> Unit,
    onTranslate: () -> Unit,
    onOpenOffset: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenEditor: () -> Unit,
    onShareLine: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Lyrics quick toolbar (Translate, ±120s Offset, Search, Edit, Share)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LyricsToolChip(Icons.Rounded.Translate, "Translate", onTranslate)
            LyricsToolChip(Icons.Rounded.Timer, "Offset ±120s", onOpenOffset)
            LyricsToolChip(Icons.Rounded.Search, "Match", onOpenSearch)
            LyricsToolChip(Icons.Rounded.Edit, "Edit", onOpenEditor)
            if (lyricsState is LyricsUiState.Found && lyricsState.lyrics.lines.isNotEmpty()) {
                val activeIdx = lyricsState.lyrics.activeIndex(positionMs).coerceAtLeast(0)
                LyricsToolChip(Icons.Rounded.FormatQuote, "Share Card") {
                    onShareLine(activeIdx)
                }
            }
        }

        when (lyricsState) {
            LyricsUiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = BitChordPaletteTokens.AccentRed)
                }
            }

            LyricsUiState.NotFound, LyricsUiState.Offline -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (lyricsState is LyricsUiState.Offline) "Offline — lyrics cached unavailable" else "No synced lyrics found for ${track.title}",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.80f),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onRetry,
                            colors = ButtonDefaults.buttonColors(containerColor = BitChordPaletteTokens.AccentRed),
                        ) {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry")
                        }
                        OutlinedButton(onClick = onOpenSearch) {
                            Text("Manual Match", color = Color.White)
                        }
                    }
                }
            }

            is LyricsUiState.Error -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(lyricsState.message, color = BitChordPaletteTokens.AccentRed, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(containerColor = BitChordPaletteTokens.AccentRed),
                    ) {
                        Text("Retry")
                    }
                }
            }

            is LyricsUiState.Found -> {
                val lyrics = remember(lyricsState.lyrics) {
                    lyricsState.lyrics.withSynthesizedWordTimings()
                }
                val activeIndex = lyrics.activeIndex(positionMs)
                val listState = rememberLazyListState()
                var autoFollow by remember(lyrics.source, lyrics.lines.size) { mutableStateOf(true) }

                LaunchedEffect(listState) {
                    listState.interactionSource.interactions.collect { interaction ->
                        if (interaction is androidx.compose.foundation.interaction.DragInteraction.Start) {
                            autoFollow = false
                        }
                    }
                }

                LaunchedEffect(activeIndex, autoFollow) {
                    if (activeIndex >= 0 && autoFollow && lyrics.synced) {
                        listState.animateScrollToItem(
                            index = (activeIndex - 1).coerceAtLeast(0),
                        )
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 44.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    itemsIndexed(lyrics.lines, key = { idx, line -> "${idx}_${line.timeMs}" }) { idx, line ->
                        val isActive = idx == activeIndex
                        val distance = if (activeIndex >= 0) kotlin.math.abs(idx - activeIndex) else 1
                        val lineAlpha = when {
                            !lyrics.synced -> 0.92f
                            isActive -> 1.0f
                            distance == 1 -> 0.72f
                            distance == 2 -> 0.54f
                            else -> 0.40f
                        }

                        val activeScale by animateFloatAsState(
                            targetValue = when {
                                !isActive -> 1.0f
                                lyricsStyle == LastWaveLyricsStyle.FLOW -> 1.06f
                                else -> 1.02f
                            },
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "lyric_scale",
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    scaleX = activeScale
                                    scaleY = activeScale
                                }
                                .clip(RoundedCornerShape(12.dp))
                                .then(
                                    if (isActive && lyricsStyle == LastWaveLyricsStyle.HALO) {
                                        Modifier
                                            .background(accentColor.copy(alpha = 0.22f))
                                            .border(0.5.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable {
                                    if (lyrics.synced && line.timeMs >= 0L) {
                                        onSeekTo(lyrics.seekPositionFor(line))
                                    } else {
                                        onShareLine(idx)
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            if (isActive && line.hasWordTiming) {
                                val wordAnnotated = dev.auralis.studio.ui.experience.shared.buildKaraokeLineAnnotatedString(
                                    line = line,
                                    activeWordIdx = lyrics.activeWordIndex(idx, positionMs),
                                    positionMs = positionMs,
                                    offsetMs = lyrics.offsetMs,
                                    activeColor = if (lyricsStyle == LastWaveLyricsStyle.SWEPT) accentColor else Color.White,
                                    passedColor = Color.White.copy(alpha = 0.88f),
                                    upcomingColor = Color.White.copy(alpha = 0.44f),
                                )
                                Text(
                                    text = wordAnnotated ?: buildAnnotatedString { append(line.text.ifBlank { "..." }) },
                                    style = androidx.compose.ui.text.TextStyle(
                                        fontSize = (24f * fontScale).sp,
                                        lineHeight = (32f * fontScale).sp,
                                        textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                                    ),
                                    textAlign = TextAlign.Center,
                                )
                            } else {
                                Text(
                                    text = line.text.ifBlank { "..." },
                                    style = androidx.compose.ui.text.TextStyle(
                                        fontSize = ((if (isActive) 24f else 20f) * fontScale).sp,
                                        lineHeight = ((if (isActive) 32f else 27f) * fontScale).sp,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                                        textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                                    ),
                                    color = Color.White.copy(alpha = lineAlpha),
                                    textAlign = TextAlign.Center,
                                    modifier = if (!isActive && lyrics.synced && distance >= 3) {
                                        Modifier.blur(1.dp)
                                    } else Modifier,
                                )
                            }

                            if (!line.translation.isNullOrBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = line.translation,
                                    style = androidx.compose.ui.text.TextStyle(
                                        fontSize = (15f * fontScale).sp,
                                        textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                                    ),
                                    color = Color.White.copy(alpha = if (isActive) 0.85f else 0.52f),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
                if (lyrics.synced && !autoFollow && activeIndex >= 0) {
                    androidx.compose.material3.FilledTonalButton(
                        onClick = { autoFollow = true },
                        modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp),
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
private fun LyricsToolChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = BitChordShapes.Pill,
        color = Color.White.copy(alpha = 0.14f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(14.dp))
            Text(label, fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun BitChordQueuePanel(
    queue: List<MediaItem>,
    currentIndex: Int,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    autoplayEnabled: Boolean,
    onlineUpNextQueue: List<CanonicalRecording>,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onJumpIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onPlayOnlineNext: (CanonicalRecording) -> Unit,
    onOpenDualDeck: () -> Unit,
    onOpenEq: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Queue Controls Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QueueTogglePill(
                icon = Icons.Rounded.Shuffle,
                label = "Shuffle",
                active = shuffleEnabled,
                onClick = onToggleShuffle,
            )
            QueueTogglePill(
                icon = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                label = when (repeatMode) {
                    Player.REPEAT_MODE_ALL -> "Repeat All"
                    Player.REPEAT_MODE_ONE -> "Repeat One"
                    else -> "Repeat Off"
                },
                active = repeatMode != Player.REPEAT_MODE_OFF,
                onClick = onCycleRepeat,
            )
            QueueTogglePill(
                icon = Icons.Rounded.AutoAwesome,
                label = "Autoplay",
                active = autoplayEnabled,
                onClick = onToggleAutoplay,
            )
            QueueTogglePill(
                icon = Icons.Rounded.Tune,
                label = "Dual-Deck",
                active = false,
                onClick = onOpenDualDeck,
            )
            QueueTogglePill(
                icon = Icons.Rounded.Equalizer,
                label = "EQ",
                active = false,
                onClick = onOpenEq,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Playing Queue (${queue.size})",
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
            )
            if (queue.isNotEmpty()) {
                TextButton(onClick = onClearQueue) {
                    Text("Clear", color = BitChordPaletteTokens.AccentRed)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(bottom = 12.dp),
        ) {
            itemsIndexed(queue, key = { idx, item -> "${idx}_${item.mediaId}" }) { idx, item ->
                val isCurrent = idx == currentIndex
                Surface(
                    onClick = { onJumpIndex(idx) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isCurrent) {
                        BitChordPaletteTokens.AccentRed.copy(alpha = 0.24f)
                    } else {
                        Color.White.copy(alpha = 0.08f)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BitChordArtworkImage(
                            artworkUri = item.mediaMetadata.artworkUri?.toString(),
                            contentDescription = item.mediaMetadata.title?.toString(),
                            shape = RoundedCornerShape(7.dp),
                            modifier = Modifier.size(40.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.mediaMetadata.title?.toString().orEmpty().ifBlank { "Track ${idx + 1}" },
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isCurrent) BitChordPaletteTokens.AccentRedSoft else Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = item.mediaMetadata.artist?.toString().orEmpty().ifBlank { "Unknown Artist" },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.65f),
                                maxLines = 1,
                            )
                        }
                        if (idx > 0) {
                            IconButton(
                                onClick = { onMoveItem(idx, idx - 1) },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, "Move up", tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(16.dp))
                            }
                        }
                        if (idx < queue.lastIndex) {
                            IconButton(
                                onClick = { onMoveItem(idx, idx + 1) },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, "Move down", tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(16.dp))
                            }
                        }
                        IconButton(
                            onClick = { onRemoveItem(idx) },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(Icons.Rounded.Delete, "Remove", tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            if (onlineUpNextQueue.isNotEmpty()) {
                item(key = "upnext_online_hdr") {
                    Text(
                        text = "Autoplay Recommendations",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                    )
                }
                itemsIndexed(onlineUpNextQueue.take(8), key = { _, rec -> "upnext_${rec.uiKey}" }) { _, rec ->
                    Surface(
                        onClick = { onPlayOnlineNext(rec) },
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.06f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BitChordArtworkImage(
                                artworkUri = rec.artworkUrl.takeIf { it.isNotBlank() },
                                contentDescription = rec.title,
                                shape = RoundedCornerShape(7.dp),
                                modifier = Modifier.size(38.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.title, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(rec.artist, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.65f), maxLines = 1)
                            }
                            Icon(Icons.Rounded.PlayArrow, null, tint = BitChordPaletteTokens.AccentRed)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueTogglePill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = BitChordShapes.Pill,
        color = if (active) BitChordPaletteTokens.AccentRed else Color.White.copy(alpha = 0.14f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(14.dp))
            Text(label, fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
        }
    }
}
