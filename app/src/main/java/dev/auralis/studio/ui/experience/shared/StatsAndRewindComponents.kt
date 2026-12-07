package dev.auralis.studio.ui.experience.shared

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

// ── Pure-Kotlin Stats & Rewind Models ─────────────────────────────────────────

@Immutable
data class WeeklyRhythmDay(
    val dayLabel: String,
    val minutes: Int,
    val isPeak: Boolean = false,
)

@Immutable
data class ListeningStatsSummary(
    val consistencyPercent: Int = 78,
    val streakDays: Int = 12,
    val weeklyDays: List<WeeklyRhythmDay> = listOf(
        WeeklyRhythmDay("Mon", 42),
        WeeklyRhythmDay("Tue", 65),
        WeeklyRhythmDay("Wed", 54),
        WeeklyRhythmDay("Thu", 88),
        WeeklyRhythmDay("Fri", 112, isPeak = true),
        WeeklyRhythmDay("Sat", 94),
        WeeklyRhythmDay("Sun", 70),
    ),
    val discoveryProgress: Float = 0.72f,
    val flowProgress: Float = 0.85f,
    val deepFocusProgress: Float = 0.64f,
    val totalHoursLabel: String = "46.5 hrs",
    val topTrackLabel: String = "Midnight City · 34 plays",
    val peakHourLabel: String = "9:00 PM - 11:00 PM",
    val longestStreakLabel: String = "12 Days",
)

@Immutable
data class RewindStorySlide(
    val eyebrow: String,
    val headline: String,
    val metricValue: String,
    val caption: String,
    val gradientStart: Color,
    val gradientEnd: Color,
) {
    companion object {
        fun sampleFromStats(stats: ListeningStatsSummary) = listOf(
            RewindStorySlide(
                eyebrow = "YOUR AUDIO STORY",
                headline = "Soundtrack In Motion",
                metricValue = stats.totalHoursLabel,
                caption = "Total time spent tuned into your library & mixes.",
                gradientStart = Color(0xFF4F46E5),
                gradientEnd = Color(0xFF0F172A),
            ),
            RewindStorySlide(
                eyebrow = "CONSISTENCY",
                headline = "Daily Listening Streak",
                metricValue = stats.longestStreakLabel,
                caption = "${stats.consistencyPercent}% consistency across your weekly sessions.",
                gradientStart = Color(0xFF059669),
                gradientEnd = Color(0xFF064E3B),
            ),
            RewindStorySlide(
                eyebrow = "OBSESSION",
                headline = "Most Replayed Track",
                metricValue = stats.topTrackLabel.substringBefore(" · "),
                caption = stats.topTrackLabel,
                gradientStart = Color(0xFFDB2777),
                gradientEnd = Color(0xFF4C0519),
            ),
            RewindStorySlide(
                eyebrow = "NIGHT OWL / DAYDREAMER",
                headline = "Peak Listening Hour",
                metricValue = stats.peakHourLabel,
                caption = "Your golden hour for Flow and Deep Focus sessions.",
                gradientStart = Color(0xFFD97706),
                gradientEnd = Color(0xFF451A03),
            ),
            RewindStorySlide(
                eyebrow = "SONIC AURA",
                headline = "Discovery · Flow · Focus",
                metricValue = "${(stats.flowProgress * 100).toInt()}% Flow",
                caption = "Keep exploring new artists and lossless mixes.",
                gradientStart = Color(0xFF7C3AED),
                gradientEnd = Color(0xFF1E1B4B),
            ),
        )
    }
}

// ── 1. Listening Consistency Ring ─────────────────────────────────────────────

@Composable
fun ListeningConsistencyRing(
    percentage: Int,
    streakDays: Int,
    modifier: Modifier = Modifier,
    size: Dp = 154.dp,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
) {
    val clamped = percentage.coerceIn(0, 100)
    val anim = remember { Animatable(0f) }
    LaunchedEffect(clamped) {
        anim.snapTo(0f)
        anim.animateTo(clamped / 100f, tween(800, easing = FastOutSlowInEasing))
    }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            val strokePx = 14.dp.toPx()
            val d = this.size.minDimension - strokePx
            val topLeft = Offset(strokePx / 2f, strokePx / 2f)
            val arcSize = Size(d, d)

            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(accentColor, accentColor.copy(alpha = 0.65f), accentColor)),
                startAngle = -90f,
                sweepAngle = 360f * anim.value,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$clamped%",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
            )
            Text(
                text = "${streakDays}d streak",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ── 2. Weekly Rhythm 7-Day Bar Chart ──────────────────────────────────────────

@Composable
fun WeeklyRhythmBarChart(
    days: List<WeeklyRhythmDay>,
    modifier: Modifier = Modifier,
    height: Dp = 176.dp,
    barColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    highlightColor: Color = MaterialTheme.colorScheme.primary,
) {
    if (days.isEmpty()) return
    val maxMinutes = remember(days) { days.maxOf { it.minutes }.coerceAtLeast(1) }
    val anim = remember { Animatable(0f) }
    LaunchedEffect(days) {
        anim.snapTo(0f)
        anim.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
    }

    var selectedIdx by remember { mutableStateOf<Int?>(null) }
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val valueStyle = MaterialTheme.typography.labelMedium.copy(
        color = MaterialTheme.colorScheme.onSurface,
        fontWeight = FontWeight.Bold,
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .pointerInput(days) {
                detectTapGestures { offset ->
                    val slotW = size.width.toFloat() / days.size
                    val idx = (offset.x / slotW).toInt().coerceIn(0, days.lastIndex)
                    selectedIdx = if (selectedIdx == idx) null else idx
                }
            }
    ) {
        val bottomPad = 26.dp.toPx()
        val topPad = 26.dp.toPx()
        val chartH = (size.height - bottomPad - topPad).coerceAtLeast(1f)
        val slotW = size.width / days.size
        val barW = (slotW * 0.56f).coerceIn(14.dp.toPx(), 42.dp.toPx())

        days.forEachIndexed { idx, day ->
            val highlighted = (selectedIdx == idx) || (selectedIdx == null && day.isPeak)
            val norm = (day.minutes.toFloat() / maxMinutes).coerceIn(0.08f, 1f)
            val barH = chartH * norm * anim.value
            val left = idx * slotW + (slotW - barW) / 2f
            val top = topPad + (chartH - barH)

            drawRoundRect(
                color = if (highlighted) highlightColor else barColor,
                topLeft = Offset(left, top),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )

            if (highlighted) {
                val valLayout = textMeasurer.measure("${day.minutes}m", valueStyle)
                val cx = (left + barW / 2f - valLayout.size.width / 2f).coerceIn(2f, size.width - valLayout.size.width - 2f)
                val cy = (top - valLayout.size.height - 4.dp.toPx()).coerceAtLeast(0f)
                drawText(valLayout, topLeft = Offset(cx, cy))
            }

            val dayLayout = textMeasurer.measure(day.dayLabel, labelStyle)
            val dx = left + (barW - dayLayout.size.width) / 2f
            val dy = size.height - bottomPad + 6.dp.toPx()
            drawText(dayLayout, topLeft = Offset(dx, dy))
        }
    }
}

// ── 3. Discovery / Flow / Deep Focus Progression Card ─────────────────────────

@Composable
fun DiscoveryFlowFocusCard(
    discoveryProgress: Float,
    flowProgress: Float,
    deepFocusProgress: Float,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Listening Momentum", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            MomentumProgressRow("Discovery", "New tracks & artists", discoveryProgress, Color(0xFF38BDF8))
            MomentumProgressRow("Flow", "Uninterrupted mix sessions", flowProgress, Color(0xFFA855F7))
            MomentumProgressRow("Deep Focus", "Full-album & instrumental runs", deepFocusProgress, Color(0xFF34D399))
        }
    }
}

@Composable
private fun MomentumProgressRow(
    title: String,
    subtitle: String,
    progress: Float,
    color: Color,
) {
    val pct = (progress.coerceIn(0f, 1f) * 100).toInt()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("$pct%", style = MaterialTheme.typography.labelLarge, color = color, fontWeight = FontWeight.Black)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(color),
            )
        }
    }
}

// ── 4. Personal Records 2x2 Grid ──────────────────────────────────────────────

@Composable
fun PersonalRecordsGrid(
    stats: ListeningStatsSummary,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RecordTile(
                icon = Icons.Rounded.LocalFireDepartment,
                label = "Longest Streak",
                value = stats.longestStreakLabel,
                tint = Color(0xFFF97316),
                modifier = Modifier.weight(1f),
            )
            RecordTile(
                icon = Icons.Rounded.Schedule,
                label = "Peak Hour",
                value = stats.peakHourLabel,
                tint = Color(0xFF38BDF8),
                modifier = Modifier.weight(1f),
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RecordTile(
                icon = Icons.Rounded.MusicNote,
                label = "Top Track",
                value = stats.topTrackLabel,
                tint = Color(0xFFEC4899),
                modifier = Modifier.weight(1f),
            )
            RecordTile(
                icon = Icons.Rounded.TrendingUp,
                label = "Total Listening",
                value = stats.totalHoursLabel,
                tint = Color(0xFF34D399),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun RecordTile(
    icon: ImageVector,
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
            }
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ── 5. Interactive Rewind Story Deck Dialog ───────────────────────────────────

@Composable
fun RewindStoryDeckDialog(
    slides: List<RewindStorySlide>,
    onDismiss: () -> Unit,
    onShareSummary: ((RewindStorySlide) -> Unit)? = null,
) {
    if (slides.isEmpty()) return
    var currentIndex by remember { mutableIntStateOf(0) }
    val slide = slides[currentIndex.coerceIn(0, slides.lastIndex)]

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(slide.gradientStart, slide.gradientEnd, Color(0xFF07080E))))
                .pointerInput(slides.size, currentIndex) {
                    detectTapGestures { offset ->
                        if (offset.x < size.width * 0.35f) {
                            if (currentIndex > 0) currentIndex--
                        } else {
                            if (currentIndex < slides.lastIndex) currentIndex++ else onDismiss()
                        }
                    }
                }
                .padding(horizontal = 20.dp, vertical = 28.dp),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Story Progress Bars
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    slides.forEachIndexed { idx, _ ->
                        val progress = when {
                            idx < currentIndex -> 1f
                            idx == currentIndex -> 1f
                            else -> 0f
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.25f),
                            modifier = Modifier
                                .weight(1f)
                                .height(3.5.dp)
                                .clip(RoundedCornerShape(2.dp)),
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Bolt, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("LYRUNE REWIND", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 1.4.sp)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = currentIndex,
                        transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
                        label = "rewindSlide",
                    ) { idx ->
                        val s = slides[idx.coerceIn(0, slides.lastIndex)]
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.padding(horizontal = 12.dp),
                        ) {
                            Text(
                                text = s.eyebrow,
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.6.sp,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = s.headline,
                                color = Color.White,
                                fontSize = 28.sp,
                                lineHeight = 34.sp,
                                fontWeight = FontWeight.Black,
                                textAlign = TextAlign.Center,
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(24.dp))
                                    .padding(horizontal = 24.dp, vertical = 18.dp),
                            ) {
                                Text(
                                    text = s.metricValue,
                                    color = Color.White,
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.Black,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            Text(
                                text = s.caption,
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 15.sp,
                                lineHeight = 22.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Tap left/right to navigate (${currentIndex + 1}/${slides.size})",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 12.sp,
                    )
                    if (onShareSummary != null) {
                        Button(
                            onClick = { onShareSummary(slide) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                        ) {
                            Text("Share", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
