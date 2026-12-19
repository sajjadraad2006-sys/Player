package dev.auralis.studio.ui.experience.shared

import android.graphics.Color as AndroidColor
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class SeekbarStyle(val label: String) {
    ThinCapsule("Thin Capsule"),
    WavyRolling("Wavy Rolling"),
    LiquidWaveform("Liquid Waveform"),
    PinBar("Pin Bar"),
    BodiedBar("Bodied Bar"),
    AudioBars("Audio Bars"),
    ColoredBar("Colored Spectrum"),
    Ocean("Ocean Wave"),
    ArcTouch("Liquid Arc"),
}

/**
 * Unified dispatcher for all 9 seekbar styles across BitChord, Cubic, LastWave, and Lyrune.
 */
@Composable
fun ExperienceSeekbar(
    style: SeekbarStyle,
    progress: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = true,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.secondary,
    tertiaryColor: Color = MaterialTheme.colorScheme.tertiary,
    inactiveColor: Color = Color.White.copy(alpha = 0.22f),
    onSeekFinished: (() -> Unit)? = null,
) {
    when (style) {
        SeekbarStyle.ThinCapsule -> ThinCapsuleSeekbar(
            progress = progress,
            onSeek = onSeek,
            onSeekFinished = onSeekFinished,
            isPlaying = isPlaying,
            activeColor = activeColor,
            inactiveColor = inactiveColor,
            modifier = modifier,
        )
        SeekbarStyle.WavyRolling -> WavyRollingSeekbar(
            progress = progress,
            onSeek = onSeek,
            onSeekFinished = onSeekFinished,
            isPlaying = isPlaying,
            primaryColor = activeColor,
            secondaryColor = secondaryColor,
            tertiaryColor = tertiaryColor,
            inactiveColor = inactiveColor,
            modifier = modifier,
        )
        SeekbarStyle.LiquidWaveform -> LiquidWaveformSeekbar(
            progress = progress,
            onSeek = onSeek,
            onSeekFinished = onSeekFinished,
            isPlaying = isPlaying,
            primaryColor = activeColor,
            secondaryColor = secondaryColor,
            inactiveColor = inactiveColor,
            modifier = modifier,
        )
        SeekbarStyle.PinBar -> PinBarSeekbar(
            progress = progress,
            onSeek = onSeek,
            onSeekFinished = onSeekFinished,
            activeColor = activeColor,
            inactiveColor = inactiveColor,
            modifier = modifier,
        )
        SeekbarStyle.BodiedBar -> BodiedBarSeekbar(
            progress = progress,
            onSeek = onSeek,
            onSeekFinished = onSeekFinished,
            activeColor = activeColor,
            inactiveColor = inactiveColor,
            modifier = modifier,
        )
        SeekbarStyle.AudioBars -> AudioBarsSeekbar(
            progress = progress,
            onSeek = onSeek,
            onSeekFinished = onSeekFinished,
            isPlaying = isPlaying,
            activeColor = activeColor,
            inactiveColor = inactiveColor,
            modifier = modifier,
        )
        SeekbarStyle.ColoredBar -> ColoredBarSeekbar(
            progress = progress,
            onSeek = onSeek,
            onSeekFinished = onSeekFinished,
            inactiveColor = inactiveColor,
            modifier = modifier,
        )
        SeekbarStyle.Ocean -> OceanSeekbar(
            progress = progress,
            onSeek = onSeek,
            onSeekFinished = onSeekFinished,
            isPlaying = isPlaying,
            activeColor = activeColor,
            inactiveColor = inactiveColor,
            modifier = modifier,
        )
        SeekbarStyle.ArcTouch -> ArcTouchSeekbar(
            progress = progress,
            onSeek = onSeek,
            onSeekFinished = onSeekFinished,
            activeColor = activeColor,
            inactiveColor = inactiveColor,
            modifier = modifier,
        )
    }
}

/**
 * BitChord Thin Capsule Seekbar: 7dp idle -> 12dp active capsule while scrubbing, no thumb,
 * subtle travelling beat pulse when playing.
 */
@Composable
fun ThinCapsuleSeekbar(
    progress: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = true,
    activeColor: Color = Color.White,
    inactiveColor: Color = Color.White.copy(alpha = 0.24f),
    beatPulseStrength: Float = 0.35f,
    onSeekFinished: (() -> Unit)? = null,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progress.coerceIn(0f, 1f)) }
    val shown = if (dragging) dragFraction else progress.coerceIn(0f, 1f)

    val capsuleHeight by animateDpAsState(
        targetValue = if (dragging) 12.dp else 7.dp,
        animationSpec = tween(durationMillis = 160),
        label = "thinCapsuleHeight",
    )

    val pulsePhase = if (isPlaying && beatPulseStrength > 0f) {
        val pulseTransition = rememberInfiniteTransition(label = "thinCapsulePulse")
        pulseTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "thinCapsulePulsePhase",
        ).value
    } else 0f

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .horizontalSeekInput(
                onDragStateChanged = { dragging = it },
                onFractionUpdate = {
                    dragFraction = it
                    onSeek(it)
                },
                onCommit = { onSeekFinished?.invoke() },
            )
    ) {
        val barH = capsuleHeight.toPx()
        val top = (size.height - barH) / 2f
        val radius = CornerRadius(barH / 2f, barH / 2f)

        drawRoundRect(
            color = inactiveColor,
            topLeft = Offset(0f, top),
            size = Size(size.width, barH),
            cornerRadius = radius,
        )

        val fillWidth = (size.width * shown).coerceIn(0f, size.width)
        if (fillWidth > 0f) {
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(0f, top),
                size = Size(fillWidth, barH),
                cornerRadius = radius,
            )
            if (isPlaying && beatPulseStrength > 0f && fillWidth > barH) {
                val pulseX = fillWidth * pulsePhase
                val pulseWidth = (fillWidth * 0.28f).coerceAtLeast(16.dp.toPx())
                clipRect(left = 0f, top = top, right = fillWidth, bottom = top + barH) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.45f * beatPulseStrength),
                                Color.Transparent,
                            ),
                            startX = pulseX - pulseWidth,
                            endX = pulseX + pulseWidth,
                        ),
                        topLeft = Offset(0f, top),
                        size = Size(fillWidth, barH),
                        cornerRadius = radius,
                    )
                }
            }
        }
    }
}

/**
 * LastWave / Cubic Wavy Rolling Seekbar: three layered rolling sine waves over the played track
 * that flatten cleanly while scrubbing, plus a glowing ring thumb.
 */
@Composable
fun WavyRollingSeekbar(
    progress: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = true,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.secondary,
    tertiaryColor: Color = MaterialTheme.colorScheme.tertiary,
    inactiveColor: Color = Color.White.copy(alpha = 0.22f),
    onSeekFinished: (() -> Unit)? = null,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progress.coerceIn(0f, 1f)) }
    val shown = if (dragging) dragFraction else progress.coerceIn(0f, 1f)

    val primary = remember(primaryColor) { primaryColor.ensureLuminous(0.38f) }
    val secondary = remember(secondaryColor) { secondaryColor.ensureLuminous(0.32f) }
    val tertiary = remember(tertiaryColor) { tertiaryColor.ensureLuminous(0.28f) }

    val layer1 = remember(tertiary) {
        listOf(tertiary.shiftTonal(0.18f, 0.85f).copy(alpha = 0.42f), tertiary.shiftTonal(-0.06f, 1.15f).copy(alpha = 0.32f))
    }
    val layer2 = remember(secondary) {
        listOf(secondary.shiftTonal(-0.08f, 1.15f).copy(alpha = 0.72f), secondary.shiftTonal(0.18f, 0.85f).copy(alpha = 0.60f))
    }
    val baseline = remember(primary) {
        listOf(primary.shiftTonal(0.20f, 0.90f), primary.shiftTonal(-0.05f, 1.15f))
    }

    val waveClock = remember { mutableFloatStateOf(0f) }
    val wavesActive = isPlaying && !dragging
    LaunchedEffect(wavesActive) {
        if (!wavesActive) return@LaunchedEffect
        var startNanos = -1L
        val base = waveClock.floatValue
        while (true) {
            withFrameNanos { now ->
                if (startNanos < 0L) startNanos = now
                waveClock.floatValue = (base + (now - startNanos) / 1_000_000_000f) % 93.6f
            }
            delay(33L)
        }
    }

    val amp1 by animateFloatAsState(if (dragging) 1.2f else 12.5f, tween(180), label = "wavyAmp1")
    val amp2 by animateFloatAsState(if (dragging) 1.2f else 9.5f, tween(180), label = "wavyAmp2")
    val amp3 by animateFloatAsState(if (dragging) 1.2f else 7.0f, tween(180), label = "wavyAmp3")

    val path1 = remember { Path() }
    val path2 = remember { Path() }
    val path3 = remember { Path() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .horizontalSeekInput(
                onDragStateChanged = { dragging = it },
                onFractionUpdate = {
                    dragFraction = it
                    onSeek(it)
                },
                onCommit = { onSeekFinished?.invoke() },
            )
    ) {
        val w = size.width
        val centerY = size.height / 2f + 6.dp.toPx()
        val thumbX = (shown * w).coerceIn(0f, w)
        val trackPx = 4.5.dp.toPx()
        val half = trackPx / 2f
        val topY = centerY - half

        drawLine(inactiveColor, Offset(0f, centerY), Offset(w, centerY), trackPx, StrokeCap.Round)

        if (thumbX > 0f) {
            val transition = minOf(40.dp.toPx(), thumbX * 0.48f)
            val invTransition = if (transition > 0f) 1f / transition else 0f
            val step = 1.8.dp.toPx()

            fun buildWave(path: Path, wavelengthDp: Float, amplitudeDp: Float, phase: Float) {
                val amp = amplitudeDp.dp.toPx()
                val k = (2.0 * PI / wavelengthDp.dp.toPx()).toFloat()
                path.reset()
                path.moveTo(0f, topY)
                var x = 0f
                while (x < thumbX) {
                    val env = if (invTransition > 0f) {
                        smootherstep(x * invTransition) * smootherstep((thumbX - x) * invTransition)
                    } else 1f
                    path.lineTo(x, topY - (0.5f + 0.5f * sin(x * k - phase)) * amp * env)
                    x += step
                }
                path.lineTo(thumbX, topY)
            }

            val t = waveClock.floatValue
            buildWave(path1, 160f, amp1, wavePhase(t, 2.4f) + 2.2f)
            buildWave(path2, 125f, amp2, wavePhase(t, 1.8f) + 1.2f)
            buildWave(path3, 95f, amp3, wavePhase(t, 1.3f))

            val activeW = thumbX.coerceAtLeast(1f)
            val join = StrokeJoin.Round
            clipRect(left = -half, right = thumbX + half) {
                drawPath(path1, Brush.horizontalGradient(layer1, 0f, activeW), style = Stroke(1.dp.toPx(), cap = StrokeCap.Round, join = join))
                drawPath(path2, Brush.horizontalGradient(layer2, 0f, activeW), style = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round, join = join))
                drawPath(path3, Brush.horizontalGradient(baseline, 0f, activeW), style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = join))
                drawLine(Brush.horizontalGradient(baseline, 0f, activeW), Offset(0f, centerY), Offset(thumbX, centerY), trackPx, StrokeCap.Round)
            }
        }

        val thumbRadius = 7.5.dp.toPx()
        val thumbCenter = Offset(thumbX, centerY)
        drawCircle(primary.copy(alpha = 0.35f), thumbRadius + 3.5.dp.toPx(), thumbCenter)
        drawCircle(primary, thumbRadius, thumbCenter)
        drawCircle(Color.White.copy(alpha = 0.65f), thumbRadius, thumbCenter, style = Stroke(1.3.dp.toPx()))
    }
}

/**
 * LastWave Liquid Waveform Seekbar: breathing foreground wave + secondary phantom liquid wave
 * over a thick 9dp pill base track with a white-ringed thumb knob.
 */
@Composable
fun LiquidWaveformSeekbar(
    progress: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = true,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.secondary,
    inactiveColor: Color = Color.White.copy(alpha = 0.22f),
    onSeekFinished: (() -> Unit)? = null,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progress.coerceIn(0f, 1f)) }
    val shown = if (dragging) dragFraction else progress.coerceIn(0f, 1f)

    val primary = remember(primaryColor) { primaryColor.ensureLuminous(0.38f) }
    val secondary = remember(secondaryColor) { secondaryColor.ensureLuminous(0.32f) }
    val activeColors = remember(primary) {
        listOf(primary.shiftTonal(0.20f, 0.90f), primary.shiftTonal(-0.05f, 1.15f))
    }
    val phantomColors = remember(secondary) {
        listOf(secondary.shiftTonal(0.16f, 0.85f).copy(alpha = 0.56f), secondary.shiftTonal(-0.08f, 1.15f).copy(alpha = 0.38f))
    }

    val phase = if (isPlaying && !dragging) {
        val phaseTransition = rememberInfiniteTransition(label = "liquidWavePhase")
        phaseTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "liquidPhase",
        ).value
    } else 0f

    val ampScale by animateFloatAsState(
        targetValue = if (isPlaying && !dragging) 1f else 0f,
        animationSpec = tween(durationMillis = 320, easing = LinearEasing),
        label = "liquidAmp",
    )

    val maskPath = remember { Path() }
    val rectPath = remember { Path() }
    val pillPath = remember { Path() }
    val mainPath = remember { Path() }
    val phantomPath = remember { Path() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .horizontalSeekInput(
                onDragStateChanged = { dragging = it },
                onFractionUpdate = {
                    dragFraction = it
                    onSeek(it)
                },
                onCommit = { onSeekFinished?.invoke() },
            )
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val centerY = h / 2f
        val splitX = (shown * w).coerceIn(0f, w)
        val baseH = 9.dp.toPx()
        val corner = CornerRadius(baseH / 2f, baseH / 2f)
        val topOfBase = centerY - baseH / 2f
        val breathing = 0.85f + 0.15f * sin(phase)
        val ampPx = 12.dp.toPx() * breathing * ampScale

        drawRoundRect(
            color = inactiveColor,
            topLeft = Offset(0f, topOfBase),
            size = Size(w, baseH),
            cornerRadius = corner,
        )

        if (splitX > 0f) {
            rectPath.reset()
            rectPath.addRect(Rect(baseH / 2f, -100f, w, centerY))
            pillPath.reset()
            pillPath.addRoundRect(RoundRect(0f, topOfBase, w, topOfBase + baseH, corner))
            maskPath.reset()
            maskPath.op(rectPath, pillPath, PathOperation.Union)

            if (ampPx > 0.2f) {
                val freq = 4.6f * PI.toFloat()
                val step = 4f

                fun fillWave(path: Path, phaseVal: Float, waveAmp: Float) {
                    path.reset()
                    path.moveTo(0f, topOfBase)
                    var px = 0f
                    while (px <= splitX + step) {
                        val cx = px.coerceAtMost(splitX)
                        val originEase = smoothstepRange(0f, w * 0.14f, cx)
                        val knobEase = 1f - smoothstepRange((splitX - w * 0.14f).coerceAtLeast(0f), splitX.coerceAtLeast(1f), cx)
                        val crest = (0.5f - 0.5f * cos((cx / w) * freq - phaseVal)) * waveAmp * originEase * knobEase
                        path.lineTo(cx, topOfBase - crest)
                        px += step
                    }
                    path.lineTo(splitX, topOfBase + baseH)
                    path.lineTo(0f, topOfBase + baseH)
                    path.close()
                }

                fillWave(phantomPath, phase - 1.2f, ampPx * 0.72f)
                fillWave(mainPath, phase, ampPx)

                clipRect(left = 0f, right = splitX) {
                    drawPath(phantomPath, Brush.horizontalGradient(phantomColors, 0f, splitX.coerceAtLeast(1f)), style = Fill)
                    drawPath(mainPath, Brush.horizontalGradient(activeColors, 0f, splitX.coerceAtLeast(1f)), style = Fill)
                }
            }
            drawRoundRect(
                brush = Brush.horizontalGradient(activeColors, 0f, splitX.coerceAtLeast(1f)),
                topLeft = Offset(0f, topOfBase),
                size = Size(splitX, baseH),
                cornerRadius = corner,
            )
        }

        val knobRadius = 8.dp.toPx()
        val knobCenter = Offset(splitX, centerY)
        drawCircle(primary.copy(alpha = 0.30f), knobRadius + 4.dp.toPx(), knobCenter)
        drawCircle(primary, knobRadius, knobCenter)
        drawCircle(Color.White, knobRadius, knobCenter, style = Stroke(2.dp.toPx()))
    }
}

/**
 * Cubic Pin Bar Seekbar: tall 15dp active fill over a slim 3dp background rail.
 */
@Composable
fun PinBarSeekbar(
    progress: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    inactiveColor: Color = Color.White.copy(alpha = 0.24f),
    onSeekFinished: (() -> Unit)? = null,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progress.coerceIn(0f, 1f)) }
    val shown = if (dragging) dragFraction else progress.coerceIn(0f, 1f)
    val thumbR by animateDpAsState(if (dragging) 8.dp else 4.dp, tween(150), label = "pinThumb")

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .horizontalSeekInput(
                onDragStateChanged = { dragging = it },
                onFractionUpdate = {
                    dragFraction = it
                    onSeek(it)
                },
                onCommit = { onSeekFinished?.invoke() },
            )
    ) {
        val railH = 3.dp.toPx()
        val fillH = if (dragging) 8.dp.toPx() else 15.dp.toPx()
        val centerY = size.height / 2f

        drawRoundRect(
            color = inactiveColor,
            topLeft = Offset(0f, centerY - railH / 2f),
            size = Size(size.width, railH),
            cornerRadius = CornerRadius(railH / 2f, railH / 2f),
        )
        val fillW = (size.width * shown).coerceIn(0f, size.width)
        if (fillW > 0f) {
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(0f, centerY - fillH / 2f),
                size = Size(fillW, fillH),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            )
        }
        drawCircle(
            color = activeColor,
            radius = thumbR.toPx(),
            center = Offset(fillW, centerY),
        )
    }
}

/**
 * Cubic Bodied Bar Seekbar: bold 15dp rounded block track that slims down with a crisp scrubber while dragging.
 */
@Composable
fun BodiedBarSeekbar(
    progress: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    inactiveColor: Color = Color.White.copy(alpha = 0.22f),
    onSeekFinished: (() -> Unit)? = null,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progress.coerceIn(0f, 1f)) }
    val shown = if (dragging) dragFraction else progress.coerceIn(0f, 1f)

    val barH by animateDpAsState(if (dragging) 6.dp else 15.dp, tween(150), label = "bodiedBarH")
    val thumbR by animateDpAsState(if (dragging) 8.dp else 0.dp, tween(150), label = "bodiedThumbR")

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .horizontalSeekInput(
                onDragStateChanged = { dragging = it },
                onFractionUpdate = {
                    dragFraction = it
                    onSeek(it)
                },
                onCommit = { onSeekFinished?.invoke() },
            )
    ) {
        val h = barH.toPx()
        val top = (size.height - h) / 2f
        val corner = CornerRadius(h / 2f, h / 2f)

        drawRoundRect(
            color = inactiveColor,
            topLeft = Offset(0f, top),
            size = Size(size.width, h),
            cornerRadius = corner,
        )
        val fillW = (size.width * shown).coerceIn(0f, size.width)
        if (fillW > 0f) {
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(0f, top),
                size = Size(fillW, h),
                cornerRadius = corner,
            )
        }
        val r = thumbR.toPx()
        if (r > 0.5f) {
            drawCircle(color = Color.White, radius = r, center = Offset(fillW, size.height / 2f))
        }
    }
}

/**
 * Animated Equalizer Bars Seekbar: vertical capsule bars that bounce gently while playing and
 * fill up to the current playback progress.
 */
@Composable
fun AudioBarsSeekbar(
    progress: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = true,
    barCount: Int = 40,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    inactiveColor: Color = Color.White.copy(alpha = 0.25f),
    onSeekFinished: (() -> Unit)? = null,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progress.coerceIn(0f, 1f)) }
    val shown = if (dragging) dragFraction else progress.coerceIn(0f, 1f)

    val phase = if (isPlaying) {
        val phaseTransition = rememberInfiniteTransition(label = "audioBars")
        phaseTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "audioBarsPhase",
        ).value
    } else 0f
    val motionWeight by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.15f,
        animationSpec = tween(250),
        label = "audioBarsMotion",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .horizontalSeekInput(
                onDragStateChanged = { dragging = it },
                onFractionUpdate = {
                    dragFraction = it
                    onSeek(it)
                },
                onCommit = { onSeekFinished?.invoke() },
            )
    ) {
        val count = barCount.coerceAtLeast(12)
        val slotW = size.width / count
        val barW = (slotW * 0.54f).coerceAtLeast(2.dp.toPx())
        val centerY = size.height / 2f

        for (i in 0 until count) {
            val baseShape = abs(sin(i * 1.45f) * 0.5f + sin(i * 0.62f + 1.1f) * 0.5f)
            val livePulse = if (isPlaying) {
                0.22f * motionWeight * sin(phase + i * 0.55f)
            } else 0f
            val normalizedH = (0.28f + 0.62f * baseShape + livePulse).coerceIn(0.18f, 0.96f)
            val barH = size.height * normalizedH
            val x = i * slotW + (slotW - barW) / 2f
            val barFraction = (i + 0.5f) / count
            val isActive = barFraction <= shown
            drawRoundRect(
                color = if (isActive) activeColor else inactiveColor,
                topLeft = Offset(x, centerY - barH / 2f),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}

/**
 * Multi-stop vibrant spectrum bar seekbar with subtle glow head.
 */
@Composable
fun ColoredBarSeekbar(
    progress: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    spectrumColors: List<Color> = listOf(
        Color(0xFFEC4899),
        Color(0xFFA855F7),
        Color(0xFF38BDF8),
        Color(0xFF34D399),
        Color(0xFFFACC15),
    ),
    inactiveColor: Color = Color.White.copy(alpha = 0.20f),
    onSeekFinished: (() -> Unit)? = null,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progress.coerceIn(0f, 1f)) }
    val shown = if (dragging) dragFraction else progress.coerceIn(0f, 1f)
    val trackH by animateDpAsState(if (dragging) 9.dp else 6.dp, tween(150), label = "coloredBarH")

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .horizontalSeekInput(
                onDragStateChanged = { dragging = it },
                onFractionUpdate = {
                    dragFraction = it
                    onSeek(it)
                },
                onCommit = { onSeekFinished?.invoke() },
            )
    ) {
        val h = trackH.toPx()
        val centerY = size.height / 2f
        val top = centerY - h / 2f
        val corner = CornerRadius(h / 2f, h / 2f)

        drawRoundRect(
            color = inactiveColor,
            topLeft = Offset(0f, top),
            size = Size(size.width, h),
            cornerRadius = corner,
        )

        val fillW = (size.width * shown).coerceIn(0f, size.width)
        if (fillW > 0f) {
            drawRoundRect(
                brush = Brush.horizontalGradient(colors = spectrumColors, startX = 0f, endX = size.width),
                topLeft = Offset(0f, top),
                size = Size(fillW, h),
                cornerRadius = corner,
            )
        }

        val thumbR = if (dragging) 8.dp.toPx() else 6.dp.toPx()
        drawCircle(Color.White.copy(alpha = 0.35f), thumbR + 3.dp.toPx(), Offset(fillW, centerY))
        drawCircle(Color.White, thumbR, Offset(fillW, centerY))
    }
}

/**
 * Cubic Ocean Seekbar: flowing sinusoidal ocean wave that flattens cleanly on scrub with a vertical
 * capsule scrubber.
 */
@Composable
fun OceanSeekbar(
    progress: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = true,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    inactiveColor: Color = Color.White.copy(alpha = 0.22f),
    onSeekFinished: (() -> Unit)? = null,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progress.coerceIn(0f, 1f)) }
    val shown = if (dragging) dragFraction else progress.coerceIn(0f, 1f)

    val ampDp by animateDpAsState(if (dragging || !isPlaying) 0.dp else 3.dp, tween(200), label = "oceanAmp")
    val scrubberH by animateDpAsState(if (dragging) 20.dp else 14.dp, tween(150), label = "oceanThumbH")

    val waveShift = if (isPlaying && !dragging) {
        val infiniteTransition = rememberInfiniteTransition(label = "oceanWave")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "oceanWaveShift",
        ).value
    } else 0f

    val wavePath = remember { Path() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .horizontalSeekInput(
                onDragStateChanged = { dragging = it },
                onFractionUpdate = {
                    dragFraction = it
                    onSeek(it)
                },
                onCommit = { onSeekFinished?.invoke() },
            )
    ) {
        val centerY = size.height / 2f
        val fillX = (shown * size.width).coerceIn(0f, size.width)
        val railStroke = 3.dp.toPx()

        drawLine(
            color = inactiveColor,
            start = Offset(fillX, centerY),
            end = Offset(size.width, centerY),
            strokeWidth = railStroke,
            cap = StrokeCap.Round,
        )

        if (fillX > 0f) {
            val amp = ampDp.toPx()
            wavePath.reset()
            wavePath.moveTo(0f, centerY)
            var x = 0f
            val step = 3f
            val k = (2.0 * PI / 26.dp.toPx()).toFloat()
            while (x < fillX) {
                val y = centerY + sin(x * k - waveShift) * amp
                wavePath.lineTo(x, y)
                x += step
            }
            wavePath.lineTo(fillX, centerY + sin(fillX * k - waveShift) * amp)
            drawPath(
                path = wavePath,
                color = activeColor,
                style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        val thumbW = 6.dp.toPx()
        val thumbH = scrubberH.toPx()
        drawRoundRect(
            color = activeColor,
            topLeft = Offset(fillX - thumbW / 2f, centerY - thumbH / 2f),
            size = Size(thumbW, thumbH),
            cornerRadius = CornerRadius(thumbW / 2f, thumbW / 2f),
        )
    }
}

/**
 * Cubic Liquid Arc curved touch scrubber that arcs cleanly under artwork.
 * Supports dragging along the curved arc using radial angle math (`atan2`).
 */
@Composable
fun ArcTouchSeekbar(
    progress: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    inactiveColor: Color = Color.White.copy(alpha = 0.22f),
    strokeWidth: Dp = 6.dp,
    onSeekFinished: (() -> Unit)? = null,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progress.coerceIn(0f, 1f)) }
    val shown = if (dragging) dragFraction else progress.coerceIn(0f, 1f)

    // Bottom arc spans 160° -> 20° (sweep = -140° in screen coords: left-bottom to right-bottom).
    val startAngle = 160f
    val totalSweep = -140f

    Box(modifier = modifier.fillMaxWidth().height(92.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val center = Offset(size.width / 2f, -size.height * 0.55f)
                        val f = liquidArcFraction(offset, center)
                        onSeek(f)
                        onSeekFinished?.invoke()
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            val center = Offset(size.width / 2f, -size.height * 0.55f)
                            dragFraction = liquidArcFraction(offset, center)
                            onSeek(dragFraction)
                        },
                        onDrag = { change, _ ->
                            val center = Offset(size.width / 2f, -size.height * 0.55f)
                            dragFraction = liquidArcFraction(change.position, center)
                            onSeek(dragFraction)
                            change.consume()
                        },
                        onDragEnd = {
                            dragging = false
                            onSeekFinished?.invoke()
                        },
                        onDragCancel = {
                            dragging = false
                            onSeekFinished?.invoke()
                        },
                    )
                }
        ) {
            val strokePx = strokeWidth.toPx()
            val arcCenter = Offset(size.width / 2f, -size.height * 0.55f)
            val radius = (size.height * 1.32f).coerceAtMost(size.width * 0.62f)
            val topLeft = Offset(arcCenter.x - radius, arcCenter.y - radius)
            val arcSize = Size(radius * 2f, radius * 2f)

            drawArc(
                color = inactiveColor,
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            drawArc(
                color = activeColor,
                startAngle = startAngle,
                sweepAngle = totalSweep * shown,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            val thumbAngleRad = Math.toRadians((startAngle + totalSweep * shown).toDouble())
            val thumbCenter = Offset(
                x = arcCenter.x + (radius * cos(thumbAngleRad)).toFloat(),
                y = arcCenter.y + (radius * sin(thumbAngleRad)).toFloat(),
            )
            val thumbR = if (dragging) 9.dp.toPx() else 7.dp.toPx()
            drawCircle(activeColor.copy(alpha = 0.35f), thumbR + 4.dp.toPx(), thumbCenter)
            drawCircle(Color.White, thumbR, thumbCenter)
            drawCircle(activeColor, thumbR * 0.62f, thumbCenter)
        }
    }
}

private fun Modifier.horizontalSeekInput(
    onDragStateChanged: (Boolean) -> Unit,
    onFractionUpdate: (Float) -> Unit,
    onCommit: () -> Unit,
): Modifier = this
    .pointerInput(Unit) {
        detectTapGestures { offset ->
            val w = size.width.toFloat().coerceAtLeast(1f)
            onFractionUpdate((offset.x / w).coerceIn(0f, 1f))
            onCommit()
        }
    }
    .pointerInput(Unit) {
        detectHorizontalDragGestures(
            onDragStart = { offset ->
                onDragStateChanged(true)
                val w = size.width.toFloat().coerceAtLeast(1f)
                onFractionUpdate((offset.x / w).coerceIn(0f, 1f))
            },
            onHorizontalDrag = { change, _ ->
                val w = size.width.toFloat().coerceAtLeast(1f)
                onFractionUpdate((change.position.x / w).coerceIn(0f, 1f))
                change.consume()
            },
            onDragEnd = {
                onDragStateChanged(false)
                onCommit()
            },
            onDragCancel = {
                onDragStateChanged(false)
                onCommit()
            },
        )
    }

private fun liquidArcFraction(offset: Offset, center: Offset): Float {
    var degrees = Math.toDegrees(
        atan2((offset.y - center.y).toDouble(), (offset.x - center.x).toDouble())
    ).toFloat()
    if (degrees < 0f) degrees += 360f
    val relative = (160f - degrees + 360f) % 360f
    return when {
        relative <= 140f -> (relative / 140f).coerceIn(0f, 1f)
        relative < 250f -> 1f
        else -> 0f
    }
}

private fun smootherstep(t: Float): Float {
    val c = t.coerceIn(0f, 1f)
    return c * c * c * (c * (c * 6f - 15f) + 10f)
}

private fun smoothstepRange(edge0: Float, edge1: Float, x: Float): Float {
    val denom = (edge1 - edge0).takeIf { abs(it) > 1e-4f } ?: 1f
    val t = ((x - edge0) / denom).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun wavePhase(seconds: Float, periodSeconds: Float): Float {
    val cycles = seconds / periodSeconds
    return (cycles - kotlin.math.floor(cycles)) * (2.0 * PI).toFloat()
}

private fun Color.ensureLuminous(minBrightness: Float): Color {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(this.toArgb(), hsv)
    if (hsv[2] < minBrightness) {
        hsv[2] = minBrightness
    }
    return Color(AndroidColor.HSVToColor(hsv))
}

private fun Color.shiftTonal(lightnessDelta: Float, saturationScale: Float): Color {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(this.toArgb(), hsv)
    val origSat = hsv[1]
    hsv[1] = (hsv[1] * saturationScale).coerceIn(if (origSat > 0.05f) 0.15f else 0f, 1f)
    hsv[2] = (hsv[2] + lightnessDelta).coerceIn(0.25f, 1f)
    return Color(AndroidColor.HSVToColor(hsv))
}
