package dev.auralis.studio.ui.experience.shared

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Pure-Kotlin descriptor for each selectable Experience mode so `ExperiencePickerSheet`
 * never couples directly to `AppExperience.kt` or `MainViewModel`.
 */
@Immutable
data class ExperienceOptionDescriptor(
    val id: String,
    val title: String,
    val subtitle: String,
    val highlights: List<String>,
    val primaryColor: Color,
    val secondaryColor: Color,
    val surfaceColor: Color,
    val backdropColor: Color,
    val mockupStyle: ExperienceMockupKind,
) {
    companion object {
        val Defaults = listOf(
            ExperienceOptionDescriptor(
                id = "LYRUNE",
                title = "Lyrune Studio",
                subtitle = "HCT Tonal Glass · 8D Spatial · UVR Stems",
                highlights = listOf("Glass Tokens", "32-bit DSP", "AI Stems"),
                primaryColor = Color(0xFFA78BFA),
                secondaryColor = Color(0xFF38BDF8),
                surfaceColor = Color(0xFF181A2F),
                backdropColor = Color(0xFF0F101E),
                mockupStyle = ExperienceMockupKind.LYRUNE_GLASS,
            ),
            ExperienceOptionDescriptor(
                id = "BITCHORD",
                title = "BitChord Modern",
                subtitle = "Apple-Inspired Mesh · Thin Capsule · Tone Pad",
                highlights = listOf("6×6 Mesh", "Thin Capsule", "Replay Deck"),
                primaryColor = Color(0xFFFA2D48),
                secondaryColor = Color(0xFFFF6B81),
                surfaceColor = Color(0xFF1C1C1E),
                backdropColor = Color(0xFF000000),
                mockupStyle = ExperienceMockupKind.BITCHORD_MESH,
            ),
            ExperienceOptionDescriptor(
                id = "CUBIC",
                title = "Cubic Dynamic",
                subtitle = "Cassette & Liquid Arc · Shaders · Snake",
                highlights = listOf("Cassette/Ring", "AGSL Shaders", "Rescue & Snake"),
                primaryColor = Color(0xFF22D3EE),
                secondaryColor = Color(0xFFEC4899),
                surfaceColor = Color(0xFF241D15),
                backdropColor = Color(0xFF0B1020),
                mockupStyle = ExperienceMockupKind.CUBIC_LIQUID,
            ),
            ExperienceOptionDescriptor(
                id = "LASTWAVE",
                title = "LastWave Native",
                subtitle = "Material 3 Expressive · Wavy Bar · Signal Path",
                highlights = listOf("Wavy Seekbar", "Bit-Perfect Path", "Stats & AutoMix"),
                primaryColor = Color(0xFF34D399),
                secondaryColor = Color(0xFF60A5FA),
                surfaceColor = Color(0xFF141D26),
                backdropColor = Color(0xFF090D12),
                mockupStyle = ExperienceMockupKind.LASTWAVE_WAVE,
            ),
        )
    }
}

enum class ExperienceMockupKind {
    LYRUNE_GLASS,
    BITCHORD_MESH,
    CUBIC_LIQUID,
    LASTWAVE_WAVE,
}

/**
 * Rich 4-card visual Experience Selector (`Lyrune Studio`, `BitChord Modern`, `Cubic Dynamic`,
 * `LastWave Native`) with live mini-mockups, a restart warning banner, and an "Apply & Restart App" CTA.
 */
@Composable
fun ExperiencePickerSheet(
    currentExperienceId: String,
    onApplyAndRestart: (selectedId: String) -> Unit,
    onDismiss: () -> Unit,
    options: List<ExperienceOptionDescriptor> = ExperienceOptionDescriptor.Defaults,
) {
    var selectedId by remember(currentExperienceId) { mutableStateOf(currentExperienceId) }
    val hasChanged = !selectedId.equals(currentExperienceId, ignoreCase = true)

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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "App Experience",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Choose your interface architecture & player craft",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                Spacer(Modifier.height(14.dp))

                // 2x2 Grid of authentic live mini-mockup cards
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    options.chunked(2).forEach { rowOptions ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            rowOptions.forEach { option ->
                                val isSelected = selectedId.equals(option.id, ignoreCase = true)
                                val isCurrent = currentExperienceId.equals(option.id, ignoreCase = true)
                                ExperienceOptionCard(
                                    option = option,
                                    isSelected = isSelected,
                                    isCurrent = isCurrent,
                                    onClick = { selectedId = option.id },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Clear Restart Warning Banner
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (hasChanged) Color(0xFFF59E0B).copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = if (hasChanged) Color(0xFFF59E0B).copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(16.dp),
                        ),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (hasChanged) Icons.Rounded.WarningAmber else Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            tint = if (hasChanged) Color(0xFFFBBF24) else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (hasChanged) {
                                "Applying a new experience saves your preference and restarts the app cleanly into the chosen shell."
                            } else {
                                "Select a different card above to preview and switch into another complete UI experience."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(0.42f),
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        enabled = hasChanged,
                        onClick = { onApplyAndRestart(selectedId) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.weight(0.58f),
                    ) {
                        Icon(Icons.Rounded.RestartAlt, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Apply & Restart App", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExperienceOptionCard(
    option: ExperienceOptionDescriptor,
    isSelected: Boolean,
    isCurrent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor = if (isSelected) option.primaryColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .border(width = if (isSelected) 2.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            // Live Mini Phone Mockup
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                option.primaryColor.copy(alpha = 0.28f),
                                option.backdropColor,
                                option.backdropColor,
                            )
                        )
                    )
                    .padding(10.dp),
            ) {
                MiniPhoneMockupContent(option = option, modifier = Modifier.fillMaxSize())

                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = option.primaryColor,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(20.dp),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = option.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = option.subtitle,
                style = MaterialTheme.typography.bodySmall,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                option.highlights.take(2).forEach { tag ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(option.primaryColor.copy(alpha = 0.14f))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = tag,
                            color = option.primaryColor,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }

            AnimatedVisibility(visible = isCurrent) {
                Text(
                    text = "Active",
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun MiniPhoneMockupContent(
    option: ExperienceOptionDescriptor,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Status / Header Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(34.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.White.copy(alpha = 0.35f))
            )
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(option.primaryColor.copy(alpha = 0.7f))
            )
        }

        // Center Artwork / Surface Identity
        when (option.mockupStyle) {
            ExperienceMockupKind.BITCHORD_MESH -> {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.linearGradient(listOf(option.primaryColor, option.secondaryColor))),
                )
            }
            ExperienceMockupKind.CUBIC_LIQUID -> {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .border(2.5.dp, Brush.sweepGradient(listOf(option.primaryColor, option.secondaryColor, option.primaryColor)), CircleShape)
                        .padding(5.dp)
                        .clip(CircleShape)
                        .background(option.surfaceColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.8f)))
                }
            }
            ExperienceMockupKind.LASTWAVE_WAVE -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(option.surfaceColor)
                        .border(1.dp, option.primaryColor.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .padding(8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Brush.horizontalGradient(listOf(option.primaryColor, option.secondaryColor)))
                    )
                }
            }
            ExperienceMockupKind.LYRUNE_GLASS -> {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(option.surfaceColor.copy(alpha = 0.7f))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = option.primaryColor, modifier = Modifier.size(22.dp))
                }
            }
        }

        // Bottom Capsule Seekbar + Nav Bar
        Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.18f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.62f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(option.primaryColor),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color.White.copy(alpha = 0.10f))
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(4) { idx ->
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(if (idx == 0) option.primaryColor else Color.White.copy(alpha = 0.35f)),
                    )
                }
            }
        }
    }
}
