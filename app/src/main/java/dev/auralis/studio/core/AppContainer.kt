package dev.auralis.studio.core

import android.content.Context
import androidx.room.Room
import dev.auralis.studio.BuildConfig
import dev.auralis.studio.core.database.AppDatabase
import dev.auralis.studio.core.datastore.SettingsRepository
import dev.auralis.studio.library.MediaStoreMusicRepository
import dev.auralis.studio.library.SafMusicRepository
import dev.auralis.studio.audio.visualizer.PcmAudioTap
import dev.auralis.studio.lyrics.LrclibClient
import dev.auralis.studio.lyrics.LyricsRepository
import dev.auralis.studio.online.AudiusClient
import dev.auralis.studio.online.ITunesCatalogProvider
import dev.auralis.studio.online.DeezerCatalogProvider
import dev.auralis.studio.online.JamendoClient
import dev.auralis.studio.online.MusicProviderRegistry
import dev.auralis.studio.online.UnifiedSearchAggregator

class AppContainer(context: Context) {
    val database: AppDatabase = Room.databaseBuilder(
        context,
        AppDatabase::class.java,
        "auralis.db",
    )
        .addMigrations(*AppDatabase.ALL_MIGRATIONS)
        .build()

    val networkMonitor = NetworkMonitor(context)
    val settings    = SettingsRepository(context)
    val library     = MediaStoreMusicRepository(context)
    val safLibrary  = SafMusicRepository(context)
    val playlistOnlineTracks = dev.auralis.studio.library.PlaylistOnlineTrackStore(context)
    val pcmAudioTap = PcmAudioTap()
    val audiusProvider = AudiusClient(BuildConfig.AUDIUS_API_KEY)
    val jamendoProvider = JamendoClient(BuildConfig.JAMENDO_CLIENT_ID)
    val itunesProvider = ITunesCatalogProvider()
    val deezerProvider = DeezerCatalogProvider()
    val youtubeProvider = dev.auralis.studio.online.YouTubeCatalogProvider(
        apiKey = BuildConfig.YOUTUBE_API_KEY,
        enableWebFallback = true,
    )
    val podcastRepository = dev.auralis.studio.library.PodcastAndAudiobookRepository(
        context = context,
        youtubeCatalog = youtubeProvider,
    )
    val lyrics = LyricsRepository(
        context = context,
        dao = database.lyricsDao(),
        lrclib = LrclibClient(),
        networkMonitor = networkMonitor,
        ytDlpCaptionFallback = { videoId ->
            dev.auralis.studio.library.PodcastAndAudiobookRepository.extractCaptionsViaYtDlp(context, videoId)
        },
        offlineTranscriptLoader = { mediaId ->
            podcastRepository.loadOfflineTranscript(mediaId)?.let { saved ->
                if (saved.lines.isNotEmpty()) {
                    dev.auralis.studio.core.model.SyncedLyrics(
                        lines = saved.lines,
                        synced = saved.lines.any { it.timeMs >= 0L },
                        source = dev.auralis.studio.core.model.LyricsSource.YOUTUBE_CAPTIONS,
                    )
                } else null
            }
        },
    )
    val musicProviders = MusicProviderRegistry(
        catalogProviders = listOf(youtubeProvider),
        streamProviders = emptyList(),
        downloadProviders = emptyList(),
    )
    val localDiscovery = dev.auralis.studio.online.LocalLibraryDiscovery(library)
    val unifiedSearch = UnifiedSearchAggregator(
        providers = listOf(youtubeProvider),
        localDiscovery = localDiscovery,
        debugLogging = BuildConfig.DEBUG,
    )
    val smartRecommendationEngine = dev.auralis.studio.library.SmartRecommendationEngine(
        unifiedSearch = unifiedSearch,
        networkMonitor = networkMonitor,
        youtubeCatalog = youtubeProvider,
    )
    val discoveryPreferences = dev.auralis.studio.library.DiscoveryPreferencesStore(context)
    val discoveryEngine = dev.auralis.studio.library.SpotifyStyleDiscoveryEngine(
        recommendationEngine = smartRecommendationEngine,
        youtubeCatalog = youtubeProvider,
        preferencesStore = discoveryPreferences,
    )
    val downloadManager = dev.auralis.studio.library.DownloadIngestionManager(
        context,
        database.downloadsDao(),
        library,
        requestHeadersFor = musicProviders::downloadHeaders,
    ).also {
        dev.auralis.studio.library.DownloadWorkerBridge.attach(it)
    }
    val downloadRepair = dev.auralis.studio.library.DownloadRepairManager(context, database.downloadsDao(), library)
    val mediaResolver: dev.auralis.studio.resolver.api.MediaResolver = dev.auralis.studio.resolver.android.AndroidProcessMediaResolver(context).also {
        dev.auralis.studio.library.DownloadWorkerBridge.attachResolver(it)
    }
}
