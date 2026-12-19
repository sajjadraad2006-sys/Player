package dev.auralis.studio.core.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

// ─────────────────────────────────────────────────────────────────────────────
// Audio DSP State & Signal Telemetry
// ─────────────────────────────────────────────────────────────────────────────

@Immutable
data class AudioDspState(
    val eqEnabled: Boolean = false,
    val bandLevelsDb: List<Float> = List(10) { 0f },
    val eqPresetName: String = "Flat",
    val tonePadX: Float = 0f,
    val tonePadY: Float = 0f,
    val bassBoostStrength: Int = 0,
    val reverbPreset: Int = 0,
    val loudnessGainMb: Int = 0,
    val loudnessNormalized: Boolean = false,
    val spatialEnabled: Boolean = false,
    val eightDEnabled: Boolean = false,
    val eightDSpeed: Float = 0.18f,
    val eightDDepth: Float = 0.75f,
    val eightDRoomWarmth: Float = 0.35f,
    val skipSilenceEnabled: Boolean = false,
    val crossfadeSeconds: Int = 0,
    val automixEnabled: Boolean = false,
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val balanceLR: Float = 0f,
    val sleepTimerRemainingMs: Long? = null,
    val sleepAfterCurrentTrack: Boolean = false,
    val audioSessionId: Int = 0,
    val outputRouteLabel: String = "Phone Speaker",
    val sampleRateHz: Int = 48_000,
    val bitDepth: Int = 16,
) {
    fun coerced(): AudioDspState = copy(
        bandLevelsDb = normalizedBands(bandLevelsDb),
        tonePadX = tonePadX.coerceIn(-1f, 1f),
        tonePadY = tonePadY.coerceIn(-1f, 1f),
        bassBoostStrength = bassBoostStrength.coerceIn(0, 1000),
        reverbPreset = reverbPreset.coerceIn(0, 6),
        loudnessGainMb = loudnessGainMb.coerceIn(0, 1500),
        eightDSpeed = eightDSpeed.coerceIn(0.05f, 0.8f),
        eightDDepth = eightDDepth.coerceIn(0f, 1f),
        eightDRoomWarmth = eightDRoomWarmth.coerceIn(0f, 1f),
        crossfadeSeconds = crossfadeSeconds.coerceIn(0, 15),
        speed = speed.coerceIn(0.25f, 3.0f),
        pitch = pitch.coerceIn(0.5f, 2.0f),
        balanceLR = balanceLR.coerceIn(-1f, 1f),
        sleepTimerRemainingMs = sleepTimerRemainingMs?.coerceAtLeast(0L),
        sampleRateHz = sampleRateHz.coerceAtLeast(8_000),
        bitDepth = bitDepth.coerceIn(8, 32),
    )

    companion object {
        val TEN_BAND_FREQUENCIES_HZ = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
        val SEVEN_BAND_FREQUENCIES_HZ = listOf(60, 150, 400, 1000, 2400, 6000, 15000)

        fun normalizedBands(raw: List<Float>): List<Float> {
            val targetCount = if (raw.size == 7) 7 else 10
            return if (raw.size == targetCount) {
                raw.map { it.coerceIn(-12f, 12f) }
            } else {
                List(10) { idx -> raw.getOrElse(idx) { 0f }.coerceIn(-12f, 12f) }
            }
        }
    }
}

@Immutable
data class DspEqPreset(
    val name: String,
    val bandLevelsDb: List<Float>,
)

@Immutable
data class AudioSignalPathStage(
    val stageName: String,
    val title: String,
    val detail: String,
    val isActive: Boolean = true,
    val isLosslessOrDirect: Boolean = false,
)

// ─────────────────────────────────────────────────────────────────────────────
// Listening Stats & Rewind Story Models
// ─────────────────────────────────────────────────────────────────────────────

@Immutable
enum class ListenerStage(val label: String, val description: String) {
    DISCOVERY("Discovery", "Exploring new tracks and building your sonic fingerprint"),
    FLOW("Flow", "Steady daily rotation with balanced favorites and fresh finds"),
    DEEP_FOCUS("Deep Focus", "High-consistency immersive listening across core artists"),
}

@Immutable
data class TrackPlayStat(
    val trackUri: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val artworkUri: String? = null,
    val playCount: Int = 0,
    val totalListenMs: Long = 0L,
    val lastPlayedAtMs: Long = 0L,
)

@Immutable
data class ArtistPlayStat(
    val artist: String,
    val playCount: Int = 0,
    val totalListenMs: Long = 0L,
    val trackCount: Int = 0,
    val artworkUri: String? = null,
)

@Immutable
data class AlbumPlayStat(
    val album: String,
    val artist: String,
    val playCount: Int = 0,
    val totalListenMs: Long = 0L,
    val artworkUri: String? = null,
)

@Immutable
data class PersonalRecordItem(
    val id: String,
    val title: String,
    val value: String,
    val subtitle: String = "",
)

@Immutable
@Serializable
data class ListeningEventRecord(
    val trackUri: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val artworkUri: String? = null,
    val playedAtMs: Long,
    val durationMs: Long,
    val moodTag: String = "",
)

@Immutable
data class ListeningStatsSummary(
    val totalListenMs: Long = 0L,
    val totalPlays: Int = 0,
    val uniqueTracks: Int = 0,
    val uniqueArtists: Int = 0,
    val consistencyScore: Int = 0,
    val listenerStage: ListenerStage = ListenerStage.DISCOVERY,
    val weeklyRhythm: List<Int> = List(7) { 0 },
    val weeklyRhythmLabels: List<String> = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"),
    val topTracks: List<TrackPlayStat> = emptyList(),
    val topArtists: List<ArtistPlayStat> = emptyList(),
    val topAlbums: List<AlbumPlayStat> = emptyList(),
    val personalRecords: List<PersonalRecordItem> = emptyList(),
    val recentEvents: List<ListeningEventRecord> = emptyList(),
)

@Immutable
enum class RewindSlideKind {
    TOTAL_MINUTES,
    TOP_TRACK,
    TOP_ARTIST,
    TOP_GENRE_MOOD,
    PEAK_DAY,
    LISTENER_PERSONA,
    SUMMARY_CARD,
}

@Immutable
data class RewindStorySlide(
    val kind: RewindSlideKind,
    val headline: String,
    val primaryMetric: String,
    val secondaryText: String,
    val accentHex: String,
    val backgroundHex: String,
    val artworkUri: String? = null,
    val highlights: List<String> = emptyList(),
)

// ─────────────────────────────────────────────────────────────────────────────
// Smart Playlists, Moods & Playlist Portability
// ─────────────────────────────────────────────────────────────────────────────

@Immutable
enum class SmartPlaylistKind(val defaultTitle: String, val subtitle: String) {
    MOST_PLAYED("Most Played", "Your heaviest rotation tracks"),
    RECENTLY_ADDED("Recently Added", "Fresh additions to your library"),
    FORGOTTEN_FAVORITES("Forgotten Favorites", "Loved tracks waiting for a replay"),
    LATE_NIGHT_CHILL("Late Night Chill", "Ambient, acoustic, and mellow cuts"),
    HIGH_ENERGY("High Energy", "Upbeat tracks, remixes, and club grooves"),
    OFFLINE_READY("Offline Ready", "Downloaded and local tracks playable anywhere"),
    ARTIST_SPOTLIGHT("Artist Spotlight", "Deep dive into your top artist"),
}

@Immutable
data class SmartPlaylistPreset(
    val kind: SmartPlaylistKind,
    val id: String,
    val title: String,
    val subtitle: String,
    val accentHex: String,
    val iconName: String,
    val trackCount: Int = 0,
    val tracks: List<Track> = emptyList(),
)

@Immutable
data class MoodGenreCard(
    val id: String,
    val title: String,
    val subtitle: String,
    val query: String,
    val accentHex: String,
    val secondaryHex: String,
    val keywords: List<String> = emptyList(),
)

@Immutable
enum class PlaylistPortabilityFormat {
    CSV,
    JSON,
    M3U,
    CSHARE,
}

@Immutable
@Serializable
data class PortableTrackEntry(
    val title: String,
    val artist: String,
    val album: String = "",
    val uri: String = "",
    val durationMs: Long = 0L,
    val isrc: String = "",
    val artworkUrl: String = "",
    val provider: String = "",
    val providerTrackId: String = "",
)

@Immutable
@Serializable
data class ExternalPlaylistBundle(
    val name: String,
    val description: String = "",
    val sourceFormat: String = "JSON",
    val tracks: List<PortableTrackEntry> = emptyList(),
    val settingsJson: String? = null,
    val shareCode: String? = null,
    val createdAtMs: Long = 0L,
)

// ─────────────────────────────────────────────────────────────────────────────
// Shared URL Inspection & Video Comments
// ─────────────────────────────────────────────────────────────────────────────

@Immutable
data class VideoCommentItem(
    val id: String,
    val author: String,
    val text: String,
    val publishedText: String = "",
    val likeCountText: String = "",
    val authorAvatarUrl: String = "",
)

@Immutable
data class SharedUrlResolution(
    val rawUrl: String,
    val provider: String = "unknown",
    val videoId: String? = null,
    val playlistId: String? = null,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val artworkUrl: String? = null,
    val durationMs: Long = 0L,
    val streamUrl: String? = null,
    val isPlaylist: Boolean = false,
    val errorMessage: String? = null,
)

// ─────────────────────────────────────────────────────────────────────────────
// Cross-Experience UI Customization Preferences
// ─────────────────────────────────────────────────────────────────────────────

@Immutable
@Serializable
enum class PlayerSurfaceMode {
    STANDARD,
    VINYL,
    LIQUID_ARC,
    RING,
    CASSETTE,
    SCROLLABLE,
}

@Immutable
@Serializable
enum class CubicPlayerSurface {
    STANDARD,
    LIQUID_ARC,
    RING,
    CASSETTE,
    SCROLLABLE,
}

@Immutable
@Serializable
enum class CubicSeekbarType {
    DEFAULT,
    WAVY,
    PIN_BAR,
    BODIED_BAR,
    AUDIO_BARS,
    THIN_BAR,
    COLORED_BAR,
    OCEAN,
}

@Immutable
@Serializable
enum class CubicAnimatedShader {
    NONE,
    ARTWORK_MESH,
    FLUID_WAVE,
    MESMERIZING_LENS,
    PURPLE_LIQUID,
    OIL_FLOW,
    GOLDEN_MAGMA,
    BLACK_CHERRY_COSMOS,
    BLURRED_COVER,
}

@Immutable
@Serializable
enum class CubicNavPosition {
    BOTTOM,
    SIDE_RAIL,
}

@Immutable
@Serializable
enum class LastWaveSeekbarStyle {
    DEFAULT,
    WAVY,
    WAVEFORM,
}

@Immutable
@Serializable
enum class LastWaveLyricsStyle {
    DEFAULT,
    FLOW,
    HALO,
    SWEPT,
}

@Immutable
@Serializable
enum class LastWaveNavMode {
    LIQUID_PILL,
    FLOATING_DOCK,
    CLASSIC_BAR,
}

@Immutable
@Serializable
data class ExperienceUiPreferences(
    val bitchordLiquidGlass: Boolean = true,
    val bitchordArtworkMesh: Boolean = true,
    val playerSurfaceMode: PlayerSurfaceMode = PlayerSurfaceMode.STANDARD,
    val seekbarStyle: String = "WavyRolling",
    val lyricsStyle: LastWaveLyricsStyle = LastWaveLyricsStyle.FLOW,
    val backdropStyle: String = "ArtworkMesh",
    val cubicPlayerSurface: CubicPlayerSurface = CubicPlayerSurface.STANDARD,
    val cubicSeekbarType: CubicSeekbarType = CubicSeekbarType.WAVY,
    val cubicAnimatedShader: CubicAnimatedShader = CubicAnimatedShader.ARTWORK_MESH,
    val cubicNavPosition: CubicNavPosition = CubicNavPosition.BOTTOM,
    val lastwaveSignatureTheme: Boolean = true,
    val lastwaveSeekbarStyle: LastWaveSeekbarStyle = LastWaveSeekbarStyle.WAVEFORM,
    val lastwaveLyricsStyle: LastWaveLyricsStyle = LastWaveLyricsStyle.FLOW,
    val lastwaveNavMode: LastWaveNavMode = LastWaveNavMode.LIQUID_PILL,
    val lastwaveFloatingOrb: Boolean = true,
    val lyricsFontScale: Float = 1.0f,
) {
    fun coerced(): ExperienceUiPreferences = copy(
        seekbarStyle = seekbarStyle.ifBlank { "WavyRolling" },
        backdropStyle = backdropStyle.ifBlank { "ArtworkMesh" },
        lyricsFontScale = lyricsFontScale.coerceIn(0.75f, 1.6f),
    )

    fun withUnifiedSurface(mode: PlayerSurfaceMode): ExperienceUiPreferences = copy(
        playerSurfaceMode = mode,
        cubicPlayerSurface = when (mode) {
            PlayerSurfaceMode.STANDARD -> CubicPlayerSurface.STANDARD
            PlayerSurfaceMode.VINYL, PlayerSurfaceMode.RING -> CubicPlayerSurface.RING
            PlayerSurfaceMode.LIQUID_ARC -> CubicPlayerSurface.LIQUID_ARC
            PlayerSurfaceMode.CASSETTE -> CubicPlayerSurface.CASSETTE
            PlayerSurfaceMode.SCROLLABLE -> CubicPlayerSurface.SCROLLABLE
        },
    )

    fun withUnifiedSeekbar(styleName: String): ExperienceUiPreferences {
        val safeName = styleName.ifBlank { "WavyRolling" }
        val mappedCubic = when (safeName) {
            "ThinCapsule" -> CubicSeekbarType.THIN_BAR
            "WavyRolling" -> CubicSeekbarType.WAVY
            "LiquidWaveform", "Ocean" -> CubicSeekbarType.OCEAN
            "PinBar" -> CubicSeekbarType.PIN_BAR
            "BodiedBar" -> CubicSeekbarType.BODIED_BAR
            "AudioBars" -> CubicSeekbarType.AUDIO_BARS
            "ColoredBar" -> CubicSeekbarType.COLORED_BAR
            else -> CubicSeekbarType.DEFAULT
        }
        val mappedLastWave = when (safeName) {
            "WavyRolling", "Ocean" -> LastWaveSeekbarStyle.WAVY
            "LiquidWaveform", "AudioBars", "ColoredBar" -> LastWaveSeekbarStyle.WAVEFORM
            else -> LastWaveSeekbarStyle.DEFAULT
        }
        return copy(
            seekbarStyle = safeName,
            cubicSeekbarType = mappedCubic,
            lastwaveSeekbarStyle = mappedLastWave,
        )
    }

    fun withUnifiedLyrics(style: LastWaveLyricsStyle): ExperienceUiPreferences = copy(
        lyricsStyle = style,
        lastwaveLyricsStyle = style,
    )

    fun withUnifiedBackdrop(styleName: String): ExperienceUiPreferences {
        val safeName = styleName.ifBlank { "ArtworkMesh" }
        val mappedShader = when (safeName) {
            "ArtworkMesh" -> CubicAnimatedShader.ARTWORK_MESH
            "FluidWave" -> CubicAnimatedShader.FLUID_WAVE
            "MesmerizingLens" -> CubicAnimatedShader.MESMERIZING_LENS
            "PurpleLiquid" -> CubicAnimatedShader.PURPLE_LIQUID
            "OilFlow" -> CubicAnimatedShader.OIL_FLOW
            "GoldenMagma" -> CubicAnimatedShader.GOLDEN_MAGMA
            "BlackCherryCosmos" -> CubicAnimatedShader.BLACK_CHERRY_COSMOS
            "BlurredCover" -> CubicAnimatedShader.BLURRED_COVER
            else -> CubicAnimatedShader.ARTWORK_MESH
        }
        return copy(
            backdropStyle = safeName,
            cubicAnimatedShader = mappedShader,
        )
    }
}
