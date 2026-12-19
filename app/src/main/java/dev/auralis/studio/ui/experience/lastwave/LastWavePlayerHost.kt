package dev.auralis.studio.ui.experience.lastwave

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Comment
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import coil.compose.AsyncImage
import dev.auralis.studio.audio.DualDeckRuntimeState
import dev.auralis.studio.core.model.AppExperience
import dev.auralis.studio.core.model.AudioDspState
import dev.auralis.studio.core.model.AudioSignalPathStage
import dev.auralis.studio.core.model.ExperienceUiPreferences
import dev.auralis.studio.core.model.LastWaveLyricsStyle
import dev.auralis.studio.core.model.LastWaveSeekbarStyle
import dev.auralis.studio.core.model.LyricsLine
import dev.auralis.studio.core.model.LyricsUiState
import dev.auralis.studio.core.model.PlayerSurfaceMode
import dev.auralis.studio.core.model.SyncedLyrics
import dev.auralis.studio.core.model.ThemeSettings
import dev.auralis.studio.core.model.ThemeStyle
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.core.model.VideoCommentItem
import dev.auralis.studio.lyrics.LrclibTrack
import dev.auralis.studio.online.CanonicalRecording
import dev.auralis.studio.playback.PlaybackUiState
import dev.auralis.studio.ui.experience.shared.AnimatedShaderBackground
import dev.auralis.studio.ui.experience.shared.ArtworkVisualPalette
import dev.auralis.studio.ui.experience.shared.BackdropShaderStyle
import dev.auralis.studio.ui.experience.shared.CassetteTapeSurface
import dev.auralis.studio.ui.experience.shared.DjDeckState
import dev.auralis.studio.ui.experience.shared.DualDeckMixSheet
import dev.auralis.studio.ui.experience.shared.DualDeckMixState
import dev.auralis.studio.ui.experience.shared.EqPresetOption
import dev.auralis.studio.ui.experience.shared.EqualizerAndSignalDialog
import dev.auralis.studio.ui.experience.shared.EqualizerControlState
import dev.auralis.studio.ui.experience.shared.ExperienceSeekbar
import dev.auralis.studio.ui.experience.shared.LyricsEditorDialog
import dev.auralis.studio.ui.experience.shared.LyricsShareCardDialog
import dev.auralis.studio.ui.experience.shared.ReverbPresetOption
import dev.auralis.studio.ui.experience.shared.RingProgressSurface
import dev.auralis.studio.ui.experience.shared.SeekbarStyle
import dev.auralis.studio.ui.experience.shared.SignalPathDialog
import dev.auralis.studio.ui.experience.shared.SignalPathSnapshot
import dev.auralis.studio.ui.experience.shared.SignalVerdict
import dev.auralis.studio.ui.experience.shared.UnifiedCustomizationSheet
import dev.auralis.studio.ui.experience.shared.UnifiedCustomizationState
import dev.auralis.studio.ui.experience.shared.UnifiedFeaturesHubDialog
import dev.auralis.studio.ui.experience.shared.UnifiedLyricsStyle
import dev.auralis.studio.ui.experience.shared.UnifiedPlayerShape
import dev.auralis.studio.ui.experience.shared.VinylTurntableSurface
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class PlayerPaneMode {
    ARTWORK,
    LYRICS,
    QUEUE,
}

@Composable
fun LastWavePlayerHost(
    track: Track?,
    playbackState: PlaybackUiState,
    lyricsClock: dev.auralis.studio.lyrics.LyricsClock? = null,
    artworkPalette: ArtworkVisualPalette,
    isLiked: Boolean,
    uiPrefs: ExperienceUiPreferences,
    themeSettings: ThemeSettings,
    selectedExperience: AppExperience,
    shaderStyle: BackdropShaderStyle,
    audioDspState: AudioDspState,
    signalStages: List<AudioSignalPathStage>,
    dualDeckRuntimeState: DualDeckRuntimeState,
    availableTracks: List<Track>,
    onlineTracks: List<CanonicalRecording>,
    lyricsState: LyricsUiState,
    lyricsCandidates: List<LrclibTrack>,
    isSearchingLyricsCandidates: Boolean,
    sleepTimerRemainingMs: Long?,
    autoplayEnabled: Boolean,
    videoComments: List<VideoCommentItem>,
    isLoadingComments: Boolean,
    onCollapse: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleLike: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onUpdateUiPrefs: ((ExperienceUiPreferences) -> ExperienceUiPreferences) -> Unit,
    onUpdateTheme: (ThemeSettings) -> Unit,
    onSwitchExperience: (AppExperience) -> Unit,
    onOpenExperiencePicker: () -> Unit,
    onChangeShaderStyle: (BackdropShaderStyle) -> Unit,
    onUpdateDspState: (AudioDspState) -> Unit,
    onUpdateEightDEnabled: (Boolean) -> Unit,
    onUpdateEightDSpeed: (Float) -> Unit,
    onUpdateEightDDepth: (Float) -> Unit,
    onUpdateEightDRoomWarmth: (Float) -> Unit,
    onLoadDualDeckBTrack: (Track) -> Unit,
    onLoadDualDeckBOnlineTrack: (CanonicalRecording) -> Unit,
    onToggleDualDeckBPlay: () -> Unit,
    onSeekDualDeckB: (Float) -> Unit,
    onSetDualDeckCrossfader: (Float) -> Unit,
    onSetDualDeckVolumes: (Float, Float) -> Unit,
    onStopDualDeckB: () -> Unit,
    onStartSleepTimer: (Int) -> Unit,
    onEndOfTrackSleepTimer: () -> Unit,
    onCancelSleepTimer: () -> Unit,
    onOpenSleepTimerDialog: () -> Unit,
    onRetryLyrics: () -> Unit,
    onRequestLyricsTranslation: () -> Unit,
    onUpdateLyricsOffset: (Long) -> Unit,
    onLoadLyricsCandidates: () -> Unit,
    onSelectLyricsCandidate: (LrclibTrack) -> Unit,
    onSearchLyricsManually: (String) -> Unit,
    onEditLyricsLines: (List<LyricsLine>) -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onFetchComments: () -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var paneMode by remember { mutableStateOf(PlayerPaneMode.ARTWORK) }
    var showAudioControls by remember { mutableStateOf(false) }
    var showSignalPath by remember { mutableStateOf(false) }
    var showDualDeck by remember { mutableStateOf(false) }
    var showLyricsShare by remember { mutableStateOf(false) }
    var showLyricsEditor by remember { mutableStateOf(false) }
    var showCommentsDialog by remember { mutableStateOf(false) }
    var showLyricsSourceDialog by remember { mutableStateOf(false) }
    var showShaderPicker by remember { mutableStateOf(false) }
    var showCustomizationSheet by remember { mutableStateOf(false) }
    var showFeaturesHub by remember { mutableStateOf(false) }

    // Double-tap visual feedback overlays
    var doubleTapHint by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(doubleTapHint) {
        if (doubleTapHint != null) {
            delay(750L)
            doubleTapHint = null
        }
    }

    var verticalDrag by remember { mutableFloatStateOf(0f) }
    val durationMs = playbackState.durationMs.coerceAtLeast(track?.durationMs ?: 0L).coerceAtLeast(1L)
    val positionMs = playbackState.positionMs.coerceIn(0L, durationMs)
    var scrubbingProgress by remember { mutableStateOf<Float?>(null) }
    val currentProgress = scrubbingProgress ?: (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)

    // Convert AudioDspState -> EqualizerControlState for shared EqualizerAndSignalDialog
    val eqControlState = remember(audioDspState, sleepTimerRemainingMs) {
        val reverbIdx = audioDspState.reverbPreset.coerceIn(0, ReverbPresetOption.entries.lastIndex)
        val matchedPreset = EqPresetOption.BuiltIn.firstOrNull {
            it.name.equals(audioDspState.eqPresetName, ignoreCase = true)
        }?.id ?: "flat"
        EqualizerControlState(
            enabled = audioDspState.eqEnabled,
            bandCount = audioDspState.bandLevelsDb.size.let { if (it == 7) 7 else 10 },
            bandsDb = audioDspState.bandLevelsDb,
            activePresetId = matchedPreset,
            tonePadX = (audioDspState.tonePadX * 5f).roundToInt().coerceIn(-5, 5),
            tonePadY = (audioDspState.tonePadY * 5f).roundToInt().coerceIn(-5, 5),
            tonePadFocused = false,
            bassBoost = (audioDspState.bassBoostStrength / 1000f).coerceIn(0f, 1f),
            reverbPreset = ReverbPresetOption.entries[reverbIdx],
            loudness = (audioDspState.loudnessGainMb / 1500f).coerceIn(0f, 1f),
            balance = audioDspState.balanceLR,
            speed = audioDspState.speed,
            pitchSemitones = ((audioDspState.pitch - 1f) * 12f).coerceIn(-12f, 12f),
            crossfadeSeconds = audioDspState.crossfadeSeconds.toFloat(),
            skipSilence = audioDspState.skipSilenceEnabled,
            sleepTimerMinutes = sleepTimerRemainingMs?.let { ((it + 59_999L) / 60_000L).toInt().coerceAtLeast(1) },
            sleepAfterCurrentTrack = audioDspState.sleepAfterCurrentTrack,
            eightDEnabled = audioDspState.eightDEnabled,
            eightDSpeedHz = audioDspState.eightDSpeed,
            eightDDepth = audioDspState.eightDDepth,
            eightDRoomWarmth = audioDspState.eightDRoomWarmth,
        )
    }

    val signalSnapshot = remember(audioDspState, signalStages, track) {
        val srcCodec = track?.mimeType?.substringAfter('/')?.uppercase() ?: "FLAC / AAC"
        val verdict = when {
            !audioDspState.eqEnabled && audioDspState.sampleRateHz >= 48_000 -> SignalVerdict.BIT_PERFECT
            audioDspState.eqEnabled -> SignalVerdict.ENHANCED
            else -> SignalVerdict.DIRECT
        }
        SignalPathSnapshot(
            verdict = verdict,
            sourceCodec = srcCodec,
            sourceSampleRateHz = audioDspState.sampleRateHz,
            sourceBitDepth = audioDspState.bitDepth,
            sourceBitrateKbps = if (audioDspState.bitDepth >= 24) 2116 else 1411,
            decoderName = signalStages.getOrNull(1)?.title ?: "Media3 / FFmpeg PCM",
            decoderFormat = signalStages.getOrNull(1)?.detail ?: "32-bit Float PCM",
            dspEnabled = audioDspState.eqEnabled,
            dspSummary = buildString {
                append(if (audioDspState.eqEnabled) "10-Band EQ (${audioDspState.eqPresetName})" else "Bypassed")
                if (audioDspState.automixEnabled) append(" + AutoMix")
            },
            outputDevice = audioDspState.outputRouteLabel,
            outputSampleRateHz = audioDspState.sampleRateHz,
            outputBitDepth = audioDspState.bitDepth,
        )
    }

    val liveDualDeckState = remember(dualDeckRuntimeState, track, playbackState.isPlaying, currentProgress, positionMs, durationMs) {
        val deckBDur = dualDeckRuntimeState.deckBDurationMs.coerceAtLeast(1L)
        val deckBProg = if (dualDeckRuntimeState.deckBDurationMs > 0L) {
            (dualDeckRuntimeState.deckBPositionMs.toFloat() / deckBDur.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        DualDeckMixState(
            deckA = DjDeckState(
                label = "DECK A",
                title = dualDeckRuntimeState.deckATitle.ifBlank { track?.title ?: "Active Track" },
                artist = dualDeckRuntimeState.deckAArtist.ifBlank { track?.artist ?: "LastWave" },
                artworkUri = dualDeckRuntimeState.deckAArtworkUri ?: track?.artworkUri,
                bpm = 124f,
                progress = currentProgress,
                isPlaying = playbackState.isPlaying,
                volume = dualDeckRuntimeState.deckAVolume,
                positionMs = positionMs,
                durationMs = durationMs,
            ),
            deckB = DjDeckState(
                label = "DECK B",
                title = dualDeckRuntimeState.deckBTitle.ifBlank { "Select Deck B Track" },
                artist = dualDeckRuntimeState.deckBArtist.ifBlank { "Tap below to load a track" },
                artworkUri = dualDeckRuntimeState.deckBArtworkUri,
                bpm = 124f,
                progress = deckBProg,
                isPlaying = dualDeckRuntimeState.deckBPlaying,
                volume = dualDeckRuntimeState.deckBVolume,
                positionMs = dualDeckRuntimeState.deckBPositionMs,
                durationMs = dualDeckRuntimeState.deckBDurationMs,
            ),
            crossfader = dualDeckRuntimeState.crossfader,
            deckBLoading = dualDeckRuntimeState.deckBLoading,
            deckBError = dualDeckRuntimeState.deckBError,
            deckAVolume = dualDeckRuntimeState.deckAVolume,
            deckBVolume = dualDeckRuntimeState.deckBVolume,
        )
    }

    val resolvedBackdropStyle = remember(uiPrefs.backdropStyle, shaderStyle) {
        BackdropShaderStyle.entries.firstOrNull { it.name.equals(uiPrefs.backdropStyle, ignoreCase = true) }
            ?: shaderStyle
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF060A0B))
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (verticalDrag > 140f) onCollapse()
                        verticalDrag = 0f
                    },
                    onDragCancel = { verticalDrag = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        if (dragAmount > 0 || verticalDrag > 0) {
                            verticalDrag = (verticalDrag + dragAmount).coerceAtLeast(0f)
                        }
                    },
                )
            }
            .graphicsLayer { translationY = verticalDrag * 0.4f },
    ) {
        AnimatedShaderBackground(
            style = resolvedBackdropStyle,
            artworkUri = track?.artworkUri,
            palette = artworkPalette,
            isPlaying = playbackState.isPlaying,
            scrimAlpha = 0.50f,
            modifier = Modifier.fillMaxSize(),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Bar: Collapse, Pane Switcher (Artwork / Lyrics / Queue), Shader / Comments
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onCollapse) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Collapse Player", tint = Color.White, modifier = Modifier.size(30.dp))
                }

                // Pane pill switcher
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.12f),
                ) {
                    Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        PaneSwitchPill("Player", paneMode == PlayerPaneMode.ARTWORK) { paneMode = PlayerPaneMode.ARTWORK }
                        PaneSwitchPill("Lyrics", paneMode == PlayerPaneMode.LYRICS) { paneMode = PlayerPaneMode.LYRICS }
                        PaneSwitchPill("Queue", paneMode == PlayerPaneMode.QUEUE) { paneMode = PlayerPaneMode.QUEUE }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showFeaturesHub = true }) {
                        Icon(Icons.Rounded.DashboardCustomize, contentDescription = "Studio Features Hub", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { showShaderPicker = !showShaderPicker }) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = "Backdrop Shader", tint = Color.White, modifier = Modifier.size(21.dp))
                    }
                }
            }

            // Optional inline Shader Style Quick Strip
            AnimatedVisibility(visible = showShaderPicker) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BackdropShaderStyle.entries.forEach { st ->
                        FilterChip(
                            selected = resolvedBackdropStyle == st,
                            onClick = {
                                onChangeShaderStyle(st)
                                onUpdateUiPrefs { it.withUnifiedBackdrop(st.name) }
                            },
                            label = { Text(st.label, fontSize = 11.sp) },
                        )
                    }
                }
            }

            // Center Stage: Artwork / ModernLyricsView / QueuePanel
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = paneMode,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                    label = "playerPane",
                ) { mode ->
                    when (mode) {
                        PlayerPaneMode.ARTWORK -> {
                            PlayerArtworkStage(
                                track = track,
                                surfaceMode = uiPrefs.playerSurfaceMode,
                                isPlaying = playbackState.isPlaying,
                                progress = currentProgress,
                                durationMs = durationMs,
                                positionMs = positionMs,
                                lyricsState = lyricsState,
                                artworkPalette = artworkPalette,
                                doubleTapHint = doubleTapHint,
                                onTogglePlay = onPlayPause,
                                onSeekFraction = { frac -> onSeekTo((frac * durationMs).toLong()) },
                                onSwipeNext = onNext,
                                onSwipePrevious = onPrevious,
                                onDoubleTapSeekDelta = { deltaMs ->
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val target = (positionMs + deltaMs).coerceIn(0L, durationMs)
                                    onSeekTo(target)
                                    doubleTapHint = if (deltaMs < 0) "-5s" else "+5s"
                                },
                                onDoubleTapLike = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onToggleLike()
                                    doubleTapHint = if (!isLiked) "Liked" else "Unliked"
                                },
                            )
                        }

                        PlayerPaneMode.LYRICS -> {
                            ModernLyricsView(
                                lyricsState = lyricsState,
                                positionMs = positionMs,
                                isPlaying = playbackState.isPlaying,
                                lyricsClock = lyricsClock,
                                lyricsStyle = uiPrefs.lyricsStyle,
                                fontScale = uiPrefs.lyricsFontScale,
                                onStyleChange = { st -> onUpdateUiPrefs { it.withUnifiedLyrics(st) } },
                                onFontScaleChange = { sc -> onUpdateUiPrefs { it.copy(lyricsFontScale = sc) } },
                                onSeekTo = onSeekTo,
                                onRetry = onRetryLyrics,
                                onTranslate = onRequestLyricsTranslation,
                                onUpdateOffset = onUpdateLyricsOffset,
                                onOpenShareCard = { showLyricsShare = true },
                                onOpenEditor = { showLyricsEditor = true },
                                onOpenSourcePicker = {
                                    onLoadLyricsCandidates()
                                    showLyricsSourceDialog = true
                                },
                            )
                        }

                        PlayerPaneMode.QUEUE -> {
                            QueuePanel(
                                queue = playbackState.queue,
                                currentIndex = playbackState.currentIndex,
                                autoplayEnabled = autoplayEnabled,
                                onPlayIndex = onPlayQueueIndex,
                                onMoveItem = onMoveQueueItem,
                                onRemoveItem = onRemoveQueueItem,
                                onClearQueue = onClearQueue,
                                onToggleAutoplay = onToggleAutoplay,
                            )
                        }
                    }
                }
            }

            // Bottom Controls Section (Metadata + Quality Badge + Seekbar + Transport + Utility Row)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Title, Artist, Like, AppleMusicQualityBadge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track?.title?.ifBlank { "No Track Playing" } ?: "No Track Playing",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee(),
                        )
                        Text(
                            text = track?.artist?.ifBlank { "Unknown Artist" } ?: "Select a track from Feed or Playlists",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.76f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        track?.let { t ->
                            IconButton(onClick = { onAddToPlaylist(t) }) {
                                Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = "Add to playlist", tint = Color.White.copy(alpha = 0.85f))
                            }
                        }
                        IconButton(onClick = onToggleLike) {
                            Icon(
                                imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Like",
                                tint = if (isLiked) MaterialTheme.colorScheme.primary else Color.White,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                }

                // AppleMusicQualityBadge (tappable -> SignalPathDialog) + SeekbarStyle cycle pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    AppleMusicQualityBadge(
                        dspState = audioDspState,
                        track = track,
                        onClick = { showSignalPath = true },
                    )

                    val sharedSeekbarStyle = remember(uiPrefs.seekbarStyle, uiPrefs.lastwaveSeekbarStyle) {
                        SeekbarStyle.entries.firstOrNull { it.name.equals(uiPrefs.seekbarStyle, ignoreCase = true) }
                            ?: when (uiPrefs.lastwaveSeekbarStyle) {
                                LastWaveSeekbarStyle.DEFAULT -> SeekbarStyle.ThinCapsule
                                LastWaveSeekbarStyle.WAVY -> SeekbarStyle.WavyRolling
                                LastWaveSeekbarStyle.WAVEFORM -> SeekbarStyle.LiquidWaveform
                            }
                    }

                    Surface(
                        onClick = {
                            val styles = SeekbarStyle.entries
                            val next = styles[(styles.indexOf(sharedSeekbarStyle) + 1) % styles.size]
                            onUpdateUiPrefs { it.withUnifiedSeekbar(next.name) }
                        },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = "Bar: ${sharedSeekbarStyle.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }

                // Switchable Seekbar (all 9 unified SeekbarStyle variants)
                val sharedSeekbarStyle = remember(uiPrefs.seekbarStyle, uiPrefs.lastwaveSeekbarStyle) {
                    SeekbarStyle.entries.firstOrNull { it.name.equals(uiPrefs.seekbarStyle, ignoreCase = true) }
                        ?: when (uiPrefs.lastwaveSeekbarStyle) {
                            LastWaveSeekbarStyle.DEFAULT -> SeekbarStyle.ThinCapsule
                            LastWaveSeekbarStyle.WAVY -> SeekbarStyle.WavyRolling
                            LastWaveSeekbarStyle.WAVEFORM -> SeekbarStyle.LiquidWaveform
                        }
                }
                ExperienceSeekbar(
                    style = sharedSeekbarStyle,
                    progress = currentProgress,
                    onSeek = { frac -> scrubbingProgress = frac },
                    onSeekFinished = {
                        scrubbingProgress?.let { frac ->
                            onSeekTo((frac * durationMs).toLong())
                        }
                        scrubbingProgress = null
                    },
                    isPlaying = playbackState.isPlaying,
                    activeColor = MaterialTheme.colorScheme.primary,
                    secondaryColor = MaterialTheme.colorScheme.secondary,
                    tertiaryColor = artworkPalette.vibrant,
                    inactiveColor = Color.White.copy(alpha = 0.24f),
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = formatDuration((currentProgress * durationMs).toLong()),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.75f),
                    )
                    Text(
                        text = formatDuration(durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.75f),
                    )
                }

                // Transport Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    IconButton(onClick = onToggleShuffle) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (playbackState.shuffleEnabled) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.72f),
                        )
                    }
                    IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(34.dp))
                    }
                    Surface(
                        onClick = onPlayPause,
                        shape = RoundedCornerShape(if (playbackState.isPlaying) 24.dp else 36.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(68.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Play/Pause",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                    IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(34.dp))
                    }
                    IconButton(onClick = onCycleRepeat) {
                        val (repIcon, repActive) = when (playbackState.repeatMode) {
                            Player.REPEAT_MODE_ONE -> Icons.Rounded.RepeatOne to true
                            Player.REPEAT_MODE_ALL -> Icons.Rounded.Repeat to true
                            else -> Icons.Rounded.Repeat to false
                        }
                        Icon(
                            imageVector = repIcon,
                            contentDescription = "Repeat",
                            tint = if (repActive) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.72f),
                        )
                    }
                }

                // Bottom Utility Row: Audio DSP & EQ, Lyrics, Queue, Comments, Timer, Share
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { showAudioControls = true }) {
                        Icon(Icons.Rounded.Equalizer, contentDescription = "Audio Controls & EQ", tint = Color.White)
                    }
                    IconButton(onClick = { paneMode = if (paneMode == PlayerPaneMode.LYRICS) PlayerPaneMode.ARTWORK else PlayerPaneMode.LYRICS }) {
                        Icon(
                            Icons.Rounded.Lyrics,
                            contentDescription = "Lyrics",
                            tint = if (paneMode == PlayerPaneMode.LYRICS) MaterialTheme.colorScheme.primary else Color.White,
                        )
                    }
                    IconButton(onClick = { paneMode = if (paneMode == PlayerPaneMode.QUEUE) PlayerPaneMode.ARTWORK else PlayerPaneMode.QUEUE }) {
                        Icon(
                            Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = "Queue",
                            tint = if (paneMode == PlayerPaneMode.QUEUE) MaterialTheme.colorScheme.primary else Color.White,
                        )
                    }
                    IconButton(onClick = {
                        onFetchComments()
                        showCommentsDialog = true
                    }) {
                        Icon(Icons.Rounded.Comment, contentDescription = "Video Comments", tint = Color.White)
                    }
                    IconButton(onClick = onOpenSleepTimerDialog) {
                        Icon(
                            Icons.Rounded.Timer,
                            contentDescription = "Sleep Timer",
                            tint = if (sleepTimerRemainingMs != null) MaterialTheme.colorScheme.primary else Color.White,
                        )
                    }
                    IconButton(onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "Listening to ${track?.title ?: "music"} by ${track?.artist ?: "LastWave"} on LastWave")
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share Track"))
                    }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share", tint = Color.White)
                    }
                }
            }
        }
    }

    // AudioControlsSheet -> EqualizerAndSignalDialog (10-band Bezier EQ + Tone Pad + Bass + Reverb + Loudness + Speed/Pitch + Crossfade + Sleep Timer + DualDeckMixSheet)
    if (showAudioControls) {
        EqualizerAndSignalDialog(
            state = eqControlState,
            onStateChange = { updated ->
                val reverbIdx = updated.reverbPreset.ordinal
                onUpdateDspState(
                    audioDspState.copy(
                        eqEnabled = updated.enabled,
                        bandLevelsDb = updated.bandsDb,
                        eqPresetName = EqPresetOption.BuiltIn.firstOrNull { it.id == updated.activePresetId }?.name ?: "Custom",
                        tonePadX = updated.tonePadX / 5f,
                        tonePadY = updated.tonePadY / 5f,
                        bassBoostStrength = (updated.bassBoost * 1000f).roundToInt().coerceIn(0, 1000),
                        reverbPreset = reverbIdx,
                        loudnessGainMb = (updated.loudness * 1500f).roundToInt().coerceIn(0, 1500),
                        loudnessNormalized = updated.loudness > 0.02f,
                        balanceLR = updated.balance,
                        speed = updated.speed,
                        pitch = (1f + updated.pitchSemitones / 12f).coerceIn(0.5f, 2f),
                        crossfadeSeconds = updated.crossfadeSeconds.roundToInt().coerceIn(0, 15),
                        skipSilenceEnabled = updated.skipSilence,
                        eightDEnabled = updated.eightDEnabled,
                        eightDSpeed = updated.eightDSpeedHz,
                        eightDDepth = updated.eightDDepth,
                        eightDRoomWarmth = updated.eightDRoomWarmth,
                    ),
                )
                if (updated.eightDEnabled != audioDspState.eightDEnabled) {
                    onUpdateEightDEnabled(updated.eightDEnabled)
                }
                if (updated.eightDSpeedHz != audioDspState.eightDSpeed) {
                    onUpdateEightDSpeed(updated.eightDSpeedHz)
                }
                if (updated.eightDDepth != audioDspState.eightDDepth) {
                    onUpdateEightDDepth(updated.eightDDepth)
                }
                if (updated.eightDRoomWarmth != audioDspState.eightDRoomWarmth) {
                    onUpdateEightDRoomWarmth(updated.eightDRoomWarmth)
                }
                if (updated.sleepAfterCurrentTrack) {
                    onEndOfTrackSleepTimer()
                } else if (updated.sleepTimerMinutes != eqControlState.sleepTimerMinutes) {
                    val mins = updated.sleepTimerMinutes
                    if (mins == null) onCancelSleepTimer() else onStartSleepTimer(mins)
                }
            },
            onOpenSignalPath = {
                showAudioControls = false
                showSignalPath = true
            },
            onOpenDualDeck = {
                showAudioControls = false
                showDualDeck = true
            },
            onDismiss = { showAudioControls = false },
        )
    }

    if (showSignalPath) {
        SignalPathDialog(
            snapshot = signalSnapshot,
            onDismiss = { showSignalPath = false },
        )
    }

    if (showDualDeck) {
        DualDeckMixSheet(
            state = liveDualDeckState,
            onStateChange = { },
            onToggleDeckAPlay = onPlayPause,
            onToggleDeckBPlay = onToggleDualDeckBPlay,
            availableTracks = availableTracks,
            onlineTracks = onlineTracks,
            onSelectDeckBTrack = onLoadDualDeckBTrack,
            onSelectDeckBOnlineTrack = onLoadDualDeckBOnlineTrack,
            onSeekDeckA = { frac -> onSeekTo((frac * durationMs).toLong()) },
            onSeekDeckB = onSeekDualDeckB,
            onDeckAVolumeChange = { v -> onSetDualDeckVolumes(v, dualDeckRuntimeState.deckBVolume) },
            onDeckBVolumeChange = { v -> onSetDualDeckVolumes(dualDeckRuntimeState.deckAVolume, v) },
            onCrossfaderChange = onSetDualDeckCrossfader,
            onStopDeckB = onStopDualDeckB,
            onDismiss = { showDualDeck = false },
        )
    }

    if (showFeaturesHub) {
        UnifiedFeaturesHubDialog(
            onOpenDualDeck = { showFeaturesHub = false; showDualDeck = true },
            onOpenEqualizerAnd8D = { showFeaturesHub = false; showAudioControls = true },
            onOpenSignalPath = { showFeaturesHub = false; showSignalPath = true },
            onOpenLyricsEditorAndShare = { showFeaturesHub = false; showLyricsEditor = true },
            onOpenCustomization = { showFeaturesHub = false; showCustomizationSheet = true },
            activeExperienceTitle = selectedExperience.title,
            eightDActive = audioDspState.eightDEnabled,
            deckBPlaying = dualDeckRuntimeState.deckBPlaying,
            onDismiss = { showFeaturesHub = false },
        )
    }

    if (showCustomizationSheet) {
        val customState = UnifiedCustomizationState(
            activeExperienceId = selectedExperience.name,
            playerShape = UnifiedPlayerShape.entries.firstOrNull { it.id == uiPrefs.playerSurfaceMode.name }
                ?: UnifiedPlayerShape.STANDARD,
            seekbarStyle = SeekbarStyle.entries.firstOrNull { it.name.equals(uiPrefs.seekbarStyle, ignoreCase = true) }
                ?: SeekbarStyle.WavyRolling,
            lyricsStyle = UnifiedLyricsStyle.entries.firstOrNull { it.id == uiPrefs.lyricsStyle.name }
                ?: UnifiedLyricsStyle.FLOW,
            lyricsFontScale = uiPrefs.lyricsFontScale,
            backdropShader = resolvedBackdropStyle,
            appearanceMode = themeSettings.appearance,
            dynamicAlbumArtColors = themeSettings.style == ThemeStyle.DYNAMIC_ART,
            accentColorArgb = themeSettings.accentArgb,
            cornerStyle = themeSettings.cornerStyle,
        )
        UnifiedCustomizationSheet(
            state = customState,
            onStateChange = { updated ->
                val nextSurface = PlayerSurfaceMode.entries.firstOrNull { it.name == updated.playerShape.id }
                    ?: PlayerSurfaceMode.STANDARD
                val nextLyrics = LastWaveLyricsStyle.entries.firstOrNull { it.name == updated.lyricsStyle.id }
                    ?: LastWaveLyricsStyle.FLOW
                onUpdateUiPrefs { prefs ->
                    prefs.withUnifiedSurface(nextSurface)
                        .withUnifiedSeekbar(updated.seekbarStyle.name)
                        .withUnifiedLyrics(nextLyrics)
                        .withUnifiedBackdrop(updated.backdropShader.name)
                        .copy(lyricsFontScale = updated.lyricsFontScale)
                }
                if (updated.backdropShader != resolvedBackdropStyle) {
                    onChangeShaderStyle(updated.backdropShader)
                }
                onUpdateTheme(
                    themeSettings.copy(
                        appearance = updated.appearanceMode,
                        style = if (updated.dynamicAlbumArtColors) ThemeStyle.DYNAMIC_ART else ThemeStyle.GLASS,
                        accentArgb = updated.accentColorArgb,
                        cornerStyle = updated.cornerStyle,
                    ),
                )
            },
            onApplyExperienceRestart = { expId ->
                showCustomizationSheet = false
                onSwitchExperience(AppExperience.fromId(expId))
            },
            onOpenExperiencePicker = {
                showCustomizationSheet = false
                onOpenExperiencePicker()
            },
            onDismiss = { showCustomizationSheet = false },
        )
    }

    if (showLyricsShare && lyricsState is LyricsUiState.Found) {
        LyricsShareCardDialog(
            trackTitle = track?.title ?: "Untitled",
            artist = track?.artist ?: "Unknown Artist",
            artworkUri = track?.artworkUri,
            lines = lyricsState.lyrics.lines,
            initialSelectedIndex = lyricsState.lyrics.activeIndex(positionMs).coerceAtLeast(0),
            onDismiss = { showLyricsShare = false },
        )
    }

    if (showLyricsEditor) {
        val initialLines = (lyricsState as? LyricsUiState.Found)?.lyrics?.lines ?: emptyList()
        LyricsEditorDialog(
            trackTitle = track?.title ?: "Track Lyrics",
            initialLines = initialLines,
            onSave = { edited ->
                onEditLyricsLines(edited)
                showLyricsEditor = false
            },
            onDismiss = { showLyricsEditor = false },
        )
    }

    if (showLyricsSourceDialog) {
        LyricsSourcePickerDialog(
            candidates = lyricsCandidates,
            isLoading = isSearchingLyricsCandidates,
            onSelectCandidate = { cand ->
                onSelectLyricsCandidate(cand)
                showLyricsSourceDialog = false
            },
            onManualSearch = onSearchLyricsManually,
            onDismiss = { showLyricsSourceDialog = false },
        )
    }

    if (showCommentsDialog) {
        AlertDialog(
            onDismissRequest = { showCommentsDialog = false },
            title = { Text("Track Comments & Notes", fontWeight = FontWeight.Bold) },
            text = {
                if (isLoadingComments) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Loading comments...")
                    }
                } else if (videoComments.isEmpty()) {
                    Text("No online comments found for this track.", style = MaterialTheme.typography.bodySmall)
                } else {
                    LazyColumn(modifier = Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(videoComments, key = { it.id }) { c ->
                            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("${c.author} · ${c.publishedText}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    Text(c.text, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCommentsDialog = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun PaneSwitchPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else Color.White.copy(alpha = 0.85f),
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}

// ── Player Artwork Stage (Swipe L/R skip + Double-Tap Left/Right ±5s + Center Like) ──

@Composable
private fun PlayerArtworkStage(
    track: Track?,
    surfaceMode: PlayerSurfaceMode,
    isPlaying: Boolean,
    progress: Float,
    durationMs: Long,
    positionMs: Long,
    lyricsState: LyricsUiState,
    artworkPalette: ArtworkVisualPalette,
    doubleTapHint: String?,
    onTogglePlay: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit,
    onDoubleTapSeekDelta: (Long) -> Unit,
    onDoubleTapLike: () -> Unit,
) {
    var swipeX by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (surfaceMode == PlayerSurfaceMode.SCROLLABLE) Modifier.fillMaxSize()
                else Modifier.aspectRatio(1f),
            )
            .padding(6.dp)
            .graphicsLayer { translationX = swipeX * 0.35f }
            .pointerInput(track?.uri, surfaceMode) {
                if (surfaceMode == PlayerSurfaceMode.RING || surfaceMode == PlayerSurfaceMode.LIQUID_ARC) return@pointerInput
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (swipeX < -90f) onSwipeNext()
                        else if (swipeX > 90f) onSwipePrevious()
                        swipeX = 0f
                    },
                    onDragCancel = { swipeX = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        swipeX += dragAmount
                    },
                )
            }
            .pointerInput(track?.uri) {
                detectTapGestures(
                    onDoubleTap = { offset ->
                        val third = size.width / 3f
                        when {
                            offset.x < third -> onDoubleTapSeekDelta(-5_000L)
                            offset.x > third * 2f -> onDoubleTapSeekDelta(5_000L)
                            else -> onDoubleTapLike()
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        when (surfaceMode) {
            PlayerSurfaceMode.VINYL -> {
                VinylTurntableSurface(
                    artworkUri = track?.artworkUri,
                    isPlaying = isPlaying,
                    accentColor = MaterialTheme.colorScheme.primary,
                    onTogglePlay = onTogglePlay,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            PlayerSurfaceMode.CASSETTE -> {
                CassetteTapeSurface(
                    artworkUri = track?.artworkUri,
                    progress = progress,
                    isPlaying = isPlaying,
                    accentColor = MaterialTheme.colorScheme.primary,
                    positionLabel = formatDuration((progress * durationMs).toLong()),
                    durationLabel = formatDuration(durationMs),
                    modifier = Modifier.fillMaxSize(),
                )
            }

            PlayerSurfaceMode.RING -> {
                RingProgressSurface(
                    artworkUri = track?.artworkUri,
                    progress = progress,
                    onSeek = onSeekFraction,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            PlayerSurfaceMode.LIQUID_ARC -> {
                RingProgressSurface(
                    artworkUri = track?.artworkUri,
                    progress = progress,
                    onSeek = onSeekFraction,
                    ringStrokeWidth = 9.dp,
                    rainbowColors = listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.secondary,
                        artworkPalette.vibrant,
                        MaterialTheme.colorScheme.tertiary,
                    ),
                    modifier = Modifier.fillMaxSize(),
                )
            }

            PlayerSurfaceMode.SCROLLABLE -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .aspectRatio(1f)
                            .shadow(18.dp, LastWaveShapes.Hero)
                            .clip(LastWaveShapes.Hero)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    ) {
                        TrackArtwork(
                            artworkUri = track?.artworkUri,
                            modifier = Modifier.fillMaxSize(),
                            shape = LastWaveShapes.Hero,
                        )
                    }
                    val previewLines = (lyricsState as? LyricsUiState.Found)?.lyrics?.lines.orEmpty()
                    val activeIdx = (lyricsState as? LyricsUiState.Found)?.lyrics?.activeIndex(positionMs) ?: -1
                    if (previewLines.isNotEmpty()) {
                        Surface(
                            shape = LastWaveShapes.Inner,
                            color = Color.Black.copy(alpha = 0.34f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                val start = (activeIdx - 1).coerceAtLeast(0)
                                val end = (start + 4).coerceAtMost(previewLines.size)
                                previewLines.subList(start, end).forEachIndexed { offset, line ->
                                    val isCurrent = (start + offset) == activeIdx
                                    Text(
                                        text = line.text,
                                        style = if (isCurrent) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isCurrent) FontWeight.Black else FontWeight.Medium,
                                        color = if (isCurrent) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.65f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            PlayerSurfaceMode.STANDARD -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .shadow(22.dp, LastWaveShapes.Hero)
                        .clip(LastWaveShapes.Hero)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                ) {
                    TrackArtwork(
                        artworkUri = track?.artworkUri,
                        modifier = Modifier.fillMaxSize(),
                        shape = LastWaveShapes.Hero,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = doubleTapHint != null,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.72f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val hint = doubleTapHint.orEmpty()
                    val icon = when {
                        hint.startsWith("-") -> Icons.Rounded.FastRewind
                        hint.startsWith("+") -> Icons.Rounded.FastForward
                        else -> Icons.Rounded.Favorite
                    }
                    Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                    Text(hint, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

// ── AppleMusicQualityBadge (tappable -> SignalPathDialog) ───────────────────

@Composable
fun AppleMusicQualityBadge(
    dspState: AudioDspState,
    track: Track?,
    onClick: () -> Unit,
) {
    val label = buildString {
        if (dspState.bitDepth >= 24 && dspState.sampleRateHz >= 96_000) {
            append("Hi-Res Lossless · ${dspState.bitDepth}-bit/${dspState.sampleRateHz / 1000}kHz")
        } else {
            append("Lossless · ${dspState.bitDepth}-bit/${dspState.sampleRateHz / 1000}kHz")
        }
        if (dspState.automixEnabled) append(" · AutoMix")
        else if (dspState.crossfadeSeconds > 0) append(" · ${dspState.crossfadeSeconds}s Fade")
    }
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.14f),
        modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.Sensors, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

// ── ModernLyricsView (DEFAULT / FLOW / HALO, Font Scale, Translate, ±120s Offset, Share, Editor) ──

@Composable
fun ModernLyricsView(
    lyricsState: LyricsUiState,
    positionMs: Long,
    isPlaying: Boolean = true,
    lyricsClock: dev.auralis.studio.lyrics.LyricsClock? = null,
    lyricsStyle: LastWaveLyricsStyle,
    fontScale: Float,
    onStyleChange: (LastWaveLyricsStyle) -> Unit,
    onFontScaleChange: (Float) -> Unit,
    onSeekTo: (Long) -> Unit,
    onRetry: () -> Unit,
    onTranslate: () -> Unit,
    onUpdateOffset: (Long) -> Unit,
    onOpenShareCard: () -> Unit,
    onOpenEditor: () -> Unit,
    onOpenSourcePicker: () -> Unit,
) {
    var showControls by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(LastWaveShapes.Inner)
            .background(Color.Black.copy(alpha = 0.34f))
            .padding(12.dp),
    ) {
        // Lyrics Toolbar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LastWaveLyricsStyle.entries.forEach { st ->
                    FilterChip(
                        selected = lyricsStyle == st,
                        onClick = { onStyleChange(st) },
                        label = { Text(st.name, fontSize = 11.sp) },
                    )
                }
            }
            Row {
                IconButton(onClick = onTranslate, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Translate, contentDescription = "Translate Lyrics", tint = Color.White, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onOpenShareCard, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.FormatQuote, contentDescription = "Share Lyrics Card", tint = Color.White, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onOpenEditor, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit Lyrics", tint = Color.White, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { showControls = !showControls }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Tune, contentDescription = "Lyrics Tuning", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
            }
        }

        AnimatedVisibility(visible = showControls) {
            val offsetMs = (lyricsState as? LyricsUiState.Found)?.lyrics?.offsetMs ?: 0L
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Font Scale (${String.format(java.util.Locale.US, "%.2fx", fontScale)})", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        TextButton(onClick = onOpenSourcePicker, contentPadding = PaddingValues(0.dp)) {
                            Text("Switch Source", fontSize = 11.sp)
                        }
                    }
                    Slider(
                        value = fontScale,
                        onValueChange = onFontScaleChange,
                        valueRange = 0.75f..1.6f,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Sync Offset: ${offsetMs / 1000f}s", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = { onUpdateOffset((offsetMs - 500L).coerceIn(SyncedLyrics.MIN_OFFSET_MS, SyncedLyrics.MAX_OFFSET_MS)) }) { Text("-0.5s") }
                            TextButton(onClick = { onUpdateOffset(0L) }) { Text("0") }
                            TextButton(onClick = { onUpdateOffset((offsetMs + 500L).coerceIn(SyncedLyrics.MIN_OFFSET_MS, SyncedLyrics.MAX_OFFSET_MS)) }) { Text("+0.5s") }
                        }
                    }
                }
            }
        }

        when (lyricsState) {
            LyricsUiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            LyricsUiState.NotFound, LyricsUiState.Offline -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            if (lyricsState == LyricsUiState.Offline) "Offline — cached lyrics unavailable" else "No lyrics found",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onRetry) { Text("Retry") }
                            Button(onClick = onOpenSourcePicker) { Text("Search Manually") }
                        }
                    }
                }
            }
            is LyricsUiState.Error -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(lyricsState.message, color = Color.White, textAlign = TextAlign.Center)
                        Button(onClick = onRetry) { Text("Retry") }
                    }
                }
            }
            is LyricsUiState.Found -> {
                val syncedLyrics = remember(lyricsState.lyrics) {
                    lyricsState.lyrics.withSynthesizedWordTimings()
                }
                val smoothPositionMs = dev.auralis.studio.ui.experience.shared.rememberSmoothLyricsPositionMs(
                    positionMs = positionMs,
                    isSynced = isPlaying && syncedLyrics.synced,
                    lyricsClock = lyricsClock,
                    trackKey = syncedLyrics.source to syncedLyrics.lines.size,
                )
                val activeIdx = syncedLyrics.activeIndex(smoothPositionMs)
                val listState = rememberLazyListState()
                var autoFollow by remember(syncedLyrics.source, syncedLyrics.lines.size) { mutableStateOf(true) }

                LaunchedEffect(listState) {
                    listState.interactionSource.interactions.collect { interaction ->
                        if (interaction is androidx.compose.foundation.interaction.DragInteraction.Start) {
                            autoFollow = false
                        }
                    }
                }

                LaunchedEffect(activeIdx, autoFollow) {
                    if (activeIdx >= 0 && autoFollow && syncedLyrics.synced) {
                        listState.animateScrollToItem((activeIdx - 1).coerceAtLeast(0))
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    itemsIndexed(syncedLyrics.lines) { idx, line ->
                        val isActive = idx == activeIdx || (!syncedLyrics.synced && idx == 0)
                        val distance = if (activeIdx >= 0) kotlin.math.abs(idx - activeIdx) else 1
                        val lineAlpha = when {
                            !syncedLyrics.synced -> 0.92f
                            isActive -> 1.0f
                            distance == 1 -> 0.68f
                            distance == 2 -> 0.48f
                            else -> 0.34f
                        }
                        val scale by animateFloatAsState(
                            targetValue = if (isActive && lyricsStyle != LastWaveLyricsStyle.DEFAULT) 1.05f else 1f,
                            label = "lyricScale",
                        )
                        val baseSize = (20f * fontScale).sp

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .then(
                                    if (isActive && lyricsStyle == LastWaveLyricsStyle.HALO) {
                                        Modifier.background(
                                            Brush.horizontalGradient(
                                                listOf(
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                                                ),
                                            ),
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable {
                                    if (line.timeMs >= 0L) {
                                        onSeekTo(syncedLyrics.seekPositionFor(line))
                                        autoFollow = true
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                },
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (isActive && line.hasWordTiming) {
                                    val styled = dev.auralis.studio.ui.experience.shared.buildKaraokeLineAnnotatedString(
                                        line = line,
                                        activeWordIdx = syncedLyrics.activeWordIndex(idx, smoothPositionMs),
                                        positionMs = smoothPositionMs,
                                        offsetMs = syncedLyrics.offsetMs,
                                        activeColor = MaterialTheme.colorScheme.primary,
                                        passedColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
                                        upcomingColor = Color.White.copy(alpha = 0.48f),
                                    )
                                    Text(
                                        text = styled ?: buildAnnotatedString { append(line.text) },
                                        style = androidx.compose.ui.text.TextStyle(
                                            fontSize = baseSize,
                                            lineHeight = baseSize * 1.32f,
                                            textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                                        ),
                                    )
                                } else {
                                    Text(
                                        text = line.text,
                                        style = androidx.compose.ui.text.TextStyle(
                                            fontSize = baseSize,
                                            lineHeight = baseSize * 1.32f,
                                            fontWeight = if (isActive) FontWeight.Black else FontWeight.SemiBold,
                                            textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                                        ),
                                        color = when {
                                            isActive -> when (lyricsStyle) {
                                                LastWaveLyricsStyle.FLOW,
                                                LastWaveLyricsStyle.SWEPT -> MaterialTheme.colorScheme.primary
                                                else -> Color.White
                                            }
                                            else -> Color.White.copy(alpha = lineAlpha)
                                        },
                                    )
                                }
                                line.translation?.takeIf { it.isNotBlank() }?.let { trans ->
                                    Text(
                                        text = trans,
                                        style = androidx.compose.ui.text.TextStyle(
                                            fontSize = (13f * fontScale).sp,
                                            textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                                        ),
                                        color = MaterialTheme.colorScheme.secondary.copy(alpha = if (isActive) 0.95f else 0.55f),
                                    )
                                }
                            }
                        }
                    }
                }
                if (syncedLyrics.synced && !autoFollow && activeIdx >= 0) {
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

// ── QueuePanel (reorder, remove, clear, autoplay toggle) ─────────────────────

@Composable
fun QueuePanel(
    queue: List<MediaItem>,
    currentIndex: Int,
    autoplayEnabled: Boolean,
    onPlayIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onToggleAutoplay: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(LastWaveShapes.Inner)
            .background(Color.Black.copy(alpha = 0.34f))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Up Next (${queue.size})", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                Text("Tap to jump · arrows to reorder", color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.labelSmall)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Autoplay", color = Color.White, style = MaterialTheme.typography.labelSmall)
                Switch(checked = autoplayEnabled, onCheckedChange = { onToggleAutoplay() })
                IconButton(onClick = onClearQueue) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear Queue", tint = Color.White)
                }
            }
        }

        if (queue.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Queue is empty", color = Color.White.copy(alpha = 0.65f))
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(queue) { idx, item ->
                    val isCurrent = idx == currentIndex
                    Surface(
                        onClick = { onPlayIndex(idx) },
                        shape = LastWaveShapes.TrackRow,
                        color = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TrackArtwork(item.mediaMetadata.artworkUri?.toString(), modifier = Modifier.size(40.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.mediaMetadata.title?.toString() ?: item.mediaId,
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else Color.White,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = item.mediaMetadata.artist?.toString().orEmpty(),
                                    color = Color.White.copy(alpha = 0.68f),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                )
                            }
                            if (idx > 0) {
                                IconButton(onClick = { onMoveItem(idx, idx - 1) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move Up", tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                            if (idx < queue.lastIndex) {
                                IconButton(onClick = { onMoveItem(idx, idx + 1) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move Down", tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                            IconButton(onClick = { onRemoveItem(idx) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsSourcePickerDialog(
    candidates: List<LrclibTrack>,
    isLoading: Boolean,
    onSelectCandidate: (LrclibTrack) -> Unit,
    onManualSearch: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Lyrics Source & Search", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Artist - Title") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(onClick = { if (query.isNotBlank()) onManualSearch(query) }) { Text("Find") }
                }
                if (isLoading) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("Searching LRCLIB...")
                    }
                }
                LazyColumn(modifier = Modifier.height(220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(candidates) { c ->
                        Surface(
                            onClick = { onSelectCandidate(c) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(c.trackName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text("${c.artistName} · ${if (!c.syncedLyrics.isNullOrBlank()) "Synced" else "Plain"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
