package dev.auralis.studio.ui.experience.lastwave

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.auralis.studio.core.model.AppExperience
import dev.auralis.studio.core.model.LastWaveNavMode
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.ui.MainViewModel
import dev.auralis.studio.ui.experience.shared.BackdropShaderStyle
import dev.auralis.studio.ui.experience.shared.ExperiencePickerSheet
import dev.auralis.studio.ui.experience.shared.RewindStoryDeckDialog
import dev.auralis.studio.ui.experience.shared.RewindStorySlide as SharedRewindSlide
import dev.auralis.studio.ui.experience.shared.rememberArtworkVisualPalette
import kotlinx.coroutines.launch

private enum class LastWaveOverlay {
    NONE,
    SEARCH,
    SETTINGS,
}

@Composable
fun LastWaveExperienceRoot(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()

    val selectedExperience by viewModel.selectedExperience.collectAsStateWithLifecycle()
    val uiPrefs by viewModel.experienceUiPrefs.collectAsStateWithLifecycle()
    val themeSettings by viewModel.themeSettings.collectAsStateWithLifecycle()
    val homeLayout by viewModel.homeLayoutSettings.collectAsStateWithLifecycle()
    val appDisplayName by viewModel.appDisplayName.collectAsStateWithLifecycle()

    val tracks by viewModel.tracks.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val historyUris by viewModel.historyUris.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val currentTrack by viewModel.currentPlayingTrack.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val audioDspState by viewModel.audioDspState.collectAsStateWithLifecycle()
    val signalStages by viewModel.audioSignalPath.collectAsStateWithLifecycle()
    val sleepTimerRemainingMs by viewModel.sleepTimerRemainingMs.collectAsStateWithLifecycle()

    val listeningStats by viewModel.listeningStats.collectAsStateWithLifecycle()
    val rewindSlides by viewModel.rewindSlides.collectAsStateWithLifecycle()
    val smartPresets by viewModel.smartPlaylistPresets.collectAsStateWithLifecycle()
    val offlineRecommendations by viewModel.offlineRecommendations.collectAsStateWithLifecycle()
    val onlineRecommendations by viewModel.onlineRecommendations.collectAsStateWithLifecycle()
    val autoplayEnabled by viewModel.autoplayEnabled.collectAsStateWithLifecycle()

    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val onlineResults by viewModel.onlineResults.collectAsStateWithLifecycle()
    val isSearchingOnline by viewModel.isSearchingOnline.collectAsStateWithLifecycle()
    val hasMoreOnline by viewModel.hasMoreOnline.collectAsStateWithLifecycle()
    val onlinePlaylists by viewModel.onlinePlaylistResults.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()

    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val downloadQuality by viewModel.downloadQuality.collectAsStateWithLifecycle()
    val downloadFolderLocation by viewModel.downloadFolderLocation.collectAsStateWithLifecycle()
    val musicFolders by viewModel.musicFolders.collectAsStateWithLifecycle()
    val minimumDuration by viewModel.minimumTrackDuration.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()

    val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
    val lyricsCandidates by viewModel.lyricsCandidates.collectAsStateWithLifecycle()
    val isSearchingLyricsCandidates by viewModel.isSearchingLyricsCandidates.collectAsStateWithLifecycle()
    val youtubeLyricsTranslation by viewModel.youtubeLyricsTranslation.collectAsStateWithLifecycle()

    val videoComments by viewModel.videoComments.collectAsStateWithLifecycle()
    val isLoadingComments by viewModel.isLoadingVideoComments.collectAsStateWithLifecycle()
    val sharedUrlResolution by viewModel.sharedUrlResolution.collectAsStateWithLifecycle()
    val isResolvingSharedUrl by viewModel.isResolvingSharedUrl.collectAsStateWithLifecycle()

    // Persistent LastWave UI preferences (accent preset + backdrop shader)
    val lwPrefs = remember { context.getSharedPreferences("lastwave_ui_prefs", Context.MODE_PRIVATE) }
    var accentPreset by remember {
        val savedId = lwPrefs.getString("accent_preset", null)
        val initial = LastWaveAccentPreset.entries.firstOrNull { it.id == savedId }
            ?: if (uiPrefs.lastwaveSignatureTheme) LastWaveAccentPreset.SIGNATURE
            else LastWaveAccentPreset.fromAccentArgb(themeSettings.accentArgb, uiPrefs.lastwaveSignatureTheme)
        mutableStateOf(initial)
    }
    var shaderStyle by remember {
        val savedShader = lwPrefs.getString("player_shader", BackdropShaderStyle.FluidWave.name)
        mutableStateOf(
            BackdropShaderStyle.entries.firstOrNull { it.name == savedShader }
                ?: BackdropShaderStyle.FluidWave,
        )
    }

    val artworkPalette = rememberArtworkVisualPalette(currentTrack?.artworkUri)

    // Permissions check
    fun hasAudioPermissionNow(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    var audioPermissionGranted by remember { mutableStateOf(hasAudioPermissionNow()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val now = hasAudioPermissionNow()
                if (now && !audioPermissionGranted) viewModel.refreshLibrary()
                audioPermissionGranted = now
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        audioPermissionGranted = granted
        if (granted) viewModel.refreshLibrary()
    }

    // Navigation & Overlay states
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { LastWaveTab.entries.size })
    var overlay by rememberSaveable { mutableStateOf(LastWaveOverlay.NONE) }
    var playerVisible by rememberSaveable { mutableStateOf(false) }

    var showQuickActions by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showExperiencePicker by remember { mutableStateOf(false) }
    var showLinkResolver by remember { mutableStateOf(false) }
    var showRewindFromHeader by remember { mutableStateOf(false) }
    var showPortabilitySheet by remember { mutableStateOf(false) }
    var contextMenuTrack by remember { mutableStateOf<Track?>(null) }
    var playlistPickerTrack by remember { mutableStateOf<Track?>(null) }

    BackHandler(enabled = playerVisible || overlay != LastWaveOverlay.NONE || pagerState.currentPage != 0) {
        when {
            playerVisible -> playerVisible = false
            overlay != LastWaveOverlay.NONE -> overlay = LastWaveOverlay.NONE
            pagerState.currentPage != 0 -> scope.launch { pagerState.animateScrollToPage(0) }
        }
    }

    val durationMs = playbackState.durationMs.coerceAtLeast(currentTrack?.durationMs ?: 0L).coerceAtLeast(1L)
    val playbackProgress = (playbackState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)

    LastWaveExpressiveTheme(
        themeSettings = themeSettings,
        isSignatureTheme = uiPrefs.lastwaveSignatureTheme,
        accentPreset = accentPreset,
        artworkPalette = artworkPalette,
    ) {
        val selectedTab = LastWaveTab.entries[pagerState.currentPage.coerceIn(0, LastWaveTab.entries.lastIndex)]
        val isLiked = currentTrack?.uri?.let { it in favorites } == true

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (overlay == LastWaveOverlay.NONE) {
                    ExpressiveHeader(
                        brandTitle = appDisplayName.ifBlank { "LastWave" },
                        subtitle = timeOfDayGreeting(),
                        sleepTimerRemainingMs = sleepTimerRemainingMs,
                        onOpenSearch = { overlay = LastWaveOverlay.SEARCH },
                        onVoiceOrRecognize = { spoken ->
                            if (!spoken.isNullOrBlank()) {
                                viewModel.searchQuery.value = spoken
                                viewModel.searchOnline(spoken)
                                overlay = LastWaveOverlay.SEARCH
                            }
                        },
                        onOpenSleepTimer = { showSleepTimerDialog = true },
                        onOpenQuickActions = { showQuickActions = true },
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    AnimatedContent(
                        targetState = overlay,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                        label = "lastwaveOverlay",
                    ) { activeOverlay ->
                        when (activeOverlay) {
                            LastWaveOverlay.SEARCH -> {
                                LastWaveSearchScreen(
                                    localQuery = searchQuery,
                                    localResults = searchResults,
                                    onlineResults = onlineResults,
                                    onlinePlaylists = onlinePlaylists,
                                    isSearchingOnline = isSearchingOnline,
                                    hasMoreOnline = hasMoreOnline,
                                    recentSearches = recentSearches,
                                    favorites = favorites,
                                    currentTrackUri = currentTrack?.uri,
                                    onQueryChange = { q ->
                                        viewModel.searchQuery.value = q
                                        viewModel.searchOnline(q)
                                        viewModel.searchOnlinePlaylists(q)
                                    },
                                    onCommitSearch = { viewModel.commitSearch(it) },
                                    onRemoveRecent = { viewModel.removeRecentSearch(it) },
                                    onClearRecent = { viewModel.clearRecentSearches() },
                                    onLoadMoreOnline = { viewModel.loadMoreOnlineResults() },
                                    onPlayLocal = { t, q ->
                                        viewModel.playback.play(t, q)
                                        playerVisible = true
                                    },
                                    onPlayOnline = { rec ->
                                        viewModel.playOnlineTrack(rec)
                                        playerVisible = true
                                    },
                                    onDownloadOnline = { viewModel.downloadOnlineTrack(it) },
                                    onPlayOnlinePlaylist = { pl ->
                                        viewModel.playOnlinePlaylist(pl)
                                        playerVisible = true
                                    },
                                    onTrackMore = { contextMenuTrack = it },
                                    onClose = { overlay = LastWaveOverlay.NONE },
                                )
                            }

                            LastWaveOverlay.SETTINGS -> {
                                LastWaveSettingsScreen(
                                    selectedExperience = selectedExperience,
                                    appDisplayName = appDisplayName,
                                    themeSettings = themeSettings,
                                    uiPrefs = uiPrefs,
                                    homeLayout = homeLayout,
                                    accentPreset = accentPreset,
                                    shaderStyle = shaderStyle,
                                    dspState = audioDspState,
                                    musicFolders = musicFolders,
                                    minimumTrackDurationMs = minimumDuration,
                                    downloadQuality = downloadQuality,
                                    downloadFolderLocation = downloadFolderLocation,
                                    youtubeLyricsTranslation = youtubeLyricsTranslation,
                                    onBack = { overlay = LastWaveOverlay.NONE },
                                    onSetDisplayName = { viewModel.setAppDisplayName(it) },
                                    onSwitchExperience = { exp ->
                                        viewModel.switchExperience(exp, activity, restartImmediately = activity != null)
                                    },
                                    onUpdateTheme = { viewModel.updateTheme(it) },
                                    onSelectAccentPreset = { preset ->
                                        accentPreset = preset
                                        lwPrefs.edit().putString("accent_preset", preset.id).apply()
                                    },
                                    onUpdateUiPrefs = { viewModel.updateExperienceUiPrefs(it) },
                                    onUpdateHomeLayout = { viewModel.updateHomeLayout(it) },
                                    onChangeShaderStyle = { st ->
                                        shaderStyle = st
                                        lwPrefs.edit().putString("player_shader", st.name).apply()
                                    },
                                    onUpdateDspState = { next -> viewModel.updateDspState { next } },
                                    onResetAllDsp = { viewModel.resetAllDsp() },
                                    onAddMusicFolder = { viewModel.addMusicFolder(it) },
                                    onRemoveMusicFolder = { viewModel.removeMusicFolder(it) },
                                    onSetMinimumDuration = { viewModel.setMinimumTrackDuration(it) },
                                    onRefreshLibrary = { viewModel.refreshLibrary() },
                                    onSetDownloadQuality = { viewModel.setDownloadQuality(it) },
                                    onResetDownloadLocation = { viewModel.resetDownloadLocation() },
                                    onRepairMetadata = { viewModel.repairPlaceholderMetadata() },
                                    onSetYoutubeLyricsTranslation = { viewModel.setYoutubeLyricsTranslation(it) },
                                    onExportFullBackup = { viewModel.exportFullBackupJson() },
                                    onRestoreBackupJson = { raw -> viewModel.importPlaylist(raw, "Restored Backup", null) },
                                    onOpenPortability = { showPortabilitySheet = true },
                                )
                            }

                            LastWaveOverlay.NONE -> {
                                HorizontalPager(
                                    state = pagerState,
                                    modifier = Modifier.fillMaxSize(),
                                ) { page ->
                                    when (LastWaveTab.entries[page]) {
                                        LastWaveTab.FEED -> {
                                            LastWaveFeedScreen(
                                                tracks = tracks,
                                                favorites = favorites,
                                                historyUris = historyUris,
                                                currentTrack = currentTrack,
                                                isPlaying = playbackState.isPlaying,
                                                autoplayEnabled = autoplayEnabled,
                                                homeLayout = homeLayout,
                                                offlineRecommendations = offlineRecommendations,
                                                onlineRecommendations = onlineRecommendations,
                                                smartPresets = smartPresets,
                                                moodGenreCards = viewModel.moodGenreCards,
                                                listeningStats = listeningStats,
                                                onlineResults = onlineResults,
                                                onlinePlaylists = onlinePlaylists,
                                                isSearchingOnline = isSearchingOnline,
                                                hasAudioPermission = audioPermissionGranted,
                                                onRequestPermission = {
                                                    val perm = if (Build.VERSION.SDK_INT >= 33) {
                                                        Manifest.permission.READ_MEDIA_AUDIO
                                                    } else {
                                                        Manifest.permission.READ_EXTERNAL_STORAGE
                                                    }
                                                    permissionLauncher.launch(perm)
                                                },
                                                onPlayTrack = { t, q ->
                                                    viewModel.playback.play(t, q)
                                                    playerVisible = true
                                                },
                                                onPlayOnlineTrack = { rec ->
                                                    viewModel.playOnlineTrack(rec)
                                                    playerVisible = true
                                                },
                                                onDownloadOnlineTrack = { viewModel.downloadOnlineTrack(it) },
                                                onPlayOnlinePlaylist = { pl ->
                                                    viewModel.playOnlinePlaylist(pl)
                                                    playerVisible = true
                                                },
                                                onPlaySmartPreset = { preset, shuffle ->
                                                    viewModel.generateAndPlaySmartPlaylist(preset, shuffle)
                                                    playerVisible = true
                                                },
                                                onShuffleAll = { list ->
                                                    viewModel.shuffleAll(list)
                                                    playerVisible = true
                                                },
                                                onToggleAutoplay = { viewModel.toggleAutoplay() },
                                                onSearchOnline = { viewModel.searchOnline(it) },
                                                onSearchPlaylists = { viewModel.searchOnlinePlaylists(it) },
                                                onTrackMore = { contextMenuTrack = it },
                                                onOpenSearch = { overlay = LastWaveOverlay.SEARCH },
                                            )
                                        }

                                        LastWaveTab.STATS -> {
                                            LastWaveStatsScreen(
                                                stats = listeningStats,
                                                rewindSlides = rewindSlides,
                                                tracks = tracks,
                                                historyUris = historyUris,
                                                favorites = favorites,
                                                currentTrackUri = currentTrack?.uri,
                                                onRefreshStats = { viewModel.refreshStatsAndSmartPlaylists() },
                                                onPlayTrack = { t, q ->
                                                    viewModel.playback.play(t, q)
                                                    playerVisible = true
                                                },
                                                onTrackMore = { contextMenuTrack = it },
                                            )
                                        }

                                        LastWaveTab.PLAYLISTS -> {
                                            LastWavePlaylistsScreen(
                                                playlists = playlists,
                                                smartPresets = smartPresets,
                                                tracks = tracks,
                                                favorites = favorites,
                                                downloads = downloads,
                                                downloadQuality = downloadQuality,
                                                downloadFolderLocation = downloadFolderLocation,
                                                musicFolders = musicFolders,
                                                currentTrackUri = currentTrack?.uri,
                                                isScanning = isScanning,
                                                observePlaylistTracks = { id -> viewModel.playlistTrackUris(id) },
                                                onCreatePlaylist = { viewModel.createPlaylist(it) },
                                                onDeletePlaylist = { viewModel.deletePlaylist(it) },
                                                onRemovePlaylistTrack = { id, uri -> viewModel.removePlaylistTrack(id, uri) },
                                                onPlayTracks = { t, q ->
                                                    viewModel.playback.play(t, q)
                                                    playerVisible = true
                                                },
                                                onShuffleAll = { list ->
                                                    viewModel.shuffleAll(list)
                                                    playerVisible = true
                                                },
                                                onGenerateSmartPlaylist = { preset, shuffle ->
                                                    viewModel.generateAndPlaySmartPlaylist(preset, shuffle)
                                                    playerVisible = true
                                                },
                                                onExportPlaylist = { id, fmt -> viewModel.exportPlaylist(id, fmt) },
                                                onImportPlaylist = { raw, name, fmt -> viewModel.importPlaylist(raw, name, fmt) },
                                                onAddMusicFolder = { viewModel.addMusicFolder(it) },
                                                onRemoveMusicFolder = { viewModel.removeMusicFolder(it) },
                                                onRefreshLibrary = { viewModel.refreshLibrary() },
                                                onSetDownloadQuality = { viewModel.setDownloadQuality(it) },
                                                onCancelDownload = { viewModel.cancelDownload(it) },
                                                onDeleteDownloadedTrack = { viewModel.deleteDownloadedTrack(it) },
                                                onRepairMetadata = { viewModel.repairPlaceholderMetadata() },
                                                onTrackMore = { contextMenuTrack = it },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Navigation + MiniPlayer (when on main pager)
            if (overlay == LastWaveOverlay.NONE && !playerVisible) {
                val showFloatingOrb = uiPrefs.lastwaveFloatingOrb && currentTrack != null && uiPrefs.lastwaveNavMode != LastWaveNavMode.FLOATING_DOCK
                if (showFloatingOrb && currentTrack != null) {
                    DraggableNowPlayingButton(
                        track = currentTrack!!,
                        isPlaying = playbackState.isPlaying,
                        progress = playbackProgress,
                        onClick = { playerVisible = true },
                        onTogglePlay = { viewModel.playback.playPause() },
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .navigationBarsPadding()
                            .padding(bottom = 160.dp),
                    )
                }

                LiquidNavigationBar(
                    selectedTab = selectedTab,
                    navMode = uiPrefs.lastwaveNavMode,
                    onSelectTab = { tab ->
                        scope.launch { pagerState.animateScrollToPage(tab.ordinal) }
                    },
                    currentTrack = currentTrack,
                    isPlaying = playbackState.isPlaying,
                    progress = playbackProgress,
                    isLiked = isLiked,
                    onTogglePlay = { viewModel.playback.playPause() },
                    onNext = { viewModel.skipNext() },
                    onPrevious = { viewModel.skipPrevious() },
                    onToggleLike = { currentTrack?.uri?.let { viewModel.toggleFavorite(it) } },
                    onOpenPlayer = { playerVisible = true },
                    showMiniPlayer = currentTrack != null,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding(),
                )
            }

            // Full Player Host Overlay
            AnimatedVisibility(
                visible = playerVisible,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                LastWavePlayerHost(
                    track = currentTrack,
                    playbackState = playbackState,
                    artworkPalette = artworkPalette,
                    isLiked = isLiked,
                    uiPrefs = uiPrefs,
                    shaderStyle = shaderStyle,
                    audioDspState = audioDspState,
                    signalStages = signalStages,
                    lyricsState = lyricsState,
                    lyricsCandidates = lyricsCandidates,
                    isSearchingLyricsCandidates = isSearchingLyricsCandidates,
                    sleepTimerRemainingMs = sleepTimerRemainingMs,
                    autoplayEnabled = autoplayEnabled,
                    videoComments = videoComments,
                    isLoadingComments = isLoadingComments,
                    onCollapse = { playerVisible = false },
                    onPlayPause = { viewModel.playback.playPause() },
                    onNext = { viewModel.skipNext() },
                    onPrevious = { viewModel.skipPrevious() },
                    onSeekTo = { viewModel.seekTo(it) },
                    onToggleLike = { currentTrack?.uri?.let { viewModel.toggleFavorite(it) } },
                    onToggleShuffle = { viewModel.playback.toggleShuffle() },
                    onCycleRepeat = { viewModel.playback.cycleRepeat() },
                    onUpdateUiPrefs = { viewModel.updateExperienceUiPrefs(it) },
                    onChangeShaderStyle = { st ->
                        shaderStyle = st
                        lwPrefs.edit().putString("player_shader", st.name).apply()
                    },
                    onUpdateDspState = { next -> viewModel.updateDspState { next } },
                    onStartSleepTimer = { viewModel.startSleepTimer(it) },
                    onEndOfTrackSleepTimer = { viewModel.startSleepTimerEndOfTrack() },
                    onCancelSleepTimer = { viewModel.cancelSleepTimer() },
                    onOpenSleepTimerDialog = { showSleepTimerDialog = true },
                    onRetryLyrics = { viewModel.retryLyrics() },
                    onRequestLyricsTranslation = { viewModel.requestLyricsTranslation() },
                    onUpdateLyricsOffset = { viewModel.updateLyricsOffset(it) },
                    onLoadLyricsCandidates = { viewModel.loadLyricsCandidates() },
                    onSelectLyricsCandidate = { viewModel.selectLyricsCandidate(it) },
                    onSearchLyricsManually = { viewModel.searchLyricsManually(it) },
                    onEditLyricsLines = { lines -> viewModel.editLyricsLines(lines) },
                    onPlayQueueIndex = { viewModel.playback.playQueueIndex(it) },
                    onMoveQueueItem = { from, to -> viewModel.moveQueueItem(from, to) },
                    onRemoveQueueItem = { viewModel.playback.removeQueueItem(it) },
                    onClearQueue = { viewModel.playback.clearQueue() },
                    onToggleAutoplay = { viewModel.toggleAutoplay() },
                    onFetchComments = { viewModel.fetchVideoComments() },
                    onAddToPlaylist = { playlistPickerTrack = it },
                )
            }
        }

        // Modals & Sheets
        if (showQuickActions) {
            LastWaveQuickActionsSheet(
                sleepTimerRemainingMs = sleepTimerRemainingMs,
                onOpenSettings = { overlay = LastWaveOverlay.SETTINGS },
                onOpenStats = {
                    overlay = LastWaveOverlay.NONE
                    scope.launch { pagerState.animateScrollToPage(LastWaveTab.STATS.ordinal) }
                },
                onOpenRewind = { showRewindFromHeader = true },
                onOpenSleepTimer = { showSleepTimerDialog = true },
                onOpenExperiencePicker = { showExperiencePicker = true },
                onOpenLinkResolver = { showLinkResolver = true },
                onDismiss = { showQuickActions = false },
            )
        }

        if (showSleepTimerDialog) {
            SleepTimerDialog(
                remainingMs = sleepTimerRemainingMs,
                onStartMinutes = { viewModel.startSleepTimer(it) },
                onEndOfTrack = { viewModel.startSleepTimerEndOfTrack() },
                onCancel = { viewModel.cancelSleepTimer() },
                onDismiss = { showSleepTimerDialog = false },
            )
        }

        if (showExperiencePicker) {
            ExperiencePickerSheet(
                currentExperienceId = selectedExperience.name,
                onApplyAndRestart = { selectedId ->
                    showExperiencePicker = false
                    viewModel.switchExperience(
                        AppExperience.fromId(selectedId),
                        activity,
                        restartImmediately = activity != null,
                    )
                },
                onDismiss = { showExperiencePicker = false },
            )
        }

        if (showLinkResolver) {
            SharedUrlResolverDialog(
                resolution = sharedUrlResolution,
                isResolving = isResolvingSharedUrl,
                onResolve = { url, autoPlay ->
                    viewModel.resolveSharedUrl(url, autoPlay)
                    if (autoPlay) playerVisible = true
                },
                onDismiss = { showLinkResolver = false },
            )
        }

        if (showRewindFromHeader) {
            val slides = remember(rewindSlides) {
                if (rewindSlides.isNotEmpty()) {
                    rewindSlides.map { s ->
                        SharedRewindSlide(
                            eyebrow = s.kind.name.replace('_', ' '),
                            headline = s.headline,
                            metricValue = s.primaryMetric,
                            caption = s.secondaryText,
                            gradientStart = parseHexColor(s.accentHex, Color(0xFF063E45)),
                            gradientEnd = parseHexColor(s.backgroundHex, Color(0xFF01181B)),
                        )
                    }
                } else {
                    SharedRewindSlide.sampleFromStats(dev.auralis.studio.ui.experience.shared.ListeningStatsSummary())
                }
            }
            RewindStoryDeckDialog(
                slides = slides,
                onDismiss = { showRewindFromHeader = false },
                onShareSummary = { s ->
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "LastWave Rewind · ${s.headline}: ${s.metricValue}")
                    }
                    context.startActivity(Intent.createChooser(intent, "Share Rewind"))
                },
            )
        }

        if (showPortabilitySheet) {
            PlaylistPortabilitySheet(
                playlists = playlists,
                onExportPlaylist = { id, fmt -> viewModel.exportPlaylist(id, fmt) },
                onImportPlaylist = { raw, name, fmt -> viewModel.importPlaylist(raw, name, fmt) },
                onDismiss = { showPortabilitySheet = false },
            )
        }

        contextMenuTrack?.let { t ->
            val isDownloaded = remember(t.uri, downloads) {
                downloads.any { it.trackUri == t.uri }
            }
            TrackContextMenuSheet(
                track = t,
                isLiked = t.uri in favorites,
                onToggleLike = { viewModel.toggleFavorite(t.uri) },
                onPlayNext = {
                    viewModel.playNext(t)
                    Toast.makeText(context, "Playing next", Toast.LENGTH_SHORT).show()
                },
                onAddToQueue = {
                    viewModel.addToQueue(t)
                    Toast.makeText(context, "Added to queue", Toast.LENGTH_SHORT).show()
                },
                onAddToPlaylist = { playlistPickerTrack = t },
                onDeleteDownload = if (isDownloaded) {
                    { viewModel.deleteDownloadedTrack(t) }
                } else null,
                onDismiss = { contextMenuTrack = null },
            )
        }

        playlistPickerTrack?.let { t ->
            PlaylistPickerDialog(
                track = t,
                playlists = playlists,
                onSelectPlaylist = { plId ->
                    viewModel.addToPlaylist(plId, t.uri)
                    Toast.makeText(context, "Added to playlist", Toast.LENGTH_SHORT).show()
                },
                onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                onDismiss = { playlistPickerTrack = null },
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
