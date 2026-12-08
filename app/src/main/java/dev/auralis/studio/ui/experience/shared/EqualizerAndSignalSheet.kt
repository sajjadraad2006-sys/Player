package dev.auralis.studio.ui.experience.shared

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import dev.auralis.studio.core.model.Track
import dev.auralis.studio.online.UnifiedTrack
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

// ── Pure-Kotlin State Models ──────────────────────────────────────────────────

enum class EqPanelTab(val label: String) {
    TONE_PAD("Tone Pad"),
    GRAPHIC_EQ("Graphic EQ"),
    DSP_PLAYBACK("DSP & Timer"),
}

enum class ReverbPresetOption(val label: String) {
    NONE("None"),
    SMALL_ROOM("Small Room"),
    MEDIUM_HALL("Medium Hall"),
    LARGE_HALL("Large Hall"),
    PLATE("Plate"),
    CATHEDRAL("Cathedral"),
}

@Immutable
data class EqPresetOption(
    val id: String,
    val name: String,
    val bandsDb: List<Float>,
) {
    companion object {
        val BuiltIn = listOf(
            EqPresetOption("flat", "Flat", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
            EqPresetOption("bass_boost", "Bass Boost", listOf(6.5f, 5.2f, 3.8f, 1.8f, 0f, -0.5f, 0f, 0.8f, 1.2f, 1f)),
            EqPresetOption("vocal", "Vocal Clarity", listOf(-2f, -1.5f, 0f, 2f, 4.5f, 5f, 3.5f, 1.5f, 0.5f, 0f)),
            EqPresetOption("electronic", "Electronic", listOf(5f, 4.2f, 1.5f, -1f, -2f, 0.5f, 2.5f, 4f, 5f, 4.5f)),
            EqPresetOption("rock", "Rock", listOf(4.5f, 3.2f, 1.5f, -1.5f, -2f, 0.8f, 2.8f, 4f, 4.5f, 3.8f)),
            EqPresetOption("acoustic", "Acoustic", listOf(2.5f, 2f, 1f, 0.5f, 1.5f, 2f, 2.5f, 2.8f, 2.2f, 1.5f)),
            EqPresetOption("jazz", "Jazz", listOf(3f, 2f, 1f, 1.5f, -1f, -1f, 0.5f, 2f, 3f, 2.5f)),
            EqPresetOption("late_night", "Late Night", listOf(2.5f, 2f, 1f, 0.5f, 0f, 0.5f, 1f, 1.5f, -1f, -2f)),
        )
    }
}

@Immutable
data class EqualizerControlState(
    val enabled: Boolean = true,
    val bandCount: Int = 10, // Supports 7 or 10
    val bandsDb: List<Float> = List(10) { 0f },
    val activePresetId: String = "flat",
    val tonePadX: Int = 0, // -5..+5 Tilt
    val tonePadY: Int = 0, // -5..+5 Contour
    val tonePadFocused: Boolean = false,
    val bassBoost: Float = 0f, // 0f..1f
    val reverbPreset: ReverbPresetOption = ReverbPresetOption.NONE,
    val loudness: Float = 0f, // 0f..1f
    val balance: Float = 0f, // -1f..+1f
    val speed: Float = 1f, // 0.25f..3.0f
    val pitchSemitones: Float = 0f, // -12f..+12f
    val crossfadeSeconds: Float = 0f, // 0f..12f
    val skipSilence: Boolean = false,
    val sleepTimerMinutes: Int? = null,
    val sleepAfterCurrentTrack: Boolean = false,
    val eightDEnabled: Boolean = false,
    val eightDSpeedHz: Float = 0.18f, // 0.05f..0.80f
    val eightDDepth: Float = 0.75f, // 0f..1f
    val eightDRoomWarmth: Float = 0.45f, // 0f..1f
)

enum class SignalVerdict(val label: String, val subtitle: String) {
    BIT_PERFECT("BIT-PERFECT", "Native sample rate and bit depth preserved end-to-end."),
    DIRECT("DIRECT HAL", "Hardware direct path active with minimal mixer resampling."),
    ENHANCED("DSP ENHANCED", "Studio EQ and spatial processing active in 32-bit float."),
    RESAMPLED("MIXER RESAMPLED", "Android AudioTrack resampler active for compatibility."),
}

@Immutable
data class SignalPathSnapshot(
    val verdict: SignalVerdict = SignalVerdict.ENHANCED,
    val sourceCodec: String = "FLAC Lossless",
    val sourceSampleRateHz: Int = 48000,
    val sourceBitDepth: Int = 24,
    val sourceBitrateKbps: Int = 1411,
    val decoderName: String = "FFmpeg / Media3 PCM Float",
    val decoderFormat: String = "32-bit Float PCM",
    val dspEnabled: Boolean = true,
    val dspSummary: String = "10-Band EQ + Limiter",
    val dspBufferFrames: Int = 2400,
    val outputLatencyMs: Int = 24,
    val volumeMode: String = "32-bit Digital Attenuator",
    val normalizationDb: Float = 0.0f,
    val preampDb: Float = 0.0f,
    val outputDevice: String = "Phone Speaker / Wired DAC",
    val outputSampleRateHz: Int = 48000,
    val outputBitDepth: Int = 24,
)

enum class CrossfaderCurve(val label: String) {
    SMOOTH("Smooth"),
    DIP("Dip"),
    CUT("Sharp Cut"),
}

@Immutable
data class DjDeckState(
    val label: String,
    val title: String,
    val artist: String,
    val artworkUri: String? = null,
    val bpm: Float = 122f,
    val progress: Float = 0.35f,
    val isPlaying: Boolean = true,
    val lowGain: Float = 0.5f, // 0f..1f (0.5 = 0dB)
    val midGain: Float = 0.5f,
    val highGain: Float = 0.5f,
    val volume: Float = 1.0f, // 0f..1f
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
)

@Immutable
data class DualDeckMixState(
    val deckA: DjDeckState = DjDeckState(label = "DECK A", title = "Midnight Signal", artist = "Auralis", bpm = 124f, progress = 0.72f, isPlaying = true),
    val deckB: DjDeckState = DjDeckState(label = "DECK B", title = "Neon Horizon", artist = "Studio Mix", bpm = 124f, progress = 0.18f, isPlaying = false),
    val crossfader: Float = 0.5f, // 0f = Full A, 1f = Full B
    val curve: CrossfaderCurve = CrossfaderCurve.SMOOTH,
    val syncLocked: Boolean = true,
    val deckBLoading: Boolean = false,
    val deckBError: String? = null,
    val deckAVolume: Float = 1.0f,
    val deckBVolume: Float = 1.0f,
)

// ── 1. Equalizer, Tone Pad & DSP Sheet ────────────────────────────────────────

@Composable
fun EqualizerAndSignalDialog(
    state: EqualizerControlState,
    onStateChange: (EqualizerControlState) -> Unit,
    onOpenSignalPath: (() -> Unit)? = null,
    onOpenDualDeck: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 760.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
        ) {
            EqualizerAndEffectsContent(
                state = state,
                onStateChange = onStateChange,
                onOpenSignalPath = onOpenSignalPath,
                onOpenDualDeck = onOpenDualDeck,
                onDismiss = onDismiss,
            )
        }
    }
}

@Composable
fun EqualizerAndEffectsContent(
    state: EqualizerControlState,
    onStateChange: (EqualizerControlState) -> Unit,
    modifier: Modifier = Modifier,
    onOpenSignalPath: (() -> Unit)? = null,
    onOpenDualDeck: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
) {
    var activeTab by remember { mutableStateOf(EqPanelTab.GRAPHIC_EQ) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Sound Engine & EQ",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (state.enabled) "DSP Active · ${state.bandCount}-Band" else "Bypassed (Pure Output)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = state.enabled,
                onCheckedChange = { onStateChange(state.copy(enabled = it)) },
            )
            if (onDismiss != null) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }
        }

        // Quick Tools Row (Signal Path / Dual Deck)
        if (onOpenSignalPath != null || onOpenDualDeck != null) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onOpenSignalPath != null) {
                    Surface(
                        onClick = onOpenSignalPath,
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(Icons.Rounded.Sensors, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(6.dp))
                            Text("Signal Path", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                if (onOpenDualDeck != null) {
                    Surface(
                        onClick = onOpenDualDeck,
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(Icons.Rounded.Album, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(6.dp))
                            Text("Dual-Deck Mix", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Tab Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            EqPanelTab.entries.forEach { tab ->
                val selected = activeTab == tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .clickable { activeTab = tab }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        val contentAlpha by animateFloatAsState(if (state.enabled) 1f else 0.42f, tween(200), label = "eqContentAlpha")
        Column(modifier = Modifier.graphicsLayer { alpha = contentAlpha }) {
            when (activeTab) {
                EqPanelTab.TONE_PAD -> {
                    DynamicTonePadSection(
                        x = state.tonePadX,
                        y = state.tonePadY,
                        focused = state.tonePadFocused,
                        enabled = state.enabled,
                        onToneChange = { nx, ny ->
                            val synthesized = synthesizeTonePadBands(nx, ny, state.tonePadFocused, state.bandCount)
                            onStateChange(
                                state.copy(
                                    tonePadX = nx,
                                    tonePadY = ny,
                                    bandsDb = synthesized,
                                    activePresetId = "custom",
                                )
                            )
                        },
                        onFocusedChange = { focused ->
                            val synthesized = synthesizeTonePadBands(state.tonePadX, state.tonePadY, focused, state.bandCount)
                            onStateChange(
                                state.copy(
                                    tonePadFocused = focused,
                                    bandsDb = synthesized,
                                    activePresetId = "custom",
                                )
                            )
                        },
                        onReset = {
                            onStateChange(
                                state.copy(
                                    tonePadX = 0,
                                    tonePadY = 0,
                                    bandsDb = List(10) { 0f },
                                    activePresetId = "flat",
                                )
                            )
                        },
                    )
                }

                EqPanelTab.GRAPHIC_EQ -> {
                    GraphicEqSection(
                        state = state,
                        onStateChange = onStateChange,
                    )
                }

                EqPanelTab.DSP_PLAYBACK -> {
                    DspAndPlaybackSection(
                        state = state,
                        onStateChange = onStateChange,
                    )
                }
            }
        }
    }
}

@Composable
private fun DynamicTonePadSection(
    x: Int,
    y: Int,
    focused: Boolean,
    enabled: Boolean,
    onToneChange: (Int, Int) -> Unit,
    onFocusedChange: (Boolean) -> Unit,
    onReset: () -> Unit,
) {
    val steps = 5 // -5..+5 => 11x11 dot grid!
    val columns = steps * 2
    val dotColor = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    val puckColor = MaterialTheme.colorScheme.onPrimary

    val latestX by rememberUpdatedState(x)
    val latestY by rememberUpdatedState(y)
    val currentOnChange by rememberUpdatedState(onToneChange)

    val animX by animateFloatAsState(x.toFloat(), spring(0.75f, Spring.StiffnessHigh), label = "toneX")
    val animY by animateFloatAsState(y.toFloat(), spring(0.75f, Spring.StiffnessHigh), label = "toneY")

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("11×11 Dynamic Tone Pad", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = onReset, enabled = enabled) {
                    Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Center")
                }
            }
            Text(
                text = "Drag horizontally for Warm ↔ Bright tilt, vertically for Vocal Contour.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .pointerInput(enabled) {
                        if (!enabled) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            var lastX = latestX
                            var lastY = latestY
                            val insetPx = 18.dp.toPx()

                            fun report(offset: Offset) {
                                val sz = size.toSize()
                                val uw = (sz.width - insetPx * 2f).coerceAtLeast(1f)
                                val uh = (sz.height - insetPx * 2f).coerceAtLeast(1f)
                                val fx = ((offset.x - insetPx) / uw).coerceIn(0f, 1f)
                                val fy = ((offset.y - insetPx) / uh).coerceIn(0f, 1f)
                                val nx = (fx * columns).roundToInt() - steps
                                val ny = steps - (fy * columns).roundToInt()
                                if (nx != lastX || ny != lastY) {
                                    lastX = nx
                                    lastY = ny
                                    currentOnChange(nx, ny)
                                }
                            }
                            report(down.position)
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) {
                                    ch.consume()
                                    break
                                }
                                if (ch.positionChanged()) {
                                    ch.consume()
                                    report(ch.position)
                                }
                            }
                        }
                    }
            ) {
                val inset = 18.dp.toPx()
                val uw = size.width - inset * 2f
                val uh = size.height - inset * 2f
                val dotRadius = 2.6.dp.toPx()

                for (col in 0..columns) {
                    for (row in 0..columns) {
                        val onAxis = col == steps || row == steps
                        drawCircle(
                            color = if (onAxis) accent.copy(alpha = 0.52f) else dotColor.copy(alpha = 0.28f),
                            radius = if (onAxis) dotRadius * 1.25f else dotRadius,
                            center = Offset(inset + uw * col / columns, inset + uh * row / columns),
                        )
                    }
                }

                val puckCenter = Offset(
                    x = inset + uw * (animX + steps) / columns,
                    y = inset + uh * (steps - animY) / columns,
                )
                drawCircle(accent.copy(alpha = 0.26f), 20.dp.toPx(), puckCenter)
                drawCircle(accent, 13.dp.toPx(), puckCenter)
                drawCircle(puckColor, 5.dp.toPx(), puckCenter)
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                ToneMetricPill("Tilt (X)", if (x > 0) "+$x" else "$x")
                ToneMetricPill("Contour (Y)", if (y > 0) "+$y" else "$y")
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = !focused,
                    onClick = { if (enabled) onFocusedChange(false) },
                    label = { Text("Broad Shape") },
                    modifier = Modifier.weight(1f),
                )
                FilterChip(
                    selected = focused,
                    onClick = { if (enabled) onFocusedChange(true) },
                    label = { Text("Focused Q") },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ToneMetricPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun GraphicEqSection(
    state: EqualizerControlState,
    onStateChange: (EqualizerControlState) -> Unit,
) {
    val activeCount = if (state.bandCount == 7) 7 else 10
    val labels = if (activeCount == 7) {
        listOf("60", "170", "400", "1k", "2.4k", "6k", "14k")
    } else {
        listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
    }
    val shownBands = remember(state.bandsDb, activeCount) {
        if (activeCount == 7) {
            listOf(
                state.bandsDb.getOrElse(1) { 0f },
                state.bandsDb.getOrElse(2) { 0f },
                state.bandsDb.getOrElse(4) { 0f },
                state.bandsDb.getOrElse(5) { 0f },
                state.bandsDb.getOrElse(6) { 0f },
                state.bandsDb.getOrElse(7) { 0f },
                state.bandsDb.getOrElse(9) { 0f },
            )
        } else {
            List(10) { i -> state.bandsDb.getOrElse(i) { 0f } }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Band count & Reset row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(7, 10).forEach { count ->
                    FilterChip(
                        selected = activeCount == count,
                        onClick = { if (state.enabled) onStateChange(state.copy(bandCount = count)) },
                        label = { Text("$count-Band") },
                    )
                }
            }
            TextButton(
                enabled = state.enabled,
                onClick = {
                    onStateChange(state.copy(bandsDb = List(10) { 0f }, activePresetId = "flat"))
                },
            ) {
                Text("Flatten")
            }
        }

        // Preset strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EqPresetOption.BuiltIn.forEach { preset ->
                val selected = state.activePresetId == preset.id
                FilterChip(
                    selected = selected,
                    onClick = {
                        if (state.enabled) {
                            onStateChange(state.copy(bandsDb = preset.bandsDb, activePresetId = preset.id))
                        }
                    },
                    label = { Text(preset.name) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
            }
        }

        // Bezier Frequency Response Curve
        BezierEqResponseCurve(
            bandsDb = shownBands,
            accentColor = MaterialTheme.colorScheme.primary,
            secondaryColor = MaterialTheme.colorScheme.secondary,
            modifier = Modifier
                .fillMaxWidth()
                .height(106.dp),
        )

        // Interactive Vertical Faders
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(185.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            shownBands.forEachIndexed { idx, db ->
                VerticalEqFader(
                    label = labels[idx],
                    db = db,
                    enabled = state.enabled,
                    accent = MaterialTheme.colorScheme.primary,
                    onDbChange = { newDb ->
                        val updated = state.bandsDb.toMutableList()
                        while (updated.size < 10) updated.add(0f)
                        if (activeCount == 7) {
                            val mapIdx = listOf(1, 2, 4, 5, 6, 7, 9)[idx]
                            updated[mapIdx] = newDb
                        } else {
                            updated[idx] = newDb
                        }
                        onStateChange(state.copy(bandsDb = updated, activePresetId = "custom"))
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun BezierEqResponseCurve(
    bandsDb: List<Float>,
    accentColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier,
) {
    val curvePath = remember { Path() }
    val fillPath = remember { Path() }

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
    ) {
        val w = size.width
        val h = size.height
        val padX = 14.dp.toPx()
        val padY = 14.dp.toPx()
        val usableW = (w - padX * 2f).coerceAtLeast(1f)
        val usableH = (h - padY * 2f).coerceAtLeast(1f)
        val midY = h / 2f

        // Grid hairlines (+6, 0, -6 dB)
        listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
            val y = padY + usableH * frac
            drawLine(
                color = Color.White.copy(alpha = if (frac == 0.5f) 0.16f else 0.07f),
                start = Offset(padX, y),
                end = Offset(w - padX, y),
                strokeWidth = 1.dp.toPx(),
            )
        }

        if (bandsDb.isEmpty()) return@Canvas
        val points = bandsDb.mapIndexed { i, db ->
            val x = if (bandsDb.size == 1) w / 2f else padX + usableW * (i.toFloat() / (bandsDb.size - 1))
            val normalized = ((-db.coerceIn(-12f, 12f) + 12f) / 24f)
            val y = padY + usableH * normalized
            Offset(x, y)
        }

        curvePath.reset()
        fillPath.reset()
        curvePath.moveTo(points.first().x, points.first().y)
        fillPath.moveTo(points.first().x, h)
        fillPath.lineTo(points.first().x, points.first().y)

        for (i in 0 until points.lastIndex) {
            val p0 = points[i]
            val p1 = points[i + 1]
            val cx = (p0.x + p1.x) / 2f
            curvePath.cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            fillPath.cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
        }
        fillPath.lineTo(points.last().x, h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(accentColor.copy(alpha = 0.34f), secondaryColor.copy(alpha = 0.04f)),
            ),
        )
        drawPath(
            path = curvePath,
            brush = Brush.horizontalGradient(listOf(accentColor, secondaryColor)),
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        points.forEach { pt ->
            drawCircle(accentColor, radius = 3.2.dp.toPx(), center = pt)
        }
        drawLine(Color.White.copy(alpha = 0.08f), Offset(0f, midY), Offset(w, midY), 1f)
    }
}

@Composable
private fun VerticalEqFader(
    label: String,
    db: Float,
    enabled: Boolean,
    accent: Color,
    onDbChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestOnChange by rememberUpdatedState(onDbChange)
    Column(
        modifier = modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = String.format(Locale.US, "%+.0f", db),
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = if (abs(db) > 0.4f) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold,
        )
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        fun updateAt(y: Float) {
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val frac = (1f - (y / h)).coerceIn(0f, 1f)
                            val mapped = ((frac * 24f - 12f) * 2f).roundToInt() / 2f
                            latestOnChange(mapped.coerceIn(-12f, 12f))
                        }
                        updateAt(down.position.y)
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) {
                                ch.consume()
                                break
                            }
                            if (ch.positionChanged()) {
                                ch.consume()
                                updateAt(ch.position.y)
                            }
                        }
                    }
                }
        ) {
            val cx = size.width / 2f
            val padY = 8.dp.toPx()
            val trackH = (size.height - padY * 2f).coerceAtLeast(1f)
            val centerY = padY + trackH / 2f
            val frac = ((db.coerceIn(-12f, 12f) + 12f) / 24f)
            val thumbY = padY + trackH * (1f - frac)

            drawLine(
                color = Color.White.copy(alpha = 0.14f),
                start = Offset(cx, padY),
                end = Offset(cx, padY + trackH),
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = accent,
                start = Offset(cx, centerY),
                end = Offset(cx, thumbY),
                strokeWidth = 4.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawCircle(Color.White, radius = 6.5.dp.toPx(), center = Offset(cx, thumbY))
            drawCircle(accent, radius = 4.dp.toPx(), center = Offset(cx, thumbY))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun DspAndPlaybackSection(
    state: EqualizerControlState,
    onStateChange: (EqualizerControlState) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 8D Spatial Studio
        EightDSpatialStudioCard(
            state = state,
            onStateChange = onStateChange,
        )

        // Bass Boost, Loudness, Balance
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LabeledSliderRow(
                    title = "Bass Boost",
                    valueLabel = "${(state.bassBoost * 100).roundToInt()}%",
                    value = state.bassBoost,
                    valueRange = 0f..1f,
                    enabled = state.enabled,
                    onValueChange = { onStateChange(state.copy(bassBoost = it)) },
                )
                LabeledSliderRow(
                    title = "Loudness Enhancer",
                    valueLabel = "${(state.loudness * 100).roundToInt()}%",
                    value = state.loudness,
                    valueRange = 0f..1f,
                    enabled = state.enabled,
                    onValueChange = { onStateChange(state.copy(loudness = it)) },
                )
                LabeledSliderRow(
                    title = "L / R Balance",
                    valueLabel = when {
                        state.balance < -0.05f -> "L ${(-state.balance * 100).roundToInt()}%"
                        state.balance > 0.05f -> "R ${(state.balance * 100).roundToInt()}%"
                        else -> "Center"
                    },
                    value = state.balance,
                    valueRange = -1f..1f,
                    enabled = state.enabled,
                    onValueChange = { onStateChange(state.copy(balance = if (abs(it) < 0.05f) 0f else it)) },
                )
            }
        }

        // Preset Reverb
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Preset Reverb", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReverbPresetOption.entries.forEach { preset ->
                        FilterChip(
                            selected = state.reverbPreset == preset,
                            onClick = { if (state.enabled) onStateChange(state.copy(reverbPreset = preset)) },
                            label = { Text(preset.label) },
                        )
                    }
                }
            }
        }

        // Speed (0.25x - 3.0x), Pitch, Crossfade & Skip Silence
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LabeledSliderRow(
                    title = "Playback Speed",
                    valueLabel = String.format(Locale.US, "%.2fx", state.speed),
                    value = state.speed,
                    valueRange = 0.25f..3.0f,
                    enabled = state.enabled,
                    onValueChange = { onStateChange(state.copy(speed = (it * 20).roundToInt() / 20f)) },
                )
                LabeledSliderRow(
                    title = "Pitch Shift",
                    valueLabel = String.format(Locale.US, "%+.1f st", state.pitchSemitones),
                    value = state.pitchSemitones,
                    valueRange = -12f..12f,
                    enabled = state.enabled,
                    onValueChange = { onStateChange(state.copy(pitchSemitones = (it * 2).roundToInt() / 2f)) },
                )
                LabeledSliderRow(
                    title = "Crossfade",
                    valueLabel = if (state.crossfadeSeconds < 0.5f) "Off" else "${state.crossfadeSeconds.roundToInt()}s",
                    value = state.crossfadeSeconds,
                    valueRange = 0f..12f,
                    enabled = true,
                    onValueChange = { onStateChange(state.copy(crossfadeSeconds = it.roundToInt().toFloat())) },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("Skip Silence", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("Trim dead air between intros and outros", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = state.skipSilence,
                        onCheckedChange = { onStateChange(state.copy(skipSilence = it)) },
                    )
                }
            }
        }

        // Sleep Timer
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Timer, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sleep Timer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val options = listOf<Int?>(null, 15, 30, 45, 60)
                    options.forEach { mins ->
                        val selected = !state.sleepAfterCurrentTrack && state.sleepTimerMinutes == mins
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onStateChange(state.copy(sleepTimerMinutes = mins, sleepAfterCurrentTrack = false))
                            },
                            label = { Text(mins?.let { "${it}m" } ?: "Off") },
                        )
                    }
                    FilterChip(
                        selected = state.sleepAfterCurrentTrack,
                        onClick = {
                            onStateChange(
                                state.copy(
                                    sleepTimerMinutes = null,
                                    sleepAfterCurrentTrack = !state.sleepAfterCurrentTrack,
                                )
                            )
                        },
                        label = { Text("End of Track") },
                    )
                }
            }
        }
    }
}

@Composable
private fun EightDSpatialStudioCard(
    state: EqualizerControlState,
    onStateChange: (EqualizerControlState) -> Unit,
) {
    val speedZone = when {
        state.eightDSpeedHz < 0.16f -> "Slow"
        state.eightDSpeedHz <= 0.40f -> "Hypnotic"
        else -> "Fast"
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (state.eightDEnabled) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                },
                shape = RoundedCornerShape(20.dp),
            ),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Headphones,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "8D Spatial Studio",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Binaural ITD + Mono Bass Anchor",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Switch(
                    checked = state.eightDEnabled,
                    onCheckedChange = { onStateChange(state.copy(eightDEnabled = it)) },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                ) {
                    Text(
                        text = "Binaural ITD + Mono Bass Anchor",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                ) {
                    Text(
                        text = speedZone,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            LabeledSliderRow(
                title = "Rotation Speed",
                valueLabel = String.format(Locale.US, "%.2f Hz · %s", state.eightDSpeedHz, speedZone),
                value = state.eightDSpeedHz.coerceIn(0.05f, 0.80f),
                valueRange = 0.05f..0.80f,
                enabled = state.eightDEnabled,
                onValueChange = {
                    val snapped = ((it * 100f).roundToInt() / 100f).coerceIn(0.05f, 0.80f)
                    onStateChange(state.copy(eightDSpeedHz = snapped))
                },
            )
            LabeledSliderRow(
                title = "Spatial Depth",
                valueLabel = "${(state.eightDDepth.coerceIn(0f, 1f) * 100).roundToInt()}%",
                value = state.eightDDepth.coerceIn(0f, 1f),
                valueRange = 0f..1f,
                enabled = state.eightDEnabled,
                onValueChange = { onStateChange(state.copy(eightDDepth = it.coerceIn(0f, 1f))) },
            )
            LabeledSliderRow(
                title = "Room Warmth",
                valueLabel = "${(state.eightDRoomWarmth.coerceIn(0f, 1f) * 100).roundToInt()}%",
                value = state.eightDRoomWarmth.coerceIn(0f, 1f),
                valueRange = 0f..1f,
                enabled = state.eightDEnabled,
                onValueChange = { onStateChange(state.copy(eightDRoomWarmth = it.coerceIn(0f, 1f))) },
            )
        }
    }
}

@Composable
private fun LabeledSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(valueLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
            ),
        )
    }
}

// ── 2. Signal Path Dialog (BitChord / LastWave 5-stage pipeline) ──────────────

@Composable
fun SignalPathDialog(
    snapshot: SignalPathSnapshot,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Signal Path",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    SignalVerdictBadge(snapshot.verdict)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = snapshot.verdict.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))

                val srcRateKHz = formatSampleRateKHz(snapshot.sourceSampleRateHz)
                val outRateKHz = formatSampleRateKHz(snapshot.outputSampleRateHz)

                // Stage 1: Source
                SignalPipelineStage(
                    stageNumber = "1",
                    title = "Source",
                    icon = Icons.Rounded.Album,
                    badge = if (snapshot.sourceBitDepth >= 24) "HI-RES" else "LOSSLESS",
                    isLast = false,
                ) {
                    Text(snapshot.sourceCodec, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "$srcRateKHz · ${snapshot.sourceBitDepth}-bit · ${snapshot.sourceBitrateKbps} kbps",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Stage 2: Decoder
                SignalPipelineStage(
                    stageNumber = "2",
                    title = "Decoder",
                    icon = Icons.Rounded.GraphicEq,
                    badge = null,
                    isLast = false,
                ) {
                    Text(snapshot.decoderName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(snapshot.decoderFormat, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                // Stage 3: DSP / EQ
                SignalPipelineStage(
                    stageNumber = "3",
                    title = "DSP & Equalizer",
                    icon = Icons.Rounded.Tune,
                    badge = if (snapshot.dspEnabled) "ACTIVE" else "BYPASS",
                    isLast = false,
                ) {
                    Text(snapshot.dspSummary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Buffer: ${snapshot.dspBufferFrames} frames · Latency: ${snapshot.outputLatencyMs} ms",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Stage 4: Volume & Normalization
                SignalPipelineStage(
                    stageNumber = "4",
                    title = "Volume & Normalization",
                    icon = Icons.Rounded.VolumeUp,
                    badge = null,
                    isLast = false,
                ) {
                    Text(snapshot.volumeMode, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        String.format(Locale.US, "Preamp %+.1f dB · Gain %+.1f dB", snapshot.preampDb, snapshot.normalizationDb),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Stage 5: Output DAC / Speaker
                SignalPipelineStage(
                    stageNumber = "5",
                    title = "Output DAC / Speaker",
                    icon = Icons.Rounded.Speaker,
                    badge = outRateKHz,
                    isLast = true,
                ) {
                    Text(snapshot.outputDevice, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "$outRateKHz · ${snapshot.outputBitDepth}-bit Hardware Sink",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

@Composable
private fun SignalVerdictBadge(verdict: SignalVerdict) {
    val bg = when (verdict) {
        SignalVerdict.BIT_PERFECT -> Color(0xFF10B981).copy(alpha = 0.20f)
        SignalVerdict.DIRECT -> Color(0xFF38BDF8).copy(alpha = 0.20f)
        SignalVerdict.ENHANCED -> MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
        SignalVerdict.RESAMPLED -> Color(0xFFF59E0B).copy(alpha = 0.20f)
    }
    val fg = when (verdict) {
        SignalVerdict.BIT_PERFECT -> Color(0xFF34D399)
        SignalVerdict.DIRECT -> Color(0xFF38BDF8)
        SignalVerdict.ENHANCED -> MaterialTheme.colorScheme.primary
        SignalVerdict.RESAMPLED -> Color(0xFFFBBF24)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = verdict.label,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
        )
    }
}

@Composable
private fun SignalPipelineStage(
    stageNumber: String,
    title: String,
    icon: ImageVector,
    badge: String?,
    isLast: Boolean,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(34.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(15.dp))
            }
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.32f))
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (isLast) 4.dp else 14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "$stageNumber. $title",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (badge != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(badge, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(3.dp))
            content()
        }
    }
}

// ── 3. Dual-Deck Mix Sheet (BitChord / LastWave DJ Crossfade Deck) ────────────

@Composable
fun DualDeckMixSheet(
    state: DualDeckMixState,
    onStateChange: (DualDeckMixState) -> Unit,
    onToggleDeckAPlay: (() -> Unit)? = null,
    onToggleDeckBPlay: (() -> Unit)? = null,
    availableTracks: List<Track> = emptyList(),
    onlineTracks: List<UnifiedTrack> = emptyList(),
    onSelectDeckBTrack: ((Track) -> Unit)? = null,
    onSelectDeckBOnlineTrack: ((UnifiedTrack) -> Unit)? = null,
    onSeekDeckA: ((Float) -> Unit)? = null,
    onSeekDeckB: ((Float) -> Unit)? = null,
    onDeckAVolumeChange: ((Float) -> Unit)? = null,
    onDeckBVolumeChange: ((Float) -> Unit)? = null,
    onCrossfaderChange: ((Float) -> Unit)? = null,
    onStopDeckB: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var showDeckBPicker by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 780.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Equalizer, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Dual-Deck Automix Console", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (state.syncLocked) "Beatgrid Sync Locked" else "Free Tempo Blend",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilterChip(
                        selected = state.syncLocked,
                        onClick = { onStateChange(state.copy(syncLocked = !state.syncLocked)) },
                        label = { Text("SYNC") },
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Stacked Dual-Deck Waveforms
                DualDeckWaveformVisualizer(
                    deckA = state.deckA,
                    deckB = state.deckB,
                    crossfader = state.crossfader,
                    colorA = Color(0xFF38BDF8),
                    colorB = Color(0xFFEC4899),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp),
                )

                Spacer(Modifier.height(12.dp))

                // Deck B Loader & Status Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = { showDeckBPicker = !showDeckBPicker },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFEC4899),
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.LibraryMusic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (showDeckBPicker) "Hide Deck B Picker" else "Load Track into Deck B",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (onStopDeckB != null) {
                        OutlinedButton(
                            onClick = {
                                onStopDeckB()
                                onStateChange(
                                    state.copy(
                                        deckB = state.deckB.copy(isPlaying = false, progress = 0f, positionMs = 0L),
                                    ),
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = "Stop Deck B", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (state.deckBLoading) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFEC4899).copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFFEC4899),
                            )
                            Text(
                                text = "Resolving and buffering Deck B stream...",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                if (!state.deckBError.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = state.deckBError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }

                AnimatedVisibility(visible = showDeckBPicker) {
                    Column {
                        Spacer(Modifier.height(10.dp))
                        DeckBTrackPickerPanel(
                            availableTracks = availableTracks,
                            onlineTracks = onlineTracks,
                            onSelectLocal = { track ->
                                onSelectDeckBTrack?.invoke(track)
                                onStateChange(
                                    state.copy(
                                        deckB = state.deckB.copy(
                                            title = track.title,
                                            artist = track.artist,
                                            artworkUri = track.artworkUri,
                                            durationMs = track.durationMs,
                                        ),
                                        deckBError = null,
                                    ),
                                )
                                showDeckBPicker = false
                            },
                            onSelectOnline = { track ->
                                onSelectDeckBOnlineTrack?.invoke(track)
                                onStateChange(
                                    state.copy(
                                        deckB = state.deckB.copy(
                                            title = track.title,
                                            artist = track.artist,
                                            artworkUri = track.artworkUrl.ifBlank { null },
                                            durationMs = track.durationMs,
                                        ),
                                        deckBError = null,
                                    ),
                                )
                                showDeckBPicker = false
                            },
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Deck A & Deck B Panels
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DeckChannelCard(
                        deck = state.deckA,
                        volume = state.deckAVolume,
                        accent = Color(0xFF38BDF8),
                        onTogglePlay = {
                            onToggleDeckAPlay?.invoke()
                            onStateChange(state.copy(deckA = state.deckA.copy(isPlaying = !state.deckA.isPlaying)))
                        },
                        onSeek = { frac ->
                            onSeekDeckA?.invoke(frac)
                            onStateChange(state.copy(deckA = state.deckA.copy(progress = frac)))
                        },
                        onVolumeChange = { vol ->
                            onDeckAVolumeChange?.invoke(vol)
                            onStateChange(state.copy(deckAVolume = vol, deckA = state.deckA.copy(volume = vol)))
                        },
                        onLowChange = { onStateChange(state.copy(deckA = state.deckA.copy(lowGain = it))) },
                        onMidChange = { onStateChange(state.copy(deckA = state.deckA.copy(midGain = it))) },
                        onHighChange = { onStateChange(state.copy(deckA = state.deckA.copy(highGain = it))) },
                        modifier = Modifier.weight(1f),
                    )
                    DeckChannelCard(
                        deck = state.deckB,
                        volume = state.deckBVolume,
                        accent = Color(0xFFEC4899),
                        onTogglePlay = {
                            onToggleDeckBPlay?.invoke()
                            onStateChange(state.copy(deckB = state.deckB.copy(isPlaying = !state.deckB.isPlaying)))
                        },
                        onSeek = { frac ->
                            onSeekDeckB?.invoke(frac)
                            onStateChange(state.copy(deckB = state.deckB.copy(progress = frac)))
                        },
                        onVolumeChange = { vol ->
                            onDeckBVolumeChange?.invoke(vol)
                            onStateChange(state.copy(deckBVolume = vol, deckB = state.deckB.copy(volume = vol)))
                        },
                        onLowChange = { onStateChange(state.copy(deckB = state.deckB.copy(lowGain = it))) },
                        onMidChange = { onStateChange(state.copy(deckB = state.deckB.copy(midGain = it))) },
                        onHighChange = { onStateChange(state.copy(deckB = state.deckB.copy(highGain = it))) },
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(14.dp))

                // Crossfader Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Deck A", style = MaterialTheme.typography.labelMedium, color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold)
                            Text(
                                text = "Crossfader · ${(100 - (state.crossfader * 100).roundToInt())}% / ${(state.crossfader * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text("Deck B", style = MaterialTheme.typography.labelMedium, color = Color(0xFFEC4899), fontWeight = FontWeight.Bold)
                        }
                        DjCrossfaderSlider(
                            value = state.crossfader,
                            onValueChange = { value ->
                                onCrossfaderChange?.invoke(value)
                                onStateChange(state.copy(crossfader = value))
                            },
                            colorA = Color(0xFF38BDF8),
                            colorB = Color(0xFFEC4899),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CrossfaderCurve.entries.forEach { curve ->
                                FilterChip(
                                    selected = state.curve == curve,
                                    onClick = { onStateChange(state.copy(curve = curve)) },
                                    label = { Text(curve.label) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeckBTrackPickerPanel(
    availableTracks: List<Track>,
    onlineTracks: List<UnifiedTrack>,
    onSelectLocal: (Track) -> Unit,
    onSelectOnline: (UnifiedTrack) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selectedSourceTab by remember { mutableIntStateOf(if (availableTracks.isNotEmpty()) 0 else 1) }

    val filteredLocal = remember(availableTracks, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) availableTracks.take(40)
        else availableTracks.filter {
            it.title.lowercase().contains(q) || it.artist.lowercase().contains(q)
        }.take(40)
    }
    val filteredOnline = remember(onlineTracks, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) onlineTracks.take(40)
        else onlineTracks.filter {
            it.title.lowercase().contains(q) || it.artist.lowercase().contains(q)
        }.take(40)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFFEC4899).copy(alpha = 0.35f), RoundedCornerShape(20.dp)),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                placeholder = { Text("Search tracks for Deck B...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedSourceTab == 0,
                    onClick = { selectedSourceTab = 0 },
                    leadingIcon = { Icon(Icons.Rounded.LibraryMusic, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Local (${availableTracks.size})") },
                )
                FilterChip(
                    selected = selectedSourceTab == 1,
                    onClick = { selectedSourceTab = 1 },
                    leadingIcon = { Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Online (${onlineTracks.size})") },
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 96.dp, max = 210.dp),
            ) {
                if (selectedSourceTab == 0) {
                    if (filteredLocal.isEmpty()) {
                        Text(
                            text = "No matching local tracks",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(filteredLocal, key = { "local_${it.id}_${it.uri}" }) { track ->
                                DeckPickerTrackRow(
                                    title = track.title,
                                    subtitle = track.artist.ifBlank { "Unknown Artist" },
                                    artworkUri = track.artworkUri,
                                    durationLabel = formatDeckTimeMs(track.durationMs),
                                    onClick = { onSelectLocal(track) },
                                )
                            }
                        }
                    }
                } else {
                    if (filteredOnline.isEmpty()) {
                        Text(
                            text = "No matching online tracks",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(filteredOnline, key = { "online_${it.stableSessionId}" }) { track ->
                                DeckPickerTrackRow(
                                    title = track.title,
                                    subtitle = track.artist.ifBlank { "Online Stream" },
                                    artworkUri = track.artworkUrl.ifBlank { null },
                                    durationLabel = formatDeckTimeMs(track.durationMs),
                                    onClick = { onSelectOnline(track) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeckPickerTrackRow(
    title: String,
    subtitle: String,
    artworkUri: String?,
    durationLabel: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFFEC4899).copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            if (!artworkUri.isNullOrBlank()) {
                AsyncImage(
                    model = artworkUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(Icons.Rounded.Album, contentDescription = null, tint = Color(0xFFEC4899), modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (durationLabel != "0:00") {
            Text(
                text = durationLabel,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DualDeckWaveformVisualizer(
    deckA: DjDeckState,
    deckB: DjDeckState,
    crossfader: Float,
    colorA: Color,
    colorB: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF0C0E18))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
    ) {
        val w = size.width
        val h = size.height
        val midY = h / 2f
        val barCount = 56
        val slotW = w / barCount
        val barW = slotW * 0.52f
        val playheadX = w * 0.35f

        drawLine(Color.White.copy(alpha = 0.14f), Offset(0f, midY), Offset(w, midY), 1.dp.toPx())

        // Deck A upper waveform + Deck B lower waveform
        for (i in 0 until barCount) {
            val offsetPhaseA = (i + deckA.progress * 30f)
            val offsetPhaseB = (i + deckB.progress * 30f)
            val ampA = (0.28f + 0.65f * abs(sin(offsetPhaseA * 0.62f) * cos(offsetPhaseA * 0.27f))) * (1f - crossfader * 0.55f)
            val ampB = (0.28f + 0.65f * abs(sin(offsetPhaseB * 0.54f + 1.1f) * cos(offsetPhaseB * 0.31f))) * (0.45f + crossfader * 0.55f)

            val hA = (midY - 8.dp.toPx()) * ampA.coerceIn(0.15f, 1f)
            val hB = (midY - 8.dp.toPx()) * ampB.coerceIn(0.15f, 1f)
            val x = i * slotW + (slotW - barW) / 2f

            drawRoundRect(
                color = colorA.copy(alpha = if (x <= playheadX) 0.95f else 0.45f),
                topLeft = Offset(x, midY - hA - 2.dp.toPx()),
                size = Size(barW, hA),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
            drawRoundRect(
                color = colorB.copy(alpha = if (x <= playheadX) 0.95f else 0.45f),
                topLeft = Offset(x, midY + 2.dp.toPx()),
                size = Size(barW, hB),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )

            // Beat grid ticks every 8 bars
            if (i % 8 == 0) {
                drawLine(Color.White.copy(alpha = 0.12f), Offset(x, 4.dp.toPx()), Offset(x, h - 4.dp.toPx()), 1f)
            }
        }

        // Playhead line
        drawLine(Color.White, Offset(playheadX, 0f), Offset(playheadX, h), 2.dp.toPx())
    }
}

@Composable
private fun DeckChannelCard(
    deck: DjDeckState,
    volume: Float,
    accent: Color,
    onTogglePlay: () -> Unit,
    onSeek: (Float) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onLowChange: (Float) -> Unit,
    onMidChange: (Float) -> Unit,
    onHighChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!deck.artworkUri.isNullOrBlank()) {
                        AsyncImage(
                            model = deck.artworkUri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(Icons.Rounded.Album, null, tint = accent, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(deck.label, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Black)
                    Text(deck.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (deck.durationMs > 0L) {
                        "${formatDeckTimeMs(deck.positionMs)} / ${formatDeckTimeMs(deck.durationMs)}"
                    } else {
                        String.format(Locale.US, "%.1f BPM", deck.bpm)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = onTogglePlay,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(30.dp),
                ) {
                    Icon(if (deck.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                }
            }

            // Interactive Seekbar
            Slider(
                value = deck.progress.coerceIn(0f, 1f),
                onValueChange = onSeek,
                colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp),
            )

            // Deck Volume
            DeckEqSlider("VOL", volume, accent, onVolumeChange)

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            DeckEqSlider("HIGH", deck.highGain, accent, onHighChange)
            DeckEqSlider("MID", deck.midGain, accent, onMidChange)
            DeckEqSlider("LOW", deck.lowGain, accent, onLowChange)
        }
    }
}

@Composable
private fun DeckEqSlider(
    band: String,
    value: Float,
    accent: Color,
    onChange: (Float) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = band,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(34.dp),
        )
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onChange,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
            modifier = Modifier
                .weight(1f)
                .height(26.dp),
        )
    }
}

@Composable
private fun DjCrossfaderSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    colorA: Color,
    colorB: Color,
    modifier: Modifier = Modifier,
) {
    val latestOnChange by rememberUpdatedState(onValueChange)
    Canvas(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val f = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    latestOnChange(if (abs(f - 0.5f) < 0.04f) 0.5f else f)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    val f = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    latestOnChange(if (abs(f - 0.5f) < 0.04f) 0.5f else f)
                    change.consume()
                }
            }
    ) {
        val cy = size.height / 2f
        val railH = 8.dp.toPx()
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(colorA, Color(0xFF475569), colorB)),
            topLeft = Offset(0f, cy - railH / 2f),
            size = Size(size.width, railH),
            cornerRadius = CornerRadius(railH / 2f, railH / 2f),
        )
        // Center notch
        drawLine(Color.White.copy(alpha = 0.6f), Offset(size.width / 2f, cy - 12.dp.toPx()), Offset(size.width / 2f, cy + 12.dp.toPx()), 2.dp.toPx())

        val knobX = (value.coerceIn(0f, 1f) * size.width).coerceIn(12.dp.toPx(), size.width - 12.dp.toPx())
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(knobX - 10.dp.toPx(), cy - 13.dp.toPx()),
            size = Size(20.dp.toPx(), 26.dp.toPx()),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
        )
        drawLine(Color(0xFF0F172A), Offset(knobX, cy - 8.dp.toPx()), Offset(knobX, cy + 8.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
    }
}

// ── Helpers ───────────────────────────────────────────────────────────────────

private fun synthesizeTonePadBands(
    x: Int,
    y: Int,
    focused: Boolean,
    bandCount: Int,
): List<Float> {
    val tilt = x / 5f // -1..+1 (warm <-> bright)
    val contour = y / 5f // -1..+1 (scooped <-> mid/vocal bump)
    val sigma = if (focused) 0.22f else 0.42f
    val result = MutableList(10) { 0f }
    for (i in 0 until 10) {
        val normPos = (i / 9f) * 2f - 1f // -1..+1 across frequency spectrum
        val tiltContribution = tilt * normPos * 5.5f
        val distMid = abs(normPos)
        val bell = exp(-(distMid * distMid) / (2f * sigma * sigma))
        val contourContribution = contour * (bell * 6.5f - (1f - bell) * 2.5f)
        result[i] = (tiltContribution + contourContribution).coerceIn(-12f, 12f)
    }
    return result
}

private fun formatSampleRateKHz(rateHz: Int): String {
    val khz = rateHz / 1000.0
    return if (khz % 1.0 == 0.0) "${khz.toInt()} kHz" else String.format(Locale.US, "%.1f kHz", khz)
}

private fun formatDeckTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}
