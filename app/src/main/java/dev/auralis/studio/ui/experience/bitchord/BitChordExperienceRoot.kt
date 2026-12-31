package dev.auralis.studio.ui.experience.bitchord

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.auralis.studio.core.database.DownloadEntity
import dev.auralis.studio.core.database.DownloadStatus
import dev.auralis.studio.core.database.PlaylistEntity
import dev.auralis.studio.core.model.AppExperience
import dev.auralis.studio.core.model.AudioDspState
import dev.auralis.studio.core.model.LastWaveLyricsStyle
import dev.auralis.studio.core.model.MoodGenreCard
import dev.auralis.studio.core.model.PitchMath
import dev.auralis.studio.core.model.PlayerSurfaceMode
import dev.auralis.studio.core.model.SmartPlaylistPreset
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.online.CanonicalRecording
import dev.auralis.studio.ui.MainViewModel
import dev.auralis.studio.ui.experience.shared.BackdropShaderStyle
import dev.auralis.studio.ui.experience.shared.DjDeckState
import dev.auralis.studio.ui.experience.shared.DualDeckMixSheet
import dev.auralis.studio.ui.experience.shared.DualDeckMixState
import dev.auralis.studio.ui.experience.shared.EqPresetOption
import dev.auralis.studio.ui.experience.shared.EqualizerAndSignalDialog
import dev.auralis.studio.ui.experience.shared.EqualizerControlState
import dev.auralis.studio.ui.experience.shared.EpisodeTranscriptReaderDialog
import dev.auralis.studio.ui.experience.shared.ExperiencePickerSheet
import dev.auralis.studio.ui.experience.shared.PodcastsAndAudiobooksHub
import dev.auralis.studio.ui.experience.shared.SpotifyDiscoverySection
import dev.auralis.studio.ui.experience.shared.RescueDiagnosticsDialog
import dev.auralis.studio.ui.experience.shared.ReverbPresetOption
import dev.auralis.studio.ui.experience.shared.RewindStoryDeckDialog
import dev.auralis.studio.ui.experience.shared.SeekbarStyle
import dev.auralis.studio.ui.experience.shared.SignalPathDialog
import dev.auralis.studio.ui.experience.shared.SignalPathSnapshot
import dev.auralis.studio.ui.experience.shared.SignalVerdict
import dev.auralis.studio.ui.experience.shared.SnakeMiniGameDialog
import dev.auralis.studio.ui.experience.shared.UnifiedCustomizationSheet
import dev.auralis.studio.ui.experience.shared.UnifiedCustomizationState
import dev.auralis.studio.ui.experience.shared.UnifiedFeaturesHubDialog
import dev.auralis.studio.ui.experience.shared.UnifiedLyricsStyle
import dev.auralis.studio.ui.experience.shared.UnifiedPlayerShape
import dev.auralis.studio.ui.experience.shared.rememberArtworkVisualPalette
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private sealed interface BitChordSubView {
    data class TrackGroup(val title: String, val subtitle: String, val tracks: List<Track>) : BitChordSubView
    data class PlaylistDetail(val playlist: PlaylistEntity) : BitChordSubView
    data class MoodDetail(val card: MoodGenreCard) : BitChordSubView
    data object SmartMixes : BitChordSubView
}

@Composable
fun BitChordExperienceRoot(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()

    val themeSettings by viewModel.themeSettings.collectAsStateWithLifecycle()
    val uiPrefs by viewModel.experienceUiPrefs.collectAsStateWithLifecycle()
    val selectedExperience by viewModel.selectedExperience.collectAsStateWithLifecycle()
    val appDisplayName by viewModel.appDisplayName.collectAsStateWithLifecycle()
    val activeAppIconAlias by viewModel.activeAppIconAlias.collectAsStateWithLifecycle()

    val tracks by viewModel.tracks.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val historyUris by viewModel.historyUris.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val downloadQuality by viewModel.downloadQuality.collectAsStateWithLifecycle()
    val minimumDurationMs by viewModel.minimumTrackDuration.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()

    val currentTrack by viewModel.currentPlayingTrack.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val dspState by viewModel.audioDspState.collectAsStateWithLifecycle()
    val signalStages by viewModel.audioSignalPath.collectAsStateWithLifecycle()
    val sleepRemainingMs by viewModel.sleepTimerRemainingMs.collectAsStateWithLifecycle()

    val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
    val lyricsCandidates by viewModel.lyricsCandidates.collectAsStateWithLifecycle()
    val isSearchingLyricsCandidates by viewModel.isSearchingLyricsCandidates.collectAsStateWithLifecycle()

    val offlineRecs by viewModel.offlineRecommendations.collectAsStateWithLifecycle()
    val onlineRecs by viewModel.onlineRecommendations.collectAsStateWithLifecycle()
    val isLoadingRecommendations by viewModel.isLoadingRecommendations.collectAsStateWithLifecycle()
    val smartPlaylists by viewModel.smartPlaylistPresets.collectAsStateWithLifecycle()
    val listeningStats by viewModel.listeningStats.collectAsStateWithLifecycle()
    val rewindSlides by viewModel.rewindSlides.collectAsStateWithLifecycle()
    val onlineUpNextQueue by viewModel.onlineUpNextQueue.collectAsStateWithLifecycle()
    val autoplayEnabled by viewModel.autoplayEnabled.collectAsStateWithLifecycle()

    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val localSearchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val onlineResults by viewModel.onlineResults.collectAsStateWithLifecycle()
    val onlinePlaylists by viewModel.onlinePlaylistResults.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val isSearchingOnline by viewModel.isSearchingOnline.collectAsStateWithLifecycle()
    val isSearchingMore by viewModel.isSearchingOnlineMore.collectAsStateWithLifecycle()
    val hasMoreOnline by viewModel.hasMoreOnline.collectAsStateWithLifecycle()
    val providerFailures by viewModel.onlineProviderFailures.collectAsStateWithLifecycle()

    val sharedUrlResolution by viewModel.sharedUrlResolution.collectAsStateWithLifecycle()
    val isResolvingUrl by viewModel.isResolvingSharedUrl.collectAsStateWithLifecycle()
    val videoComments by viewModel.videoComments.collectAsStateWithLifecycle()
    val isLoadingComments by viewModel.isLoadingVideoComments.collectAsStateWithLifecycle()
    val selectedPodcastCategory by viewModel.selectedPodcastCategory.collectAsStateWithLifecycle()
    val podcastEpisodes by viewModel.podcastEpisodes.collectAsStateWithLifecycle()
    val isLoadingPodcasts by viewModel.isLoadingPodcasts.collectAsStateWithLifecycle()
    val podcastSearchQuery by viewModel.podcastSearchQuery.collectAsStateWithLifecycle()
    val activePodcastEpisode by viewModel.activePodcastEpisode.collectAsStateWithLifecycle()
    val podcastPlaybackMode by viewModel.podcastPlaybackMode.collectAsStateWithLifecycle()
    val activeEpisodeTranscript by viewModel.activeEpisodeTranscript.collectAsStateWithLifecycle()
    val isDownloadingTranscript by viewModel.isDownloadingTranscript.collectAsStateWithLifecycle()
    val autoSavePodcastTranscripts by viewModel.autoSavePodcastTranscripts.collectAsStateWithLifecycle()
    val podcastResumePositions by viewModel.podcastResumePositions.collectAsStateWithLifecycle()
    val discoveryFeed by viewModel.discoveryFeed.collectAsStateWithLifecycle()
    val isLoadingDiscovery by viewModel.isLoadingDiscovery.collectAsStateWithLifecycle()
    var bitChordPodcastMode by rememberSaveable { mutableStateOf(false) }
    var transcriptDialogEpisodeTitle by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(bitChordPodcastMode) {
        if (bitChordPodcastMode && podcastEpisodes.isEmpty()) {
            viewModel.loadPersonalizedPodcasts()
        }
    }
    LaunchedEffect(tracks.size) {
        if (tracks.isNotEmpty() && discoveryFeed.dailyMixes.isEmpty()) {
            viewModel.refreshDiscoveryFeed()
        }
    }

    var selectedTab by rememberSaveable { mutableStateOf(BitChordTab.HOME) }
    var activeSubView by remember { mutableStateOf<BitChordSubView?>(null) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showExperiencePicker by remember { mutableStateOf(false) }
    var showEqualizer by remember { mutableStateOf(false) }
    var showSignalPath by remember { mutableStateOf(false) }
    var showDualDeck by remember { mutableStateOf(false) }
    var showRewindDeck by remember { mutableStateOf(false) }
    var showStatsSheet by remember { mutableStateOf(false) }
    var showDownloadsSheet by remember { mutableStateOf(false) }
    var portabilityPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var showPortabilityDialog by remember { mutableStateOf(false) }
    var showDiagnosticsDialog by remember { mutableStateOf(false) }
    var showSnakeGame by remember { mutableStateOf(false) }
    var showCustomization by remember { mutableStateOf(false) }
    var showFeaturesHub by remember { mutableStateOf(false) }
    var playlistTargetTrack by remember { mutableStateOf<Track?>(null) }
    var diagnosticsBackupJson by remember { mutableStateOf("") }

    val runtimeDualDeck by viewModel.dualDeckState.collectAsStateWithLifecycle()
    val dualDeckMixState = remember(runtimeDualDeck, dspState.automixEnabled) {
        val deckADur = runtimeDualDeck.deckADurationMs.coerceAtLeast(1L)
        val deckBDur = runtimeDualDeck.deckBDurationMs.coerceAtLeast(1L)
        DualDeckMixState(
            deckA = DjDeckState(
                label = "DECK A",
                title = runtimeDualDeck.deckATitle.ifBlank { "No Track Loaded" },
                artist = runtimeDualDeck.deckAArtist,
                artworkUri = runtimeDualDeck.deckAArtworkUri,
                progress = (runtimeDualDeck.deckAPositionMs.toFloat() / deckADur.toFloat()).coerceIn(0f, 1f),
                isPlaying = runtimeDualDeck.deckAPlaying,
                volume = runtimeDualDeck.deckAVolume,
                positionMs = runtimeDualDeck.deckAPositionMs,
                durationMs = runtimeDualDeck.deckADurationMs,
            ),
            deckB = DjDeckState(
                label = "DECK B",
                title = runtimeDualDeck.deckBTitle.ifBlank { "Tap to Load Deck B" },
                artist = runtimeDualDeck.deckBArtist,
                artworkUri = runtimeDualDeck.deckBArtworkUri,
                progress = (runtimeDualDeck.deckBPositionMs.toFloat() / deckBDur.toFloat()).coerceIn(0f, 1f),
                isPlaying = runtimeDualDeck.deckBPlaying,
                volume = runtimeDualDeck.deckBVolume,
                positionMs = runtimeDualDeck.deckBPositionMs,
                durationMs = runtimeDualDeck.deckBDurationMs,
            ),
            crossfader = runtimeDualDeck.crossfader,
            syncLocked = dspState.automixEnabled,
            deckBLoading = runtimeDualDeck.deckBLoading,
            deckBError = runtimeDualDeck.deckBError,
            deckAVolume = runtimeDualDeck.deckAVolume,
            deckBVolume = runtimeDualDeck.deckBVolume,
        )
    }

    val homeListState = rememberLazyListState()
    val exploreListState = rememberLazyListState()
    val libraryListState = rememberLazyListState()
    val searchListState = rememberLazyListState()

    val isTopBarCollapsed by remember(selectedTab, activeSubView) {
        derivedStateOf {
            if (activeSubView != null) false
            else when (selectedTab) {
                BitChordTab.HOME -> homeListState.firstVisibleItemIndex > 0 || homeListState.firstVisibleItemScrollOffset > 40
                BitChordTab.EXPLORE -> exploreListState.firstVisibleItemIndex > 0 || exploreListState.firstVisibleItemScrollOffset > 40
                BitChordTab.LIBRARY -> libraryListState.firstVisibleItemIndex > 0 || libraryListState.firstVisibleItemScrollOffset > 40
                BitChordTab.SEARCH -> searchListState.firstVisibleItemIndex > 0 || searchListState.firstVisibleItemScrollOffset > 40
            }
        }
    }

    val downloadedUris = remember(downloads) {
        downloads.filter { it.status == DownloadStatus.COMPLETED.name && it.trackUri.isNotBlank() }
            .map { it.trackUri }
            .toSet()
    }
    val activeDownloads = remember(downloads) {
        downloads.filter { it.status == DownloadStatus.DOWNLOADING.name || it.status == DownloadStatus.QUEUED.name }
    }
    val activeDownloadProgress = remember(activeDownloads) {
        if (activeDownloads.isEmpty()) null
        else {
            val total = activeDownloads.sumOf { it.bytesTotal.coerceAtLeast(1L) }.toFloat()
            val done = activeDownloads.sumOf { it.bytesDownloaded.coerceAtLeast(0L) }.toFloat()
            (done / total).coerceIn(0.05f, 1f)
        }
    }

    val activeArtworkPalette = rememberArtworkVisualPalette(currentTrack?.artworkUri)

    BackHandler(
        enabled = showNowPlaying || showSettings || activeSubView != null,
    ) {
        when {
            showNowPlaying -> showNowPlaying = false
            showSettings -> showSettings = false
            activeSubView != null -> activeSubView = null
        }
    }

    BitChordTheme(
        appearanceMode = themeSettings.appearance,
        dynamicColorsEnabled = themeSettings.backgroundArtwork,
        dynamicPalette = if (currentTrack != null) activeArtworkPalette else null,
        customAccentArgb = themeSettings.accentArgb,
    ) {
        val colors = LocalBitChordColors.current
        val bottomContentPadding = if (currentTrack != null) 168.dp else 104.dp

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(colors.background),
        ) {
            val subView = activeSubView
            if (subView != null) {
                BitChordSubViewContent(
                    subView = subView,
                    viewModel = viewModel,
                    tracks = tracks,
                    favorites = favorites,
                    downloadedUris = downloadedUris,
                    smartPlaylists = smartPlaylists,
                    onlineResults = onlineResults,
                    isSearchingOnline = isSearchingOnline,
                    activeTrackUri = currentTrack?.uri,
                    isPlaying = playbackState.isPlaying,
                    bottomPadding = bottomContentPadding,
                    onAddToPlaylist = { playlistTargetTrack = it },
                )
            } else {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                    label = "bitchord_tab_content",
                ) { tab ->
                    when (tab) {
                        BitChordTab.HOME -> {
                            BitChordHomeScreen(
                                brandName = appDisplayName.ifBlank { selectedExperience.brandLogoText },
                                tracks = tracks,
                                favorites = favorites,
                                historyUris = historyUris,
                                smartPlaylists = smartPlaylists,
                                moodCards = viewModel.moodGenreCards,
                                offlineRecommendations = offlineRecs,
                                onlineRecommendations = onlineRecs,
                                isLoadingRecommendations = isLoadingRecommendations,
                                activeTrackUri = currentTrack?.uri,
                                isPlaying = playbackState.isPlaying,
                                downloadedCount = downloadedUris.size,
                                listState = homeListState,
                                bottomPadding = bottomContentPadding,
                                onPlayTrack = { track, queue -> viewModel.playback.play(track, queue) },
                                onPlayOnlineTrack = { rec -> viewModel.playOnlineTrack(rec) },
                                onRefreshOnlineRecommendations = { viewModel.refreshOnlineRecommendations() },
                                onPlaySmartPlaylist = { preset -> viewModel.generateAndPlaySmartPlaylist(preset) },
                                onQuickMix = {
                                    val pool = offlineRecs.ifEmpty { tracks }
                                    if (pool.isNotEmpty()) viewModel.shuffleAll(pool)
                                },
                                onOpenMood = { card ->
                                    viewModel.searchOnline(card.query)
                                    activeSubView = BitChordSubView.MoodDetail(card)
                                },
                                onOpenServiceShortcut = { shortcut ->
                                    activeSubView = when (shortcut) {
                                        BitChordHomeShortcut.DOWNLOADS -> {
                                            val dlTracks = tracks.filter { it.uri in downloadedUris }
                                            BitChordSubView.TrackGroup("Downloads", "${dlTracks.size} saved offline", dlTracks)
                                        }
                                        BitChordHomeShortcut.LOCAL_ALL -> {
                                            BitChordSubView.TrackGroup("Local Library", "${tracks.size} tracks", tracks)
                                        }
                                        BitChordHomeShortcut.FAVORITES -> {
                                            val favTracks = tracks.filter { it.uri in favorites }
                                            BitChordSubView.TrackGroup("Favorites", "${favTracks.size} liked tracks", favTracks)
                                        }
                                        BitChordHomeShortcut.SMART_MIXES -> BitChordSubView.SmartMixes
                                    }
                                },
                                onOpenAlbum = { album, groupTracks ->
                                    activeSubView = BitChordSubView.TrackGroup(album, "${groupTracks.size} album tracks", groupTracks)
                                },
                                onOpenArtist = { artist, groupTracks ->
                                    activeSubView = BitChordSubView.TrackGroup(artist, "${groupTracks.size} artist tracks", groupTracks)
                                },
                                onToggleFavorite = { uri -> viewModel.toggleFavorite(uri) },
                                onOpenReplay = { showRewindDeck = true },
                                isPodcastMode = bitChordPodcastMode,
                                onSelectPodcastMode = { bitChordPodcastMode = it },
                                podcastContent = {
                                    val bcColors = LocalBitChordColors.current
                                    PodcastsAndAudiobooksHub(
                                        selectedCategory = selectedPodcastCategory,
                                        episodes = podcastEpisodes,
                                        isLoading = isLoadingPodcasts,
                                        searchQuery = podcastSearchQuery,
                                        activeEpisode = activePodcastEpisode,
                                        playbackMode = podcastPlaybackMode,
                                        activeTranscript = activeEpisodeTranscript,
                                        isDownloadingTranscript = isDownloadingTranscript,
                                        autoSaveTranscripts = autoSavePodcastTranscripts,
                                        resumePositions = podcastResumePositions,
                                        onSelectCategory = viewModel::selectPodcastCategory,
                                        onSearch = { q -> viewModel.searchPodcasts(q) },
                                        onLoadPersonalized = viewModel::loadPersonalizedPodcasts,
                                        onSetPlaybackMode = viewModel::setPodcastPlaybackMode,
                                        onSetAutoSaveTranscripts = viewModel::setAutoSavePodcastTranscripts,
                                        onPlayEpisode = { ep -> viewModel.playPodcastEpisode(ep) },
                                        onDownloadEpisode = viewModel::downloadPodcastEpisode,
                                        onDownloadTranscriptAndTranslation = { ep ->
                                            viewModel.downloadEpisodeTranscriptAndTranslation(ep, translateToLang = "ar")
                                        },
                                        onOpenTranscriptReader = { ep ->
                                            viewModel.loadEpisodeTranscript(ep.id)
                                            transcriptDialogEpisodeTitle = ep.title
                                        },
                                        accentColor = bcColors.accentRed,
                                        cardColor = bcColors.surfaceVariant,
                                        textColor = bcColors.onBackground,
                                        secondaryTextColor = bcColors.onSurfaceVariant,
                                    )
                                },
                                discoveryContent = {
                                    val bcColors = LocalBitChordColors.current
                                    SpotifyDiscoverySection(
                                        feed = discoveryFeed,
                                        isLoading = isLoadingDiscovery,
                                        onRefresh = { viewModel.refreshDiscoveryFeed() },
                                        onPlayMix = { mix, idx -> viewModel.playDiscoveryMix(mix, startIndex = idx) },
                                        onSaveMixAsPlaylist = { mix -> viewModel.saveMixAsPlaylist(mix) },
                                        onStartSmartRadio = { viewModel.startSmartRadio(seedTrack = currentTrack) },
                                        onPlayNextLocal = viewModel::playNext,
                                        onPlayNextOnline = viewModel::playNext,
                                        onHideItem = viewModel::hideDiscoveryItem,
                                        onHideArtist = viewModel::hideDiscoveryArtist,
                                        onDownloadMix = viewModel::downloadDiscoveryMix,
                                        hiddenCount = viewModel.hiddenDiscoveryCount.collectAsStateWithLifecycle().value,
                                        onClearHidden = viewModel::clearHiddenDiscovery,
                                        accentColor = bcColors.accentRed,
                                        cardColor = bcColors.surfaceVariant,
                                        textColor = bcColors.onBackground,
                                        secondaryTextColor = bcColors.onSurfaceVariant,
                                    )
                                },
                            )
                        }

                        BitChordTab.EXPLORE -> {
                            BitChordExploreScreen(
                                moodCards = viewModel.moodGenreCards,
                                smartPlaylists = smartPlaylists,
                                tracks = tracks,
                                onlineRecommendations = onlineRecs,
                                isLoadingRecommendations = isLoadingRecommendations,
                                statsSummary = listeningStats,
                                listState = exploreListState,
                                bottomPadding = bottomContentPadding,
                                onSelectMoodCard = { card ->
                                    viewModel.searchOnline(card.query)
                                    activeSubView = BitChordSubView.MoodDetail(card)
                                },
                                onPlaySmartPlaylist = { preset -> viewModel.generateAndPlaySmartPlaylist(preset) },
                                onPlayTrack = { track, queue -> viewModel.playback.play(track, queue) },
                                onPlayOnlineTrack = { rec -> viewModel.playOnlineTrack(rec) },
                                onRefreshOnlineRecommendations = { viewModel.refreshOnlineRecommendations() },
                            )
                        }

                        BitChordTab.LIBRARY -> {
                            BitChordLibraryScreen(
                                tracks = tracks,
                                favorites = favorites,
                                historyUris = historyUris,
                                playlists = playlists,
                                downloads = downloads,
                                smartPlaylists = smartPlaylists,
                                statsSummary = listeningStats,
                                activeTrackUri = currentTrack?.uri,
                                isPlaying = playbackState.isPlaying,
                                listState = libraryListState,
                                bottomPadding = bottomContentPadding,
                                onOpenRewindStories = { showRewindDeck = true },
                                onOpenStatsSheet = { showStatsSheet = true },
                                onOpenQuickCollection = { quick ->
                                    val byUri = tracks.associateBy { it.uri }
                                    activeSubView = when (quick) {
                                        BitChordQuickCollection.FAVORITES -> {
                                            val list = tracks.filter { it.uri in favorites }
                                            BitChordSubView.TrackGroup("Favorites", "${list.size} liked songs", list)
                                        }
                                        BitChordQuickCollection.DOWNLOADS -> {
                                            val list = tracks.filter { it.uri in downloadedUris }
                                            BitChordSubView.TrackGroup("Downloads", "${list.size} offline songs", list)
                                        }
                                        BitChordQuickCollection.HISTORY -> {
                                            val list = historyUris.mapNotNull { byUri[it] }.distinctBy { it.uri }
                                            BitChordSubView.TrackGroup("Listening History", "${list.size} recent songs", list)
                                        }
                                        BitChordQuickCollection.SMART_PLAYLISTS -> BitChordSubView.SmartMixes
                                    }
                                },
                                onPlayTrack = { track, queue -> viewModel.playback.play(track, queue) },
                                onPlayNext = { viewModel.playNext(it) },
                                onAddToQueue = { viewModel.addToQueue(it) },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onAddToPlaylist = { playlistTargetTrack = it },
                                onDeleteDownload = { viewModel.deleteDownloadedTrack(it) },
                                onOpenTrackGroup = { name, list ->
                                    activeSubView = BitChordSubView.TrackGroup(name, "${list.size} tracks", list)
                                },
                                onOpenPlaylist = { pl ->
                                    activeSubView = BitChordSubView.PlaylistDetail(pl)
                                },
                                onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                                onDeletePlaylist = { pl -> viewModel.deletePlaylist(pl) },
                                onOpenImportExport = { pl ->
                                    portabilityPlaylist = pl
                                    showPortabilityDialog = true
                                },
                            )
                        }

                        BitChordTab.SEARCH -> {
                            BitChordSearchScreen(
                                query = searchQuery,
                                localResults = localSearchResults,
                                onlineResults = onlineResults,
                                onlinePlaylists = onlinePlaylists,
                                recentSearches = recentSearches,
                                moodCards = viewModel.moodGenreCards,
                                isSearchingOnline = isSearchingOnline,
                                isSearchingMore = isSearchingMore,
                                hasMoreOnline = hasMoreOnline,
                                providerFailures = providerFailures,
                                sharedUrlResolution = sharedUrlResolution,
                                isResolvingUrl = isResolvingUrl,
                                activeTrackUri = currentTrack?.uri,
                                isPlaying = playbackState.isPlaying,
                                favorites = favorites,
                                downloadedUris = downloadedUris,
                                listState = searchListState,
                                bottomPadding = bottomContentPadding,
                                onQueryChange = { q ->
                                    viewModel.searchQuery.value = q
                                    viewModel.searchOnline(q)
                                },
                                onSubmitSearch = { q ->
                                    viewModel.commitSearch(q)
                                    viewModel.searchOnline(q)
                                    viewModel.searchOnlinePlaylists(q)
                                },
                                onRetryOnline = { viewModel.retryOnlineSearch() },
                                onLoadMoreOnline = { viewModel.loadMoreOnlineResults() },
                                onRemoveRecentSearch = { viewModel.removeRecentSearch(it) },
                                onClearRecentSearches = { viewModel.clearRecentSearches() },
                                onPlayLocalTrack = { track, queue -> viewModel.playback.play(track, queue) },
                                onPlayNext = { viewModel.playNext(it) },
                                onAddToQueue = { viewModel.addToQueue(it) },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onAddToPlaylist = { playlistTargetTrack = it },
                                onPlayOnlineTrack = { viewModel.playOnlineTrack(it) },
                                onDownloadOnlineTrack = { viewModel.downloadOnlineTrack(it) },
                                onPlayOnlinePlaylist = { viewModel.playOnlinePlaylist(it) },
                                onResolveSharedUrl = { url, autoPlay -> viewModel.resolveSharedUrl(url, autoPlay) },
                            )
                        }
                    }
                }
            }

            // Frosted Top Bar
            val topTitle = when (val sv = activeSubView) {
                is BitChordSubView.TrackGroup -> sv.title
                is BitChordSubView.PlaylistDetail -> sv.playlist.name
                is BitChordSubView.MoodDetail -> sv.card.title
                BitChordSubView.SmartMixes -> "Smart Mixes"
                null -> when (selectedTab) {
                    BitChordTab.HOME -> "Listen Now"
                    BitChordTab.EXPLORE -> "Explore"
                    BitChordTab.LIBRARY -> "Library"
                    BitChordTab.SEARCH -> "Search"
                }
            }
            FrostedTopBar(
                title = topTitle,
                showBack = activeSubView != null,
                onBack = { activeSubView = null },
                isCollapsed = isTopBarCollapsed,
                downloadProgress = activeDownloadProgress,
                activeDownloadCount = activeDownloads.size,
                onOpenDownloads = { showDownloadsSheet = true },
                onOpenReplay = { showRewindDeck = true },
                onOpenSettings = { showSettings = true },
                onOpenExperiencePicker = { showExperiencePicker = true },
                onOpenFeaturesHub = { showFeaturesHub = true },
                topPalette = if (currentTrack != null) activeArtworkPalette else null,
                modifier = Modifier.align(Alignment.TopCenter),
            )

            // Bottom Dock: Stacked Capsule Mini-Player + Floating Pill Bottom Bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val track = currentTrack
                if (track != null) {
                    BitChordMiniPlayer(
                        track = track,
                        isPlaying = playbackState.isPlaying,
                        liquidGlassEnabled = uiPrefs.bitchordLiquidGlass,
                        onTogglePlay = { viewModel.playback.playPause() },
                        onSkipNext = { viewModel.skipNext() },
                        onSkipPrevious = { viewModel.skipPrevious() },
                        onExpand = { showNowPlaying = true },
                    )
                }

                FloatingBottomBar(
                    selectedTab = selectedTab,
                    onSelectTab = { tab ->
                        activeSubView = null
                        selectedTab = tab
                    },
                    liquidGlassEnabled = uiPrefs.bitchordLiquidGlass,
                )
            }

            // Full-Screen Now Playing Sheet
            AnimatedVisibility(
                visible = showNowPlaying && currentTrack != null,
                enter = slideInVertically(initialOffsetY = { it }, animationSpec = tween(320)) + fadeIn(tween(220)),
                exit = slideOutVertically(targetOffsetY = { it }, animationSpec = tween(260)) + fadeOut(tween(180)),
            ) {
                currentTrack?.let { playingTrack ->
                    BitChordNowPlayingSheet(
                        track = playingTrack,
                        playbackState = playbackState,
                        dspState = dspState,
                        lyricsState = lyricsState,
                        lyricsClock = viewModel.lyricsClock,
                        lyricsCandidates = lyricsCandidates,
                        isSearchingCandidates = isSearchingLyricsCandidates,
                        onlineUpNextQueue = onlineUpNextQueue,
                        autoplayEnabled = autoplayEnabled,
                        sleepTimerRemainingMs = sleepRemainingMs,
                        artworkMeshEnabled = uiPrefs.bitchordArtworkMesh,
                        lyricsFontScale = uiPrefs.lyricsFontScale,
                        playerSurfaceMode = uiPrefs.playerSurfaceMode,
                        seekbarStyleName = uiPrefs.seekbarStyle,
                        backdropStyleName = uiPrefs.backdropStyle,
                        lyricsStyle = uiPrefs.lyricsStyle,
                        accentColor = colors.accentRed,
                        isFavorite = playingTrack.uri in favorites,
                        videoComments = videoComments,
                        isLoadingComments = isLoadingComments,
                        onDismiss = { showNowPlaying = false },
                        onPlayPause = { viewModel.playback.playPause() },
                        onSeekTo = { viewModel.seekTo(it) },
                        onSkipNext = { viewModel.skipNext() },
                        onSkipPrevious = { viewModel.skipPrevious() },
                        onToggleFavorite = { viewModel.toggleFavorite(playingTrack.uri) },
                        onToggleShuffle = { viewModel.playback.toggleShuffle() },
                        onCycleRepeat = { viewModel.playback.cycleRepeat() },
                        onToggleAutoplay = { viewModel.toggleAutoplay() },
                        onJumpQueueIndex = { viewModel.playback.playQueueIndex(it) },
                        onMoveQueueItem = { from, to -> viewModel.moveQueueItem(from, to) },
                        onRemoveQueueItem = { viewModel.playback.removeQueueItem(it) },
                        onClearQueue = { viewModel.playback.clearQueue() },
                        onPlayOnlineNext = { viewModel.playOnlineTrack(it) },
                        onAddToPlaylist = { playlistTargetTrack = playingTrack },
                        onOpenEqualizer = { showEqualizer = true },
                        onOpenSignalPath = {
                            viewModel.refreshAudioRoute()
                            showSignalPath = true
                        },
                        onOpenDualDeck = { showDualDeck = true },
                        onOpenCustomization = { showCustomization = true },
                        onStartSleepTimer = { mins -> viewModel.startSleepTimer(mins) },
                        onStartSleepEndOfTrack = { viewModel.startSleepTimerEndOfTrack() },
                        onCancelSleepTimer = { viewModel.cancelSleepTimer() },
                        onRetryLyrics = { viewModel.retryLyrics() },
                        onTranslateLyrics = { viewModel.requestLyricsTranslation() },
                        onUpdateLyricsOffset = { viewModel.updateLyricsOffset(it) },
                        onEditLyrics = { lines -> viewModel.editLyricsLines(lines) },
                        onLoadLyricsCandidates = { viewModel.loadLyricsCandidates() },
                        onSelectLyricsCandidate = { viewModel.selectLyricsCandidate(it) },
                        onSearchLyricsManually = { viewModel.searchLyricsManually(it) },
                        onFetchComments = { viewModel.fetchVideoComments() },
                    )
                }
            }

            // Settings Sheet
            AnimatedVisibility(
                visible = showSettings,
                enter = slideInVertically(initialOffsetY = { it }, animationSpec = tween(280)) + fadeIn(tween(200)),
                exit = slideOutVertically(targetOffsetY = { it }, animationSpec = tween(240)) + fadeOut(tween(180)),
            ) {
                BitChordSettingsSheet(
                    currentExperience = selectedExperience,
                    themeSettings = themeSettings,
                    uiPrefs = uiPrefs,
                    dspState = dspState,
                    appDisplayName = appDisplayName,
                    activeAppIconAlias = activeAppIconAlias,
                    downloadQuality = downloadQuality,
                    minimumTrackDurationMs = minimumDurationMs,
                    isScanning = isScanning,
                    trackCount = tracks.size,
                    onDismiss = { showSettings = false },
                    onOpenExperiencePicker = { showExperiencePicker = true },
                    onUpdateTheme = { viewModel.updateTheme(it) },
                    onUpdateUiPrefs = { viewModel.updateExperienceUiPrefs(it) },
                    onUpdateDisplayName = { viewModel.setAppDisplayName(it) },
                    onUpdateAppIcon = { viewModel.setActiveAppIconAlias(it) },
                    onOpenEqualizer = { showEqualizer = true },
                    onOpenSignalPath = {
                        viewModel.refreshAudioRoute()
                        showSignalPath = true
                    },
                    onOpenDualDeck = { showDualDeck = true },
                    onToggleAutomix = { viewModel.updateDspAutomixEnabled(it) },
                    onToggleSpatial = { viewModel.updateDspSpatialEnabled(it) },
                    onSetDownloadQuality = { viewModel.setDownloadQuality(it) },
                    onSetMinDurationMs = { viewModel.setMinimumTrackDuration(it) },
                    onRefreshLibrary = { viewModel.refreshLibrary() },
                    onOpenImportExport = {
                        portabilityPlaylist = null
                        showPortabilityDialog = true
                    },
                    onExportFullBackup = { viewModel.exportFullBackupJson() },
                    onOpenDiagnostics = {
                        scope.launch {
                            diagnosticsBackupJson = viewModel.exportFullBackupJson()
                            showDiagnosticsDialog = true
                        }
                    },
                    onCheckForUpdates = { viewModel.checkForUpdates(manual = true) },
                    geminiApiKey = viewModel.geminiApiKey.collectAsStateWithLifecycle().value,
                    onSetGeminiApiKey = viewModel::setGeminiApiKey,
                    onRestoreMissingCovers = viewModel::restoreMissingCovers,
                    onExportPersonalBackup = viewModel::exportPersonalBackup,
                    onImportPersonalBackup = viewModel::importPersonalBackup,
                    onOpenSnakeGame = { showSnakeGame = true },
                    onOpenCustomization = { showCustomization = true },
                    onOpenFeaturesHub = { showFeaturesHub = true },
                )
            }
        }

        // ── Shared Dialogs & Sheets ───────────────────────────────────────────

        if (showExperiencePicker) {
            ExperiencePickerSheet(
                currentExperienceId = selectedExperience.id,
                onApplyAndRestart = { selectedId ->
                    val target = AppExperience.fromId(selectedId)
                    showExperiencePicker = false
                    viewModel.switchExperience(
                        experience = target,
                        activity = activity,
                        restartImmediately = activity != null,
                    )
                },
                onDismiss = { showExperiencePicker = false },
            )
        }

        if (showEqualizer) {
            val eqState = remember(dspState, sleepRemainingMs) {
                mapDspStateToEqualizerState(dspState, sleepRemainingMs)
            }
            EqualizerAndSignalDialog(
                state = eqState,
                onStateChange = { updated ->
                    applyEqualizerStateToViewModel(viewModel, eqState, updated)
                },
                onOpenSignalPath = {
                    showEqualizer = false
                    viewModel.refreshAudioRoute()
                    showSignalPath = true
                },
                onOpenDualDeck = {
                    showEqualizer = false
                    showDualDeck = true
                },
                onDismiss = { showEqualizer = false },
            )
        }

        if (showSignalPath) {
            val snapshot = remember(signalStages, dspState, currentTrack) {
                buildSignalPathSnapshot(dspState, currentTrack, signalStages.map { "${it.stageName}: ${it.detail}" })
            }
            SignalPathDialog(
                snapshot = snapshot,
                onDismiss = { showSignalPath = false },
            )
        }

        if (showDualDeck) {
            val deckBOnlineTracks = remember(onlineResults, onlineRecs) {
                (onlineResults + onlineRecs).distinctBy { it.uiKey }
            }
            DualDeckMixSheet(
                state = dualDeckMixState,
                onStateChange = { next ->
                    if (next.syncLocked != dspState.automixEnabled) {
                        viewModel.updateDspAutomixEnabled(next.syncLocked)
                    }
                },
                onToggleDeckAPlay = { viewModel.playback.playPause() },
                onToggleDeckBPlay = { viewModel.toggleDualDeckBPlay() },
                availableTracks = tracks,
                onlineTracks = deckBOnlineTracks,
                onSelectDeckBTrack = { track -> viewModel.loadDualDeckBTrack(track) },
                onSelectDeckBOnlineTrack = { rec -> viewModel.loadDualDeckBTrack(rec) },
                onSeekDeckA = { frac ->
                    val dur = playbackState.durationMs.coerceAtLeast(1L)
                    viewModel.seekTo((frac.coerceIn(0f, 1f) * dur).toLong())
                },
                onSeekDeckB = { frac -> viewModel.seekDualDeckB(frac) },
                onDeckAVolumeChange = { vol -> viewModel.setDualDeckVolumes(vol, runtimeDualDeck.deckBVolume) },
                onDeckBVolumeChange = { vol -> viewModel.setDualDeckVolumes(runtimeDualDeck.deckAVolume, vol) },
                onCrossfaderChange = { cf -> viewModel.setDualDeckCrossfader(cf) },
                onStopDeckB = { viewModel.stopDualDeckB() },
                onDismiss = { showDualDeck = false },
            )
        }

        if (showCustomization) {
            val customState = remember(selectedExperience, uiPrefs, themeSettings) {
                UnifiedCustomizationState(
                    activeExperienceId = selectedExperience.id,
                    playerShape = UnifiedPlayerShape.entries.firstOrNull { it.name == uiPrefs.playerSurfaceMode.name }
                        ?: UnifiedPlayerShape.STANDARD,
                    seekbarStyle = SeekbarStyle.entries.firstOrNull { it.name.equals(uiPrefs.seekbarStyle, ignoreCase = true) }
                        ?: SeekbarStyle.WavyRolling,
                    lyricsStyle = UnifiedLyricsStyle.entries.firstOrNull { it.name == uiPrefs.lyricsStyle.name }
                        ?: UnifiedLyricsStyle.FLOW,
                    lyricsFontScale = uiPrefs.lyricsFontScale,
                    backdropShader = BackdropShaderStyle.entries.firstOrNull { it.name.equals(uiPrefs.backdropStyle, ignoreCase = true) }
                        ?: BackdropShaderStyle.ArtworkMesh,
                    appearanceMode = themeSettings.appearance,
                    dynamicAlbumArtColors = themeSettings.backgroundArtwork,
                    accentColorArgb = themeSettings.accentArgb,
                    cornerStyle = themeSettings.cornerStyle,
                )
            }
            UnifiedCustomizationSheet(
                state = customState,
                onStateChange = { updated ->
                    val surfaceMode = PlayerSurfaceMode.entries.firstOrNull { it.name == updated.playerShape.name }
                        ?: PlayerSurfaceMode.STANDARD
                    val lyricsMode = LastWaveLyricsStyle.entries.firstOrNull { it.name == updated.lyricsStyle.name }
                        ?: LastWaveLyricsStyle.FLOW
                    if (surfaceMode != uiPrefs.playerSurfaceMode) {
                        viewModel.updateUnifiedPlayerSurface(surfaceMode)
                    }
                    if (updated.seekbarStyle.name != uiPrefs.seekbarStyle) {
                        viewModel.updateUnifiedSeekbarStyle(updated.seekbarStyle.name)
                    }
                    if (lyricsMode != uiPrefs.lyricsStyle) {
                        viewModel.updateUnifiedLyricsStyle(lyricsMode)
                    }
                    if (updated.backdropShader.name != uiPrefs.backdropStyle) {
                        viewModel.updateUnifiedBackdropStyle(updated.backdropShader.name)
                    }
                    if (updated.lyricsFontScale != uiPrefs.lyricsFontScale) {
                        viewModel.updateExperienceUiPrefs { it.copy(lyricsFontScale = updated.lyricsFontScale).coerced() }
                    }
                    if (
                        updated.appearanceMode != themeSettings.appearance ||
                        updated.dynamicAlbumArtColors != themeSettings.backgroundArtwork ||
                        updated.accentColorArgb != themeSettings.accentArgb ||
                        updated.cornerStyle != themeSettings.cornerStyle
                    ) {
                        viewModel.updateThemeSettings { prev ->
                            prev.copy(
                                appearance = updated.appearanceMode,
                                backgroundArtwork = updated.dynamicAlbumArtColors,
                                accentArgb = updated.accentColorArgb,
                                cornerStyle = updated.cornerStyle,
                            )
                        }
                    }
                },
                onApplyExperienceRestart = { selectedId ->
                    val target = AppExperience.fromId(selectedId)
                    showCustomization = false
                    viewModel.switchExperience(
                        experience = target,
                        activity = activity,
                        restartImmediately = activity != null,
                    )
                },
                onOpenExperiencePicker = {
                    showCustomization = false
                    showExperiencePicker = true
                },
                onDismiss = { showCustomization = false },
            )
        }

        transcriptDialogEpisodeTitle?.let { epTitle ->
            EpisodeTranscriptReaderDialog(
                episodeTitle = epTitle,
                transcript = activeEpisodeTranscript,
                isDownloading = isDownloadingTranscript,
                onDownloadTranscript = {
                    activePodcastEpisode?.let { ep ->
                        viewModel.downloadEpisodeTranscriptAndTranslation(ep, translateToLang = "ar")
                    }
                },
                onDismiss = { transcriptDialogEpisodeTitle = null },
            )
        }

        if (showFeaturesHub) {
            UnifiedFeaturesHubDialog(
                onOpenDualDeck = {
                    showFeaturesHub = false
                    showDualDeck = true
                },
                onOpenEqualizerAnd8D = {
                    showFeaturesHub = false
                    showEqualizer = true
                },
                onOpenSignalPath = {
                    showFeaturesHub = false
                    viewModel.refreshAudioRoute()
                    showSignalPath = true
                },
                onOpenStatsAndRewind = {
                    showFeaturesHub = false
                    showStatsSheet = true
                },
                onOpenSmartPlaylists = {
                    showFeaturesHub = false
                    activeSubView = BitChordSubView.SmartMixes
                },
                onOpenPlaylistPortability = {
                    showFeaturesHub = false
                    portabilityPlaylist = null
                    showPortabilityDialog = true
                },
                onOpenLyricsEditorAndShare = if (currentTrack != null) {
                    {
                        showFeaturesHub = false
                        showNowPlaying = true
                    }
                } else null,
                onOpenSnakeMiniGame = {
                    showFeaturesHub = false
                    showSnakeGame = true
                },
                onOpenRescueDiagnostics = {
                    showFeaturesHub = false
                    scope.launch {
                        diagnosticsBackupJson = viewModel.exportFullBackupJson()
                        showDiagnosticsDialog = true
                    }
                },
                onOpenCustomization = {
                    showFeaturesHub = false
                    showCustomization = true
                },
                activeExperienceTitle = selectedExperience.title,
                eightDActive = dspState.eightDEnabled,
                deckBPlaying = runtimeDualDeck.deckBPlaying,
                onDismiss = { showFeaturesHub = false },
            )
        }

        if (showRewindDeck) {
            val uiSlides = remember(rewindSlides, listeningStats) {
                mapToUiRewindSlides(rewindSlides, listeningStats)
            }
            RewindStoryDeckDialog(
                slides = uiSlides,
                onDismiss = { showRewindDeck = false },
            )
        }

        if (showStatsSheet) {
            BitChordListeningStatsDialog(
                summary = listeningStats,
                onLaunchStories = { showRewindDeck = true },
                onDismiss = { showStatsSheet = false },
            )
        }

        if (showPortabilityDialog) {
            BitChordPortabilityDialog(
                initialPlaylist = portabilityPlaylist,
                playlists = playlists,
                onExportPlaylist = { id, fmt -> viewModel.exportPlaylist(id, fmt) },
                onImportPlaylist = { raw, name, fmt -> viewModel.importPlaylist(raw, name, fmt) },
                onDismiss = { showPortabilityDialog = false },
            )
        }

        if (showDownloadsSheet) {
            BitChordDownloadManagerDialog(
                downloads = downloads,
                onPlayUri = { uri ->
                    tracks.firstOrNull { it.uri == uri }?.let { t ->
                        viewModel.playback.play(t, tracks)
                        showDownloadsSheet = false
                    }
                },
                onDismiss = { showDownloadsSheet = false },
            )
        }

        if (showDiagnosticsDialog) {
            val logs = remember(dspState, playbackState, tracks.size, signalStages) {
                buildList {
                    add("Experience: ${selectedExperience.id} (${selectedExperience.title})")
                    add("Tracks indexed: ${tracks.size} · Playlists: ${playlists.size} · Downloads: ${downloads.size}")
                    add("Playback connected: ${playbackState.connected} · Playing: ${playbackState.isPlaying} · Queue: ${playbackState.queue.size}")
                    add("Audio Route: ${dspState.outputRouteLabel} (${dspState.sampleRateHz} Hz / ${dspState.bitDepth}-bit)")
                    add("DSP EQ: ${dspState.eqEnabled} (${dspState.eqPresetName}) · Automix: ${dspState.automixEnabled}")
                    signalStages.forEach { st ->
                        add("[Signal] ${st.stageName}: ${st.title} — ${st.detail}")
                    }
                    playbackState.error?.let { add("[ERR] Playback error: $it") }
                    addAll(viewModel.diagnosticsLogs.value)
                }
            }
            RescueDiagnosticsDialog(
                logs = logs,
                backupJson = diagnosticsBackupJson,
                onDismiss = { showDiagnosticsDialog = false },
                onClearLogs = viewModel::clearDiagnosticsLogs,
            )
        }

        if (showSnakeGame) {
            SnakeMiniGameDialog(onDismiss = { showSnakeGame = false })
        }

        // Add-to-Playlist Picker Dialog
        playlistTargetTrack?.let { target ->
            BitChordAddToPlaylistDialog(
                track = target,
                playlists = playlists,
                onSelectPlaylist = { pl ->
                    viewModel.addToPlaylist(pl.id, target.uri)
                    playlistTargetTrack = null
                },
                onCreateAndAdd = { name ->
                    viewModel.createPlaylist(name)
                    playlistTargetTrack = null
                },
                onDismiss = { playlistTargetTrack = null },
            )
        }
    }
}

@Composable
private fun BitChordSubViewContent(
    subView: BitChordSubView,
    viewModel: MainViewModel,
    tracks: List<Track>,
    favorites: Set<String>,
    downloadedUris: Set<String>,
    smartPlaylists: List<SmartPlaylistPreset>,
    onlineResults: List<CanonicalRecording>,
    isSearchingOnline: Boolean,
    activeTrackUri: String?,
    isPlaying: Boolean,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onAddToPlaylist: (Track) -> Unit,
) {
    val colors = LocalBitChordColors.current
    when (subView) {
        is BitChordSubView.TrackGroup -> {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background),
                contentPadding = PaddingValues(top = 104.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "sub_group_actions") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = BitChordDimens.PageGutter),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(subView.subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                        if (subView.tracks.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { viewModel.playAll(subView.tracks) },
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentRed, contentColor = Color.White),
                                    shape = BitChordShapes.SquirclePill,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Play All")
                                }
                                OutlinedButton(
                                    onClick = { viewModel.shuffleAll(subView.tracks) },
                                    shape = BitChordShapes.SquirclePill,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Shuffle, null, tint = colors.accentRed, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Shuffle", color = colors.accentRed)
                                }
                            }
                        }
                    }
                }
                items(subView.tracks, key = { "sub_tr_${it.uri}" }) { track ->
                    BitChordTrackRow(
                        track = track,
                        isActive = track.uri == activeTrackUri,
                        isPlaying = isPlaying,
                        isFavorite = track.uri in favorites,
                        isDownloaded = track.uri in downloadedUris,
                        onClick = { viewModel.playback.play(track, subView.tracks) },
                        onPlayNext = { viewModel.playNext(track) },
                        onAddToQueue = { viewModel.addToQueue(track) },
                        onToggleFavorite = { viewModel.toggleFavorite(track.uri) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                    )
                }
            }
        }

        is BitChordSubView.PlaylistDetail -> {
            val playlistUris by viewModel.playlistTrackUris(subView.playlist.id)
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val savedOnlineTracks by viewModel.savedOnlinePlaylistTracks.collectAsStateWithLifecycle()
            val playlistTracks = remember(playlistUris, tracks, savedOnlineTracks) {
                viewModel.resolvePlaylistTracks(playlistUris, tracks, savedOnlineTracks)
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background),
                contentPadding = PaddingValues(top = 104.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "sub_pl_actions") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = BitChordDimens.PageGutter),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { if (playlistTracks.isNotEmpty()) viewModel.playAll(playlistTracks) },
                            enabled = playlistTracks.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accentRed, contentColor = Color.White),
                            shape = BitChordShapes.SquirclePill,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Play (${playlistTracks.size})")
                        }
                        OutlinedButton(
                            onClick = { if (playlistTracks.isNotEmpty()) viewModel.shuffleAll(playlistTracks) },
                            enabled = playlistTracks.isNotEmpty(),
                            shape = BitChordShapes.SquirclePill,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Shuffle, null, tint = colors.accentRed, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Shuffle", color = colors.accentRed)
                        }
                    }
                }
                items(playlistTracks, key = { "pl_tr_${it.uri}" }) { track ->
                    BitChordTrackRow(
                        track = track,
                        isActive = track.uri == activeTrackUri,
                        isPlaying = isPlaying,
                        isFavorite = track.uri in favorites,
                        isDownloaded = track.uri in downloadedUris,
                        onClick = { viewModel.playTrack(track, playlistTracks) },
                        onPlayNext = { viewModel.playNext(track) },
                        onAddToQueue = { viewModel.addToQueue(track) },
                        onToggleFavorite = { viewModel.toggleFavorite(track.uri) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onDeleteDownload = {
                            viewModel.removePlaylistTrack(subView.playlist.id, track.uri)
                        },
                    )
                }
            }
        }

        is BitChordSubView.MoodDetail -> {
            val matchingLocal = remember(tracks, subView.card) {
                val keys = subView.card.keywords.map { it.lowercase() }
                tracks.filter { t ->
                    val hay = "${t.title} ${t.artist} ${t.album}".lowercase()
                    keys.any { hay.contains(it) }
                }
            }
            val stripe = parseHexColorSafe(subView.card.accentHex)

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background),
                contentPadding = PaddingValues(top = 104.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "mood_banner") {
                    Surface(
                        shape = BitChordShapes.MoodCard,
                        color = stripe.copy(alpha = 0.16f),
                        border = androidx.compose.foundation.BorderStroke(0.5.dp, stripe.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = BitChordDimens.PageGutter),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(subView.card.subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.onBackground)
                            Text("Query: ${subView.card.query}", style = MaterialTheme.typography.labelSmall, color = stripe)
                            if (matchingLocal.isNotEmpty()) {
                                Button(
                                    onClick = { viewModel.shuffleAll(matchingLocal) },
                                    colors = ButtonDefaults.buttonColors(containerColor = stripe, contentColor = Color.White),
                                    shape = BitChordShapes.SquirclePill,
                                ) {
                                    Text("Play ${matchingLocal.size} Local Matches")
                                }
                            }
                        }
                    }
                }

                if (matchingLocal.isNotEmpty()) {
                    items(matchingLocal, key = { "mood_loc_${it.uri}" }) { track ->
                        BitChordTrackRow(
                            track = track,
                            isActive = track.uri == activeTrackUri,
                            isPlaying = isPlaying,
                            isFavorite = track.uri in favorites,
                            isDownloaded = track.uri in downloadedUris,
                            onClick = { viewModel.playback.play(track, matchingLocal) },
                            onPlayNext = { viewModel.playNext(track) },
                            onAddToQueue = { viewModel.addToQueue(track) },
                            onToggleFavorite = { viewModel.toggleFavorite(track.uri) },
                            onAddToPlaylist = { onAddToPlaylist(track) },
                        )
                    }
                }

                if (isSearchingOnline && onlineResults.isEmpty()) {
                    item(key = "mood_loading") {
                        Text(
                            text = "Fetching online tracks for ${subView.card.title}...",
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = BitChordDimens.PageGutter),
                        )
                    }
                } else if (onlineResults.isNotEmpty()) {
                    item(key = "mood_online_hdr") {
                        BitChordSectionHeader(title = "Streaming Stations")
                    }
                    items(onlineResults.take(25), key = { "mood_onl_${it.uiKey}" }) { rec ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.playOnlineTrack(rec) }
                                .padding(horizontal = BitChordDimens.PageGutter, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BitChordArtworkImage(
                                artworkUri = rec.artworkUrl.takeIf { it.isNotBlank() },
                                contentDescription = rec.title,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.size(48.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.title, style = MaterialTheme.typography.titleMedium, color = colors.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(rec.artist, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1)
                            }
                            IconButton(onClick = { viewModel.downloadOnlineTrack(rec) }) {
                                Icon(Icons.Rounded.Download, null, tint = colors.accentRed)
                            }
                        }
                    }
                }
            }
        }

        BitChordSubView.SmartMixes -> {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background),
                contentPadding = PaddingValues(top = 104.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(smartPlaylists, key = { it.id }) { preset ->
                    val accent = parseHexColorSafe(preset.accentHex)
                    Surface(
                        onClick = { viewModel.generateAndPlaySmartPlaylist(preset) },
                        shape = BitChordShapes.SettingsGroup,
                        color = colors.surface,
                        border = colors.rimBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = BitChordDimens.PageGutter),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accent.copy(alpha = 0.20f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.QueueMusic, null, tint = accent)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(preset.title, style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
                                Text("${preset.trackCount} tracks · ${preset.subtitle}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                            Icon(Icons.Rounded.PlayArrow, null, tint = accent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BitChordDownloadManagerDialog(
    downloads: List<DownloadEntity>,
    onPlayUri: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalBitChordColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(24.dp),
            color = colors.surface,
            border = colors.rimBorder,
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
                    Text("Download Manager", style = MaterialTheme.typography.titleLarge, color = colors.onBackground)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.onBackground)
                    }
                }

                if (downloads.isEmpty()) {
                    Text("No downloads queued or completed yet.", color = colors.onSurfaceVariant)
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 460.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(downloads, key = { it.id }) { item ->
                            Surface(
                                onClick = {
                                    if (item.status == DownloadStatus.COMPLETED.name && item.trackUri.isNotBlank()) {
                                        onPlayUri(item.trackUri)
                                    }
                                },
                                shape = BitChordShapes.SettingsGroup,
                                color = colors.surfaceVariant,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(item.title, style = MaterialTheme.typography.titleSmall, color = colors.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${item.artist} · ${item.status}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                    if (item.status == DownloadStatus.DOWNLOADING.name && item.bytesTotal > 0L) {
                                        LinearProgressIndicator(
                                            progress = { (item.bytesDownloaded.toFloat() / item.bytesTotal.toFloat()).coerceIn(0f, 1f) },
                                            color = colors.accentRed,
                                            modifier = Modifier.fillMaxWidth(),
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
}

@Composable
private fun BitChordAddToPlaylistDialog(
    track: Track,
    playlists: List<PlaylistEntity>,
    onSelectPlaylist: (PlaylistEntity) -> Unit,
    onCreateAndAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalBitChordColors.current
    var newPlaylistName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceVariant,
        title = { Text("Add to Playlist", color = colors.onBackground) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(track.title, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1)
                playlists.forEach { pl ->
                    Surface(
                        onClick = { onSelectPlaylist(pl) },
                        shape = RoundedCornerShape(10.dp),
                        color = colors.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.QueueMusic, null, tint = colors.accentRed, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(pl.name, color = colors.onBackground)
                        }
                    }
                }
                HorizontalDivider(color = colors.divider)
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    label = { Text("Or create new playlist") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            if (newPlaylistName.isNotBlank()) {
                Button(
                    onClick = { onCreateAndAdd(newPlaylistName) },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentRed, contentColor = Color.White),
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Create")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

private fun mapDspStateToEqualizerState(
    dsp: AudioDspState,
    sleepRemainingMs: Long?,
): EqualizerControlState {
    val bandCount = if (dsp.bandLevelsDb.size == 7) 7 else 10
    val presetId = EqPresetOption.BuiltIn.firstOrNull {
        it.name.equals(dsp.eqPresetName, ignoreCase = true)
    }?.id ?: "flat"
    val reverb = ReverbPresetOption.entries.getOrElse(dsp.reverbPreset) { ReverbPresetOption.NONE }
    return EqualizerControlState(
        enabled = dsp.eqEnabled,
        bandCount = bandCount,
        bandsDb = dsp.bandLevelsDb,
        activePresetId = presetId,
        tonePadX = (dsp.tonePadX * 5f).roundToInt().coerceIn(-5, 5),
        tonePadY = (dsp.tonePadY * 5f).roundToInt().coerceIn(-5, 5),
        bassBoost = (dsp.bassBoostStrength / 1000f).coerceIn(0f, 1f),
        reverbPreset = reverb,
        loudness = (dsp.loudnessGainMb / 1500f).coerceIn(0f, 1f),
        balance = dsp.balanceLR.coerceIn(-1f, 1f),
        speed = dsp.speed.coerceIn(0.25f, 3.0f),
        pitchSemitones = PitchMath.factorToSemitones(dsp.pitch).coerceIn(-12f, 12f),
        crossfadeSeconds = dsp.crossfadeSeconds.toFloat(),
        skipSilence = dsp.skipSilenceEnabled,
        sleepTimerMinutes = sleepRemainingMs?.let { ((it / 60_000L) + 1).toInt() },
        sleepAfterCurrentTrack = dsp.sleepAfterCurrentTrack,
        eightDEnabled = dsp.eightDEnabled,
        eightDSpeedHz = dsp.eightDSpeed,
        eightDDepth = dsp.eightDDepth,
        eightDRoomWarmth = dsp.eightDRoomWarmth,
    )
}

private fun applyEqualizerStateToViewModel(
    viewModel: MainViewModel,
    prev: EqualizerControlState,
    next: EqualizerControlState,
) {
    if (prev.enabled != next.enabled) viewModel.updateDspEqEnabled(next.enabled)
    if (prev.bandsDb != next.bandsDb || prev.activePresetId != next.activePresetId) {
        val presetName = EqPresetOption.BuiltIn.firstOrNull { it.id == next.activePresetId }?.name ?: "Custom"
        viewModel.updateDspBandLevels(next.bandsDb, presetName)
    }
    if (prev.tonePadX != next.tonePadX || prev.tonePadY != next.tonePadY) {
        viewModel.updateDspTonePad(next.tonePadX / 5f, next.tonePadY / 5f)
    }
    if (prev.bassBoost != next.bassBoost) {
        viewModel.updateDspBassBoost((next.bassBoost * 1000f).roundToInt())
    }
    if (prev.reverbPreset != next.reverbPreset) {
        viewModel.updateDspReverbPreset(next.reverbPreset.ordinal)
    }
    if (prev.loudness != next.loudness) {
        viewModel.updateDspLoudness((next.loudness * 1500f).roundToInt())
    }
    if (prev.balance != next.balance) {
        viewModel.updateDspBalance(next.balance)
    }
    if (prev.speed != next.speed) {
        viewModel.updateDspSpeed(next.speed)
    }
    if (prev.pitchSemitones != next.pitchSemitones) {
        viewModel.updateDspPitch(PitchMath.semitonesToFactor(next.pitchSemitones))
    }
    if (prev.crossfadeSeconds != next.crossfadeSeconds) {
        viewModel.updateDspCrossfadeSeconds(next.crossfadeSeconds.roundToInt())
    }
    if (prev.skipSilence != next.skipSilence) {
        viewModel.updateDspSkipSilence(next.skipSilence)
    }
    if (prev.eightDEnabled != next.eightDEnabled) {
        viewModel.updateDspEightDEnabled(next.eightDEnabled)
    }
    if (prev.eightDSpeedHz != next.eightDSpeedHz) {
        viewModel.updateDspEightDSpeed(next.eightDSpeedHz)
    }
    if (prev.eightDDepth != next.eightDDepth) {
        viewModel.updateDspEightDDepth(next.eightDDepth)
    }
    if (prev.eightDRoomWarmth != next.eightDRoomWarmth) {
        viewModel.updateDspEightDRoomWarmth(next.eightDRoomWarmth)
    }
    if (prev.sleepAfterCurrentTrack != next.sleepAfterCurrentTrack && next.sleepAfterCurrentTrack) {
        viewModel.startSleepTimerEndOfTrack()
    } else if (prev.sleepTimerMinutes != next.sleepTimerMinutes) {
        val mins = next.sleepTimerMinutes
        if (mins != null) viewModel.startSleepTimer(mins) else viewModel.cancelSleepTimer()
    }
}

private fun buildSignalPathSnapshot(
    dsp: AudioDspState,
    track: Track?,
    stageDetails: List<String>,
): SignalPathSnapshot {
    val codec = when {
        track?.mimeType?.contains("flac", true) == true -> "FLAC Lossless"
        track?.mimeType?.contains("wav", true) == true -> "WAV Uncompressed PCM"
        track?.uri?.startsWith("http") == true -> "Adaptive Lossless / AAC Stream"
        else -> track?.mimeType ?: "Local PCM / Audio"
    }
    val verdict = when {
        !dsp.eqEnabled && !dsp.spatialEnabled && dsp.bassBoostStrength == 0 -> SignalVerdict.BIT_PERFECT
        dsp.eqEnabled || dsp.spatialEnabled -> SignalVerdict.ENHANCED
        else -> SignalVerdict.DIRECT
    }
    return SignalPathSnapshot(
        verdict = verdict,
        sourceCodec = codec,
        sourceSampleRateHz = dsp.sampleRateHz,
        sourceBitDepth = dsp.bitDepth,
        sourceBitrateKbps = if (dsp.bitDepth >= 24) 2304 else 1411,
        decoderName = "Media3 / ExoPlayer Float32",
        decoderFormat = "32-bit Float PCM",
        dspEnabled = dsp.eqEnabled || dsp.spatialEnabled || dsp.bassBoostStrength > 0,
        dspSummary = if (dsp.eqEnabled) "${dsp.bandLevelsDb.size}-Band EQ (${dsp.eqPresetName})" else stageDetails.firstOrNull() ?: "Direct Bypass",
        outputDevice = dsp.outputRouteLabel,
        outputSampleRateHz = dsp.sampleRateHz,
        outputBitDepth = dsp.bitDepth,
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
