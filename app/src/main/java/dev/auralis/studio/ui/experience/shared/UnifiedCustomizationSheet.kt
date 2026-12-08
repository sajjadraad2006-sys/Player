package dev.auralis.studio.ui.experience.shared

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.RoundedCorner
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.auralis.studio.core.model.AppearanceMode
import dev.auralis.studio.core.model.CornerStyle
import java.util.Locale
import kotlin.math.roundToInt

enum class UnifiedPlayerShape(val id: String, val label: String, val subtitle: String) {
    STANDARD("STANDARD", "Standard", "Classic rounded album art card"),
    VINYL("VINYL", "Vinyl Turntable", "Spinning grooved disc + tonearm"),
    LIQUID_ARC("LIQUID_ARC", "Liquid Arc", "Curved radial scrub arc"),
    RING("RING", "Ring Progress", "Circular halo progress ring"),
    CASSETTE("CASSETTE", "Cassette Tape", "Retro dual-spool tape deck"),
    SCROLLABLE("SCROLLABLE", "Scrollable", "Editorial artwork and lyrics stack"),
}

enum class UnifiedLyricsStyle(val id: String, val label: String, val subtitle: String) {
    DEFAULT("DEFAULT", "Default", "Clean centered synced lines"),
    FLOW("FLOW", "Flow", "Smooth spring-animated active line"),
    HALO("HALO", "Halo", "Glowing highlight behind active lyric"),
    SWEPT("SWEPT", "Swept / Karaoke", "Word-by-word sweep fill"),
}

enum class CustomizationTab(val label: String) {
    UI_SHELL("UI Shell"),
    PLAYER("Player"),
    LYRICS("Lyrics"),
    SHADER("Shader"),
    COLORS("Colors"),
}

@Immutable
data class UnifiedCustomizationState(
    val activeExperienceId: String = "LYRUNE",
    val playerShape: UnifiedPlayerShape = UnifiedPlayerShape.STANDARD,
    val seekbarStyle: SeekbarStyle = SeekbarStyle.WavyRolling,
    val lyricsStyle: UnifiedLyricsStyle = UnifiedLyricsStyle.FLOW,
    val lyricsFontScale: Float = 1.0f,
    val backdropShader: BackdropShaderStyle = BackdropShaderStyle.ArtworkMesh,
    val appearanceMode: AppearanceMode = AppearanceMode.DARK,
    val dynamicAlbumArtColors: Boolean = true,
    val accentColorArgb: Long = 0xFFA78BFA,
    val cornerStyle: CornerStyle = CornerStyle.BALANCED,
)

private val PresetAccentColors = listOf(
    0xFFA78BFA, // Lavender
    0xFF38BDF8, // Sky Cyan
    0xFFFA2D48, // BitChord Crimson
    0xFF22D3EE, // Cubic Cyan
    0xFF34D399, // LastWave Emerald
    0xFFFF8A00, // Studio Amber
    0xFFEC4899, // Neon Pink
    0xFFFACC15, // Gold
)

@Composable
fun UnifiedCustomizationSheet(
    state: UnifiedCustomizationState,
    onStateChange: (UnifiedCustomizationState) -> Unit,
    onApplyExperienceRestart: (String) -> Unit,
    onOpenExperiencePicker: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var activeTab by remember { mutableStateOf(CustomizationTab.UI_SHELL) }
    var pendingExperienceId by remember(state.activeExperienceId) { mutableStateOf(state.activeExperienceId) }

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
                    .padding(20.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Studio Customization",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Unified across Lyrune, BitChord, Cubic, and LastWave",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CustomizationTab.entries.forEach { tab ->
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            label = { Text(tab.label) },
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Tab Content
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    when (activeTab) {
                        CustomizationTab.UI_SHELL -> UiShellSection(
                            activeExperienceId = state.activeExperienceId,
                            pendingExperienceId = pendingExperienceId,
                            onSelectPending = { pendingExperienceId = it },
                            onApplyRestart = { onApplyExperienceRestart(pendingExperienceId) },
                            onOpenExperiencePicker = onOpenExperiencePicker,
                        )

                        CustomizationTab.PLAYER -> PlayerAndSeekbarSection(
                            state = state,
                            onStateChange = onStateChange,
                        )

                        CustomizationTab.LYRICS -> LyricsStyleSection(
                            state = state,
                            onStateChange = onStateChange,
                        )

                        CustomizationTab.SHADER -> BackdropShaderSection(
                            state = state,
                            onStateChange = onStateChange,
                        )

                        CustomizationTab.COLORS -> ColorsAndThemeSection(
                            state = state,
                            onStateChange = onStateChange,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UiShellSection(
    activeExperienceId: String,
    pendingExperienceId: String,
    onSelectPending: (String) -> Unit,
    onApplyRestart: () -> Unit,
    onOpenExperiencePicker: (() -> Unit)?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "App UI Shell",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            if (onOpenExperiencePicker != null) {
                OutlinedButton(
                    onClick = onOpenExperiencePicker,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.Style, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Full Preview")
                }
            }
        }

        val options = ExperienceOptionDescriptor.Defaults
        options.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowItems.forEach { option ->
                    val isSelected = pendingExperienceId == option.id
                    val isActive = activeExperienceId == option.id
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isSelected) option.surfaceColor else MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .weight(1f)
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) option.primaryColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(18.dp),
                            )
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onSelectPending(option.id) },
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(option.primaryColor, option.secondaryColor))),
                                )
                                if (isActive) {
                                    Text(
                                        text = "ACTIVE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = option.primaryColor,
                                        fontWeight = FontWeight.Black,
                                    )
                                }
                            }
                            Text(
                                text = option.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = option.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        Button(
            onClick = onApplyRestart,
            enabled = pendingExperienceId != activeExperienceId,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (pendingExperienceId == activeExperienceId) "Selected UI Already Active" else "Apply & Restart into $pendingExperienceId",
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun PlayerAndSeekbarSection(
    state: UnifiedCustomizationState,
    onStateChange: (UnifiedCustomizationState) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Now Playing Shape",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
        UnifiedPlayerShape.entries.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                pair.forEach { shapeOption ->
                    val selected = state.playerShape == shapeOption
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .weight(1f)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(16.dp),
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onStateChange(state.copy(playerShape = shapeOption)) },
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.Album,
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = shapeOption.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = shapeOption.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

        Text(
            text = "Seekbar Style (${SeekbarStyle.entries.size} Styles)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
        var previewProgress by remember { mutableFloatStateOf(0.58f) }
        SeekbarStyle.entries.forEach { seekStyle ->
            val selected = state.seekbarStyle == seekStyle
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(16.dp),
                    )
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onStateChange(state.copy(seekbarStyle = seekStyle)) },
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = seekStyle.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (selected) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    ExperienceSeekbar(
                        style = seekStyle,
                        progress = previewProgress,
                        onSeek = {
                            previewProgress = it
                            onStateChange(state.copy(seekbarStyle = seekStyle))
                        },
                        isPlaying = selected,
                        activeColor = MaterialTheme.colorScheme.primary,
                        secondaryColor = MaterialTheme.colorScheme.secondary,
                        tertiaryColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LyricsStyleSection(
    state: UnifiedCustomizationState,
    onStateChange: (UnifiedCustomizationState) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Lyrics Rendering Style",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
        UnifiedLyricsStyle.entries.forEach { style ->
            val selected = state.lyricsStyle == style
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(16.dp),
                    )
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onStateChange(state.copy(lyricsStyle = style)) },
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(style.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text(style.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (selected) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.FormatSize, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Lyrics Font Scale", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = String.format(Locale.US, "%.2fx", state.lyricsFontScale),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Slider(
                    value = state.lyricsFontScale.coerceIn(0.75f, 1.60f),
                    onValueChange = {
                        val snapped = ((it * 20f).roundToInt() / 20f).coerceIn(0.75f, 1.60f)
                        onStateChange(state.copy(lyricsFontScale = snapped))
                    },
                    valueRange = 0.75f..1.60f,
                )
                Text(
                    text = "Sample synced lyric line preview",
                    fontSize = (18f * state.lyricsFontScale.coerceIn(0.75f, 1.60f)).sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun BackdropShaderSection(
    state: UnifiedCustomizationState,
    onStateChange: (UnifiedCustomizationState) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Backdrop Shader (${BackdropShaderStyle.entries.size} Presets)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
        BackdropShaderStyle.entries.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                pair.forEach { shader ->
                    val selected = state.backdropShader == shader
                    val swatch = shaderPreviewBrush(shader)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .weight(1f)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(18.dp),
                            )
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onStateChange(state.copy(backdropShader = shader)) },
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(swatch),
                            ) {
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                    }
                                }
                            }
                            Text(
                                text = shader.label,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorsAndThemeSection(
    state: UnifiedCustomizationState,
    onStateChange: (UnifiedCustomizationState) -> Unit,
) {
    var hexInput by remember(state.accentColorArgb) {
        mutableStateOf(String.format(Locale.US, "#%06X", (state.accentColorArgb and 0xFFFFFFL)))
    }
    val initialHsv = remember(state.accentColorArgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(state.accentColorArgb.toInt(), it) }
    }
    var hue by remember(state.accentColorArgb) { mutableFloatStateOf(initialHsv[0]) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Theme Mode
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Theme Mode", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppearanceMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.appearanceMode == mode,
                            onClick = { onStateChange(state.copy(appearanceMode = mode)) },
                            label = {
                                Text(
                                    text = when (mode) {
                                        AppearanceMode.SYSTEM -> "System"
                                        AppearanceMode.LIGHT -> "Light"
                                        AppearanceMode.DARK -> "Dark"
                                        AppearanceMode.AMOLED -> "AMOLED"
                                    },
                                    maxLines = 1,
                                )
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Dynamic Album Art Colors Toggle
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Dynamic Album Art Colors", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Extract palette from current track artwork",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = state.dynamicAlbumArtColors,
                    onCheckedChange = { onStateChange(state.copy(dynamicAlbumArtColors = it)) },
                )
            }
        }

        // Accent Color Circles + Custom Hex / Hue
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ColorLens, contentDescription = null, tint = Color(state.accentColorArgb))
                    Spacer(Modifier.width(8.dp))
                    Text("Accent Color", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PresetAccentColors.forEach { argb ->
                        val selected = state.accentColorArgb == argb
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                                    shape = CircleShape,
                                )
                                .clickable { onStateChange(state.copy(accentColorArgb = argb)) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                Text("Custom Hue", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(
                    value = hue.coerceIn(0f, 360f),
                    onValueChange = { newHue ->
                        hue = newHue
                        val colorInt = AndroidColor.HSVToColor(floatArrayOf(newHue, 0.72f, 0.96f))
                        val argb = colorInt.toLong() and 0xFFFFFFFFL
                        onStateChange(state.copy(accentColorArgb = argb))
                    },
                    valueRange = 0f..360f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color(state.accentColorArgb),
                        activeTrackColor = Color(state.accentColorArgb),
                    ),
                )

                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        hexInput = raw.uppercase(Locale.US)
                        val clean = raw.trim().removePrefix("#")
                        if (clean.length == 6) {
                            runCatching {
                                val parsed = clean.toLong(16) or 0xFF000000L
                                onStateChange(state.copy(accentColorArgb = parsed))
                            }
                        }
                    },
                    label = { Text("Custom Hex (#RRGGBB)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Corner Roundness
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.RoundedCorner, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Corner Roundness", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CornerStyle.entries.forEach { corner ->
                        FilterChip(
                            selected = state.cornerStyle == corner,
                            onClick = { onStateChange(state.copy(cornerStyle = corner)) },
                            label = {
                                Text(
                                    text = when (corner) {
                                        CornerStyle.COMPACT -> "Compact"
                                        CornerStyle.BALANCED -> "Balanced"
                                        CornerStyle.ROUND -> "Round"
                                    },
                                )
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

private fun shaderPreviewBrush(style: BackdropShaderStyle): Brush = when (style) {
    BackdropShaderStyle.ArtworkMesh -> Brush.linearGradient(listOf(Color(0xFF4F46E5), Color(0xFFEC4899), Color(0xFF06B6D4)))
    BackdropShaderStyle.FluidWave -> Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF22D3EE), Color(0xFF1E3A8A)))
    BackdropShaderStyle.MesmerizingLens -> Brush.linearGradient(listOf(Color(0xFF9333EA), Color(0xFFF43F5E), Color(0xFF3B82F6)))
    BackdropShaderStyle.PurpleLiquid -> Brush.linearGradient(listOf(Color(0xFF6D28D9), Color(0xFFA855F7), Color(0xFF1E1B4B)))
    BackdropShaderStyle.OilFlow -> Brush.linearGradient(listOf(Color(0xFF0F766E), Color(0xFFF59E0B), Color(0xFF111827)))
    BackdropShaderStyle.GoldenMagma -> Brush.linearGradient(listOf(Color(0xFFF59E0B), Color(0xFFEA580C), Color(0xFF450A0A)))
    BackdropShaderStyle.BlackCherryCosmos -> Brush.linearGradient(listOf(Color(0xFF881337), Color(0xFF4C0519), Color(0xFF09090B)))
    BackdropShaderStyle.BlurredCover -> Brush.linearGradient(listOf(Color(0xFF334155), Color(0xFF64748B), Color(0xFF0F172A)))
}
