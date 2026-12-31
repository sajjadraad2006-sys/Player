package dev.auralis.studio.core.datastore

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.auralis.studio.core.model.AppearanceMode
import dev.auralis.studio.core.model.AppExperience
import dev.auralis.studio.core.model.AudioConfig
import dev.auralis.studio.core.model.ChannelMode
import dev.auralis.studio.core.model.ExperienceUiPreferences
import dev.auralis.studio.core.model.OrbitDirection
import dev.auralis.studio.core.model.PitchTempoMode
import dev.auralis.studio.core.model.ThemeSettings
import dev.auralis.studio.core.model.ThemeStyle
import dev.auralis.studio.core.model.ThemeModeResolver
import dev.auralis.studio.core.model.CornerStyle
import dev.auralis.studio.core.model.AnimationStyle
import dev.auralis.studio.core.model.HomeLayoutStyle
import dev.auralis.studio.core.model.HomeLayoutSettings
import dev.auralis.studio.core.model.VisualQuality
import dev.auralis.studio.online.DownloadQuality
import dev.auralis.studio.settings.ExperiencePreferenceStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.settingsDataStore by preferencesDataStore(
    name = "auralis_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class SettingsRepository(private val context: Context) : ExperiencePreferenceStore {
    private object Keys {
        val dsp = booleanPreferencesKey("dsp")
        val pitch = floatPreferencesKey("pitch")
        val speed = floatPreferencesKey("speed")
        val pitchMode = stringPreferencesKey("pitch_mode")
        val eqEnabled = booleanPreferencesKey("eq_enabled")
        val preamp = floatPreferencesKey("preamp")
        val bass = floatPreferencesKey("bass")
        val treble = floatPreferencesKey("treble")
        val width = floatPreferencesKey("width")
        val balance = floatPreferencesKey("balance")
        val channel = stringPreferencesKey("channel")
        val eightD = booleanPreferencesKey("eight_d")
        val eightDStrength = floatPreferencesKey("eight_d_strength")
        val eightDRate = floatPreferencesKey("eight_d_rate")
        val orbit = stringPreferencesKey("orbit")
        val eightDMode = stringPreferencesKey("eight_d_mode")
        val eightDBassSep = floatPreferencesKey("eight_d_bass_sep")
        val eightDVocalSep = floatPreferencesKey("eight_d_vocal_sep")
        val eightDBinauralDepth = floatPreferencesKey("eight_d_binaural_depth")
        val reverb = floatPreferencesKey("reverb")
        val limiter = booleanPreferencesKey("limiter")
        val eqBands = stringPreferencesKey("eq_bands")
        val theme = stringPreferencesKey("theme")
        val appearance = stringPreferencesKey("appearance")
        val accent = longPreferencesKey("accent")
        val secondaryAccent = longPreferencesKey("secondary_accent")
        val glassAlpha = floatPreferencesKey("glass_alpha")
        val radius = floatPreferencesKey("radius")
        val animation = floatPreferencesKey("animation")
        val visualQuality = stringPreferencesKey("visual_quality")
        val cornerStyle = stringPreferencesKey("corner_style")
        val animationStyle = stringPreferencesKey("animation_style")
        val blurStrength = floatPreferencesKey("blur_strength")
        val backgroundDim = floatPreferencesKey("background_dim")
        val backgroundArtwork = booleanPreferencesKey("background_artwork")
        val hapticFeedback = booleanPreferencesKey("haptic_feedback")
        val minimumDuration = longPreferencesKey("minimum_duration")
        val musicFolders = stringSetPreferencesKey("music_folders")
        val queueUris = stringPreferencesKey("queue_uris")
        val queueIndex = longPreferencesKey("queue_index")
        val queuePosition = longPreferencesKey("queue_position")
        val recentSearches = stringPreferencesKey("recent_searches")
        val downloadQuality = stringPreferencesKey("download_quality")
        val youtubeApiKey = stringPreferencesKey("youtube_api_key")
        val geminiApiKey = stringPreferencesKey("gemini_api_key")
        val translationTargetLang = stringPreferencesKey("lyrics_translation_target_lang")
        val homeLayoutStyle = stringPreferencesKey("home_layout_style")
        val homeShowCategories = booleanPreferencesKey("home_show_categories")
        val homeShowPlaylists = booleanPreferencesKey("home_show_playlists")
        val homeShowRecentlyPlayed = booleanPreferencesKey("home_show_recently_played")
        val homeShowRecentTracks = booleanPreferencesKey("home_show_recent_tracks")
        val homeShowFloatingShuffle = booleanPreferencesKey("home_show_floating_shuffle")
        val homeShowFilterChips = booleanPreferencesKey("home_show_filter_chips")
        val homeShowRecommendations = booleanPreferencesKey("home_show_recommendations")
        val homeShowGreetingHeader = booleanPreferencesKey("home_show_greeting_header")
        val appDisplayName = stringPreferencesKey("app_display_name")
        val activeAppIconAlias = stringPreferencesKey("active_app_icon_alias")
        val customAppIconPath = stringPreferencesKey("custom_app_icon_path")
        val useCustomAppIcon = booleanPreferencesKey("use_custom_app_icon")
        val hasCompletedOnboarding = booleanPreferencesKey("has_completed_onboarding")
        val youtubeLyricsTranslation = booleanPreferencesKey("youtube_lyrics_translation")
        val selectedExperience = stringPreferencesKey("selected_experience")
        val experienceUiPrefs = stringPreferencesKey("experience_ui_prefs_json")
        val playbackSessionAnchor = stringPreferencesKey("playback_session_anchor")
        val autoSavePodcastTranscripts = booleanPreferencesKey("auto_save_podcast_transcripts")
        val podcastPlaybackMode = stringPreferencesKey("podcast_playback_mode")
        val autoCheckUpdates = booleanPreferencesKey("auto_check_updates")
        val skippedUpdateVersion = stringPreferencesKey("skipped_update_version")
        val lastUpdateCheckMs = longPreferencesKey("last_update_check_ms")
    }

    val appShellPreferences: Flow<AppShellPreferences> = context.settingsDataStore.data.map { preferences ->
        toAppShellPreferences(preferences)
    }

    val appDisplayName: Flow<String> = context.settingsDataStore.data.map { preferences ->
        preferences[Keys.appDisplayName].orEmpty()
    }

    suspend fun setAppDisplayName(name: String) {
        context.settingsDataStore.edit { preferences ->
            val trimmed = name.trim()
            if (trimmed.isBlank()) preferences.remove(Keys.appDisplayName)
            else preferences[Keys.appDisplayName] = trimmed
        }
    }

    val activeAppIconAlias: Flow<String> = context.settingsDataStore.data.map { preferences ->
        preferences[Keys.activeAppIconAlias] ?: "default"
    }

    suspend fun setActiveAppIconAlias(alias: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[Keys.activeAppIconAlias] = alias
            preferences[Keys.useCustomAppIcon] = false
        }
    }

    val customAppIconPath: Flow<String?> = context.settingsDataStore.data.map { preferences ->
        preferences[Keys.customAppIconPath]?.takeIf(String::isNotBlank)
    }

    val useCustomAppIcon: Flow<Boolean> = context.settingsDataStore.data.map { preferences ->
        (preferences[Keys.useCustomAppIcon] ?: false) && !preferences[Keys.customAppIconPath].isNullOrBlank()
    }

    suspend fun setCustomAppIcon(path: String?, useCustom: Boolean) {
        context.settingsDataStore.edit { preferences ->
            if (path.isNullOrBlank()) {
                preferences.remove(Keys.customAppIconPath)
                preferences[Keys.useCustomAppIcon] = false
            } else {
                preferences[Keys.customAppIconPath] = path
                preferences[Keys.useCustomAppIcon] = useCustom
            }
        }
    }

    suspend fun setUseCustomAppIcon(useCustom: Boolean) {
        context.settingsDataStore.edit { preferences ->
            val hasPath = !preferences[Keys.customAppIconPath].isNullOrBlank()
            preferences[Keys.useCustomAppIcon] = useCustom && hasPath
        }
    }

    val hasCompletedOnboarding: Flow<Boolean> = context.settingsDataStore.data.map { preferences ->
        toAppShellPreferences(preferences).hasCompletedOnboarding
    }

    suspend fun setHasCompletedOnboarding(completed: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[Keys.hasCompletedOnboarding] = completed
        }
    }

    val youtubeLyricsTranslation: Flow<Boolean> = context.settingsDataStore.data.map { preferences ->
        preferences[Keys.youtubeLyricsTranslation] ?: false
    }

    suspend fun setYoutubeLyricsTranslation(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[Keys.youtubeLyricsTranslation] = enabled
        }
    }

    val selectedExperience: Flow<AppExperience> = context.settingsDataStore.data.map { preferences ->
        parseSelectedExperience(preferences)
    }

    override suspend fun setSelectedExperience(experience: AppExperience) {
        context.settingsDataStore.edit { preferences ->
            preferences[Keys.selectedExperience] = experience.id
        }
    }

    val experienceUiPreferences: Flow<ExperienceUiPreferences> = context.settingsDataStore.data.map { preferences ->
        parseExperienceUiPreferences(preferences)
    }

    suspend fun setExperienceUiPreferences(prefs: ExperienceUiPreferences) {
        val coerced = prefs.coerced()
        val encoded = experienceJson.encodeToString(coerced)
        context.settingsDataStore.edit { preferences ->
            preferences[Keys.experienceUiPrefs] = encoded
        }
    }

    suspend fun updateExperienceUiPreferences(
        transform: (ExperienceUiPreferences) -> ExperienceUiPreferences,
    ) {
        context.settingsDataStore.edit { preferences ->
            val current = parseExperienceUiPreferences(preferences)
            val next = transform(current).coerced()
            preferences[Keys.experienceUiPrefs] = experienceJson.encodeToString(next)
        }
    }

    suspend fun exportSettingsJson(): String {
        val p = context.settingsDataStore.data.first()
        val theme = p.toThemeSettings()
        val snapshot = SettingsBackupSnapshot(
            selectedExperience = parseSelectedExperience(p).id,
            experienceUiPrefs = parseExperienceUiPreferences(p),
            appDisplayName = p[Keys.appDisplayName].orEmpty(),
            themeStyle = theme.style.name,
            appearance = theme.appearance.name,
            accentArgb = theme.accentArgb,
            secondaryArgb = theme.secondaryArgb,
            glassAlpha = theme.glassAlpha,
            cornerRadius = theme.cornerRadius,
            animationScale = theme.animationScale,
            visualQuality = theme.visualQuality.name,
            cornerStyle = theme.cornerStyle.name,
            animationStyle = theme.animationStyle.name,
            blurStrength = theme.blurStrength,
            backgroundDim = theme.backgroundDim,
            backgroundArtwork = theme.backgroundArtwork,
            hapticFeedback = theme.hapticFeedback,
            minimumDurationMs = p[Keys.minimumDuration] ?: 15_000L,
            downloadQuality = enumValue(p[Keys.downloadQuality], DownloadQuality.BEST_AVAILABLE).name,
            youtubeLyricsTranslation = p[Keys.youtubeLyricsTranslation] ?: false,
        )
        return experienceJson.encodeToString(snapshot)
    }

    suspend fun restoreSettingsJson(jsonText: String): Boolean {
        val snapshot = runCatching {
            experienceJson.decodeFromString<SettingsBackupSnapshot>(jsonText.trim())
        }.getOrNull() ?: return false

        context.settingsDataStore.edit { p ->
            p[Keys.selectedExperience] = AppExperience.fromId(snapshot.selectedExperience).id
            p[Keys.experienceUiPrefs] = experienceJson.encodeToString(snapshot.experienceUiPrefs.coerced())
            if (snapshot.appDisplayName.isNotBlank()) {
                p[Keys.appDisplayName] = snapshot.appDisplayName.trim()
            }
            p[Keys.theme] = snapshot.themeStyle
            p[Keys.appearance] = snapshot.appearance
            p[Keys.accent] = snapshot.accentArgb
            p[Keys.secondaryAccent] = snapshot.secondaryArgb
            p[Keys.glassAlpha] = snapshot.glassAlpha
            p[Keys.radius] = snapshot.cornerRadius
            p[Keys.animation] = snapshot.animationScale
            p[Keys.visualQuality] = snapshot.visualQuality
            p[Keys.cornerStyle] = snapshot.cornerStyle
            p[Keys.animationStyle] = snapshot.animationStyle
            p[Keys.blurStrength] = snapshot.blurStrength
            p[Keys.backgroundDim] = snapshot.backgroundDim
            p[Keys.backgroundArtwork] = snapshot.backgroundArtwork
            p[Keys.hapticFeedback] = snapshot.hapticFeedback
            p[Keys.minimumDuration] = snapshot.minimumDurationMs.coerceAtLeast(0L)
            p[Keys.downloadQuality] = snapshot.downloadQuality
            p[Keys.youtubeLyricsTranslation] = snapshot.youtubeLyricsTranslation
        }
        return true
    }

    val homeLayoutSettings: Flow<HomeLayoutSettings> = context.settingsDataStore.data.map { p ->
        HomeLayoutSettings(
            style = enumValue(p[Keys.homeLayoutStyle], HomeLayoutStyle.GRID_CARDS),
            showQuickCategories = p[Keys.homeShowCategories] ?: true,
            showPlaylists = p[Keys.homeShowPlaylists] ?: true,
            showRecentlyPlayed = p[Keys.homeShowRecentlyPlayed] ?: true,
            showRecentTracks = p[Keys.homeShowRecentTracks] ?: true,
            showFloatingShuffle = p[Keys.homeShowFloatingShuffle] ?: true,
            showFilterChips = p[Keys.homeShowFilterChips] ?: true,
            showRecommendations = p[Keys.homeShowRecommendations] ?: true,
            showGreetingHeader = p[Keys.homeShowGreetingHeader] ?: true,
        )
    }

    suspend fun setHomeLayoutSettings(settings: HomeLayoutSettings) {
        context.settingsDataStore.edit { p ->
            p[Keys.homeLayoutStyle] = settings.style.name
            p[Keys.homeShowCategories] = settings.showQuickCategories
            p[Keys.homeShowPlaylists] = settings.showPlaylists
            p[Keys.homeShowRecentlyPlayed] = settings.showRecentlyPlayed
            p[Keys.homeShowRecentTracks] = settings.showRecentTracks
            p[Keys.homeShowFloatingShuffle] = settings.showFloatingShuffle
            p[Keys.homeShowFilterChips] = settings.showFilterChips
            p[Keys.homeShowRecommendations] = settings.showRecommendations
            p[Keys.homeShowGreetingHeader] = settings.showGreetingHeader
        }
    }

    val recentSearches: Flow<List<String>> = context.settingsDataStore.data.map { preferences ->
        preferences[Keys.recentSearches]?.split('\n')?.filter(String::isNotBlank).orEmpty()
    }

    val downloadQuality: Flow<DownloadQuality> = context.settingsDataStore.data.map { preferences ->
        enumValue(preferences[Keys.downloadQuality], DownloadQuality.BEST_AVAILABLE)
    }

    suspend fun setDownloadQuality(quality: DownloadQuality) {
        context.settingsDataStore.edit { it[Keys.downloadQuality] = quality.name }
    }

    val youtubeApiKey: Flow<String> = context.settingsDataStore.data.map { preferences ->
        preferences[Keys.youtubeApiKey].orEmpty()
    }

    suspend fun setYoutubeApiKey(key: String) {
        context.settingsDataStore.edit { preferences ->
            if (key.isBlank()) preferences.remove(Keys.youtubeApiKey)
            else preferences[Keys.youtubeApiKey] = key.trim()
        }
    }

    val geminiApiKey: Flow<String> = context.settingsDataStore.data.map { preferences ->
        preferences[Keys.geminiApiKey].orEmpty()
    }

    suspend fun setGeminiApiKey(key: String) {
        context.settingsDataStore.edit { preferences ->
            if (key.isBlank()) preferences.remove(Keys.geminiApiKey)
            else preferences[Keys.geminiApiKey] = key.trim()
        }
    }

    val translationTargetLang: Flow<String> = context.settingsDataStore.data.map { preferences ->
        preferences[Keys.translationTargetLang]?.takeIf { it.isNotBlank() } ?: "ar"
    }

    suspend fun setTranslationTargetLang(langCode: String) {
        val clean = langCode.trim().lowercase().ifBlank { "ar" }
        context.settingsDataStore.edit { preferences ->
            preferences[Keys.translationTargetLang] = clean
        }
    }

    suspend fun addRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        context.settingsDataStore.edit { preferences ->
            val current = preferences[Keys.recentSearches]?.split('\n')?.filter(String::isNotBlank).orEmpty().toMutableList()
            current.remove(trimmed)
            current.add(0, trimmed)
            val trimmedList = current.take(20)
            preferences[Keys.recentSearches] = trimmedList.joinToString("\n")
        }
    }

    suspend fun removeRecentSearch(query: String) {
        context.settingsDataStore.edit { preferences ->
            val current = preferences[Keys.recentSearches]?.split('\n')?.filter(String::isNotBlank).orEmpty().toMutableList()
            current.remove(query.trim())
            preferences[Keys.recentSearches] = current.joinToString("\n")
        }
    }

    suspend fun clearRecentSearches() {
        context.settingsDataStore.edit { preferences ->
            preferences.remove(Keys.recentSearches)
        }
    }

    val audioConfig: Flow<AudioConfig> = context.settingsDataStore.data.map { it.toAudioConfig() }
    val themeSettings: Flow<ThemeSettings> = context.settingsDataStore.data.map { it.toThemeSettings() }
    val minimumTrackDurationMs: Flow<Long> = context.settingsDataStore.data.map { it[Keys.minimumDuration] ?: 15_000L }
    val musicFolderUris: Flow<Set<String>> = context.settingsDataStore.data.map { it[Keys.musicFolders] ?: emptySet() }
    val queueSnapshot: Flow<QueueSnapshot> = context.settingsDataStore.data.map { preferences ->
        QueueSnapshot(
            uris = preferences[Keys.queueUris]?.split('\n')?.filter(String::isNotBlank).orEmpty(),
            index = (preferences[Keys.queueIndex] ?: 0L).toInt(),
            positionMs = preferences[Keys.queuePosition] ?: 0L,
        )
    }

    suspend fun setAudioConfig(config: AudioConfig) {
        context.settingsDataStore.edit { p ->
            p[Keys.dsp] = config.dspEnabled
            p[Keys.pitch] = config.pitchSemitones
            p[Keys.speed] = config.speed
            p[Keys.pitchMode] = config.mode.name
            p[Keys.eqEnabled] = config.equalizerEnabled
            p[Keys.preamp] = config.preampDb
            p[Keys.bass] = config.bassDb
            p[Keys.treble] = config.trebleDb
            p[Keys.width] = config.stereoWidth
            p[Keys.balance] = config.balance
            p[Keys.channel] = config.channelMode.name
            p[Keys.eightD] = config.eightDEnabled
            p[Keys.eightDStrength] = config.eightDStrength
            p[Keys.eightDRate] = config.eightDRateHz
            p[Keys.orbit] = config.orbitDirection.name
            p[Keys.eightDMode] = config.eightDMode.name
            p[Keys.eightDBassSep] = config.eightDBassSeparation
            p[Keys.eightDVocalSep] = config.eightDVocalSeparation
            p[Keys.eightDBinauralDepth] = config.eightDBinauralDepth
            p[Keys.reverb] = config.reverbMix
            p[Keys.limiter] = config.limiterEnabled
            p[Keys.eqBands] = config.eqBandsDb.joinToString(",")
        }
    }

    suspend fun setTheme(settings: ThemeSettings) {
        context.settingsDataStore.edit { p ->
            p[Keys.theme] = settings.style.name
            p[Keys.appearance] = settings.appearance.name
            p[Keys.accent] = settings.accentArgb
            p[Keys.secondaryAccent] = settings.secondaryArgb
            p[Keys.glassAlpha] = settings.glassAlpha
            p[Keys.radius] = settings.cornerRadius
            p[Keys.animation] = settings.animationScale
            p[Keys.visualQuality] = settings.visualQuality.name
            p[Keys.cornerStyle] = settings.cornerStyle.name
            p[Keys.animationStyle] = settings.animationStyle.name
            p[Keys.blurStrength] = settings.blurStrength
            p[Keys.backgroundDim] = settings.backgroundDim
            p[Keys.backgroundArtwork] = settings.backgroundArtwork
            p[Keys.hapticFeedback] = settings.hapticFeedback
        }
    }

    suspend fun setMinimumTrackDuration(durationMs: Long) {
        context.settingsDataStore.edit { it[Keys.minimumDuration] = durationMs.coerceAtLeast(0) }
    }

    suspend fun addMusicFolder(uri: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[Keys.musicFolders] = (preferences[Keys.musicFolders] ?: emptySet()) + uri
        }
    }

    suspend fun removeMusicFolder(uri: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[Keys.musicFolders] = (preferences[Keys.musicFolders] ?: emptySet()) - uri
        }
    }

    suspend fun saveQueue(uris: List<String>, index: Int, positionMs: Long) {
        context.settingsDataStore.edit { preferences ->
            preferences[Keys.queueUris] = uris.joinToString("\n")
            preferences[Keys.queueIndex] = index.toLong()
            preferences[Keys.queuePosition] = positionMs.coerceAtLeast(0)
        }
    }

    suspend fun clearQueue() {
        context.settingsDataStore.edit { preferences ->
            preferences.remove(Keys.queueUris)
            preferences[Keys.queueIndex] = 0L
            preferences[Keys.queuePosition] = 0L
        }
    }

    val playbackSessionAnchor: Flow<String?> = context.settingsDataStore.data.map { preferences ->
        preferences[Keys.playbackSessionAnchor]?.takeIf(String::isNotBlank)
    }

    suspend fun setPlaybackSessionAnchor(anchorUri: String?) {
        context.settingsDataStore.edit { preferences ->
            if (anchorUri.isNullOrBlank()) {
                preferences.remove(Keys.playbackSessionAnchor)
            } else {
                preferences[Keys.playbackSessionAnchor] = anchorUri
            }
        }
    }

    val autoSavePodcastTranscripts: Flow<Boolean> = context.settingsDataStore.data.map { preferences ->
        preferences[Keys.autoSavePodcastTranscripts] ?: false
    }

    suspend fun setAutoSavePodcastTranscripts(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[Keys.autoSavePodcastTranscripts] = enabled
        }
    }

    val podcastPlaybackMode: Flow<String> = context.settingsDataStore.data.map { preferences ->
        preferences[Keys.podcastPlaybackMode] ?: "AUDIO_ONLY"
    }

    suspend fun setPodcastPlaybackMode(mode: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[Keys.podcastPlaybackMode] = mode
        }
    }

    val autoCheckUpdates: Flow<Boolean> = context.settingsDataStore.data.map { preferences ->
        preferences[Keys.autoCheckUpdates] ?: true
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[Keys.autoCheckUpdates] = enabled
        }
    }

    val skippedUpdateVersion: Flow<String> = context.settingsDataStore.data.map { preferences ->
        preferences[Keys.skippedUpdateVersion].orEmpty()
    }

    suspend fun setSkippedUpdateVersion(version: String) {
        context.settingsDataStore.edit { preferences ->
            val trimmed = version.trim()
            if (trimmed.isBlank()) preferences.remove(Keys.skippedUpdateVersion)
            else preferences[Keys.skippedUpdateVersion] = trimmed
        }
    }

    val lastUpdateCheckMs: Flow<Long> = context.settingsDataStore.data.map { preferences ->
        preferences[Keys.lastUpdateCheckMs] ?: 0L
    }

    suspend fun setLastUpdateCheckMs(epochMs: Long) {
        context.settingsDataStore.edit { preferences ->
            preferences[Keys.lastUpdateCheckMs] = epochMs.coerceAtLeast(0L)
        }
    }

    private fun Preferences.toAudioConfig(): AudioConfig = AudioConfig(
        dspEnabled = this[Keys.dsp] ?: true,
        pitchSemitones = this[Keys.pitch] ?: 0f,
        speed = this[Keys.speed] ?: 1f,
        mode = enumValue(this[Keys.pitchMode], PitchTempoMode.TEMPO_LOCK),
        equalizerEnabled = this[Keys.eqEnabled] ?: false,
        eqBandsDb = this[Keys.eqBands]?.split(",")?.mapNotNull(String::toFloatOrNull)?.takeIf { it.size == 10 } ?: List(10) { 0f },
        preampDb = this[Keys.preamp] ?: 0f,
        bassDb = this[Keys.bass] ?: 0f,
        trebleDb = this[Keys.treble] ?: 0f,
        stereoWidth = this[Keys.width] ?: 1f,
        balance = this[Keys.balance] ?: 0f,
        channelMode = enumValue(this[Keys.channel], ChannelMode.STEREO),
        eightDEnabled = this[Keys.eightD] ?: false,
        eightDStrength = this[Keys.eightDStrength] ?: 0.55f,
        eightDRateHz = this[Keys.eightDRate] ?: 0.09f,
        orbitDirection = enumValue(this[Keys.orbit], OrbitDirection.CLOCKWISE),
        eightDMode = enumValue(this[Keys.eightDMode], dev.auralis.studio.core.model.EightDMode.DYNAMIC_ORBIT),
        eightDBassSeparation = this[Keys.eightDBassSep] ?: 0.75f,
        eightDVocalSeparation = this[Keys.eightDVocalSep] ?: 0.70f,
        eightDBinauralDepth = this[Keys.eightDBinauralDepth] ?: 0.80f,
        reverbMix = this[Keys.reverb] ?: 0f,
        limiterEnabled = this[Keys.limiter] ?: true,
    )

    private fun Preferences.toThemeSettings(): ThemeSettings = ThemeSettings(
        // `AMOLED` used to be a ThemeStyle. Map it to a neutral visual style while
        // preserving the independently stored appearance; appearance is now the
        // only source of luminance.
        style = ThemeModeResolver.migrateLegacyStyle(this[Keys.theme]),
        appearance = enumValue(this[Keys.appearance], AppearanceMode.SYSTEM),
        accentArgb = this[Keys.accent] ?: 0xFFA78BFA,
        secondaryArgb = this[Keys.secondaryAccent] ?: 0xFF38BDF8,
        glassAlpha = this[Keys.glassAlpha] ?: 0.16f,
        cornerRadius = this[Keys.radius] ?: 24f,
        animationScale = this[Keys.animation] ?: 1f,
        visualQuality = enumValue(this[Keys.visualQuality], VisualQuality.BALANCED),
        cornerStyle = enumValue(this[Keys.cornerStyle], CornerStyle.BALANCED),
        animationStyle = enumValue(this[Keys.animationStyle], AnimationStyle.SMOOTH),
        blurStrength = this[Keys.blurStrength] ?: 0.7f,
        backgroundDim = this[Keys.backgroundDim] ?: 0.55f,
        backgroundArtwork = this[Keys.backgroundArtwork] ?: true,
        hapticFeedback = this[Keys.hapticFeedback] ?: true,
    )

    private inline fun <reified T : Enum<T>> enumValue(value: String?, fallback: T): T =
        value?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: fallback

    companion object {
        private val experienceJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
            encodeDefaults = true
        }

        internal fun parseSelectedExperience(preferences: Preferences): AppExperience =
            AppExperience.fromId(preferences[Keys.selectedExperience])

        internal fun parseExperienceUiPreferences(preferences: Preferences): ExperienceUiPreferences {
            val raw = preferences[Keys.experienceUiPrefs]?.takeIf { it.isNotBlank() } ?: return ExperienceUiPreferences()
            return runCatching {
                experienceJson.decodeFromString<ExperienceUiPreferences>(raw).coerced()
            }.getOrDefault(ExperienceUiPreferences())
        }

        internal fun toAppShellPreferences(preferences: Preferences): AppShellPreferences {
            val customPath = preferences[Keys.customAppIconPath]?.takeIf(String::isNotBlank)
            val alias = preferences[Keys.activeAppIconAlias] ?: "default"
            val displayName = preferences[Keys.appDisplayName].orEmpty()
            val folders = preferences[Keys.musicFolders] ?: emptySet()
            val onboarding = (preferences[Keys.hasCompletedOnboarding] ?: false) ||
                folders.isNotEmpty() ||
                displayName.isNotBlank() ||
                alias != "default"
            return AppShellPreferences(
                appDisplayName = displayName,
                activeAppIconAlias = alias,
                customAppIconPath = customPath,
                useCustomAppIcon = (preferences[Keys.useCustomAppIcon] ?: false) && customPath != null,
                hasCompletedOnboarding = onboarding,
                youtubeLyricsTranslation = preferences[Keys.youtubeLyricsTranslation] ?: false,
                musicFolderUris = folders,
                selectedExperience = parseSelectedExperience(preferences),
            )
        }
    }
}

@Serializable
private data class SettingsBackupSnapshot(
    val selectedExperience: String = AppExperience.LYRUNE.id,
    val experienceUiPrefs: ExperienceUiPreferences = ExperienceUiPreferences(),
    val appDisplayName: String = "",
    val themeStyle: String = ThemeStyle.DYNAMIC_ART.name,
    val appearance: String = AppearanceMode.SYSTEM.name,
    val accentArgb: Long = 0xFFA78BFA,
    val secondaryArgb: Long = 0xFF38BDF8,
    val glassAlpha: Float = 0.16f,
    val cornerRadius: Float = 24f,
    val animationScale: Float = 1f,
    val visualQuality: String = VisualQuality.BALANCED.name,
    val cornerStyle: String = CornerStyle.BALANCED.name,
    val animationStyle: String = AnimationStyle.SMOOTH.name,
    val blurStrength: Float = 0.7f,
    val backgroundDim: Float = 0.55f,
    val backgroundArtwork: Boolean = true,
    val hapticFeedback: Boolean = true,
    val minimumDurationMs: Long = 15_000L,
    val downloadQuality: String = DownloadQuality.BEST_AVAILABLE.name,
    val youtubeLyricsTranslation: Boolean = false,
)

data class AppShellPreferences(
    val appDisplayName: String = "",
    val activeAppIconAlias: String = "default",
    val customAppIconPath: String? = null,
    val useCustomAppIcon: Boolean = false,
    val hasCompletedOnboarding: Boolean = false,
    val youtubeLyricsTranslation: Boolean = false,
    val musicFolderUris: Set<String> = emptySet(),
    val selectedExperience: AppExperience = AppExperience.LYRUNE,
)

data class QueueSnapshot(
    val uris: List<String> = emptyList(),
    val index: Int = 0,
    val positionMs: Long = 0,
)
