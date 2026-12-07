package dev.auralis.studio.ui.experience.shared

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

// ── Cassette skeuomorphic palette (Cubic reference) ──
private val CassetteShellTop = Color(0xFF5A4B3D)
private val CassetteShellMid = Color(0xFF3B3128)
private val CassetteShellBottom = Color(0xFF262019)
private val CassetteCream = Color(0xFFF2E7D0)
private val CassetteCreamDark = Color(0xFFE4D6BC)
private val CassetteLabelBorder = Color(0xFFC9B999)
private val CassetteWindow = Color(0xFF241D15)
private val CassetteSpool = Color(0xFF14100B)
private val CassetteHub = Color(0xFFEFE6D2)
private val CassetteInk = Color(0xFF3A2F24)

/**
 * Vinyl Turntable Surface: spinning grooved vinyl disc with center album art label +
 * articulated metallic tonearm that smoothly drops onto the record when [isPlaying] is true.
 */
@Composable
fun VinylTurntableSurface(
    artworkUri: String?,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onTogglePlay: (() -> Unit)? = null,
) {
    val rotationDeg = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastNanos = -1L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos > 0L) {
                    val deltaSec = (now - lastNanos) / 1_000_000_000f
                    rotationDeg.floatValue = (rotationDeg.floatValue + deltaSec * 28f) % 360f
                }
                lastNanos = now
            }
            delay(16L)
        }
    }

    val tonearmAngle by animateFloatAsState(
        targetValue = if (isPlaying) 24f else 0f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "tonearmDrop",
    )

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .let { mod -> if (onTogglePlay != null) mod.clickable(onClick = onTogglePlay) else mod },
        contentAlignment = Alignment.Center,
    ) {
        val discSize = minOf(maxWidth, maxHeight) * 0.90f

        // Platter shadow
        Box(
            modifier = Modifier
                .size(discSize)
                .shadow(22.dp, CircleShape)
                .clip(CircleShape)
                .background(Color(0xFF0E0E13))
        )

        // Spinning Vinyl Disc + Grooves
        Canvas(
            modifier = Modifier
                .size(discSize)
                .graphicsLayer { rotationZ = rotationDeg.floatValue }
        ) {
            val r = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Outer vinyl base
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF1E1E24), Color(0xFF0A0A0D), Color(0xFF15151B)),
                    center = center,
                    radius = r,
                ),
                radius = r,
                center = center,
            )

            // Subtle specular sheen wedges
            drawArc(
                brush = Brush.sweepGradient(
                    0.00f to Color.Transparent,
                    0.12f to Color.White.copy(alpha = 0.09f),
                    0.22f to Color.Transparent,
                    0.52f to Color.Transparent,
                    0.62f to Color.White.copy(alpha = 0.08f),
                    0.74f to Color.Transparent,
                    1.00f to Color.Transparent,
                ),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = true,
            )

            // Micro-grooves
            val grooveStart = r * 0.44f
            val grooveEnd = r * 0.95f
            val grooveCount = 18
            for (i in 0 until grooveCount) {
                val frac = i.toFloat() / grooveCount
                val gr = grooveStart + (grooveEnd - grooveStart) * frac
                drawCircle(
                    color = Color.White.copy(alpha = if (i % 3 == 0) 0.09f else 0.04f),
                    radius = gr,
                    center = center,
                    style = Stroke(width = 1.dp.toPx()),
                )
            }

            // Outer rim highlight
            drawCircle(
                color = Color.White.copy(alpha = 0.14f),
                radius = r - 1.5.dp.toPx(),
                center = center,
                style = Stroke(width = 2.dp.toPx()),
            )
        }

        // Rotating Center Label Artwork + Spindle
        Box(
            modifier = Modifier
                .size(discSize * 0.42f)
                .graphicsLayer { rotationZ = rotationDeg.floatValue }
                .clip(CircleShape)
                .border(2.5.dp, accentColor.copy(alpha = 0.7f), CircleShape)
                .background(Color(0xFF1E2238)),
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
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.size(36.dp),
                )
            }
            // Center spindle hole
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0D0E15))
                    .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape)
            )
        }

        // Articulated Tonearm (top-right pivot)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pivot = Offset(size.width * 0.86f, size.height * 0.14f)
            val armLength = size.minDimension * 0.50f

            // Pivot housing
            drawCircle(Color(0xFF2B2C34), radius = 16.dp.toPx(), center = pivot)
            drawCircle(Color(0xFF9CA3AF), radius = 11.dp.toPx(), center = pivot, style = Stroke(2.dp.toPx()))

            rotate(degrees = tonearmAngle, pivot = pivot) {
                val elbow = Offset(pivot.x - armLength * 0.14f, pivot.y + armLength * 0.68f)
                val stylus = Offset(elbow.x - armLength * 0.24f, elbow.y + armLength * 0.20f)
                val counterweight = Offset(pivot.x + armLength * 0.05f, pivot.y - armLength * 0.18f)

                // Shadow
                drawLine(Color.Black.copy(alpha = 0.35f), pivot + Offset(3f, 5f), elbow + Offset(3f, 5f), 6.dp.toPx(), StrokeCap.Round)
                drawLine(Color.Black.copy(alpha = 0.35f), elbow + Offset(3f, 5f), stylus + Offset(3f, 5f), 5.dp.toPx(), StrokeCap.Round)

                // Counterweight
                drawLine(Color(0xFF6B7280), pivot, counterweight, 8.dp.toPx(), StrokeCap.Round)

                // Metallic tonearm shaft
                drawLine(Color(0xFFD1D5DB), pivot, elbow, 5.dp.toPx(), StrokeCap.Round)
                drawLine(Color(0xFFE5E7EB), elbow, stylus, 4.5.dp.toPx(), StrokeCap.Round)

                // Headshell cartridge
                drawRoundRect(
                    color = accentColor,
                    topLeft = stylus - Offset(7.dp.toPx(), 4.dp.toPx()),
                    size = Size(14.dp.toPx(), 10.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                )
            }
            drawCircle(Color(0xFFE5E7EB), radius = 5.dp.toPx(), center = pivot)
        }
    }
}

/**
 * Cubic Skeuomorphic Cassette Tape Surface (`#5A4B3D` / `#F2E7D0`), dual rotating spools,
 * tape transfer window with album art, and optional integrated cassette waveform card.
 */
@Composable
fun CassetteTapeSurface(
    artworkUri: String?,
    progress: Float,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    accentColor: Color = Color(0xFFE67E22),
    sideLabel: String = "A",
    tapeBadge: String = "60",
    showWaveformCard: Boolean = true,
    positionLabel: String = "",
    durationLabel: String = "",
    onSeek: ((Float) -> Unit)? = null,
) {
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        while (true) {
            rotation.animateTo(
                targetValue = rotation.value + 360f,
                animationSpec = tween(durationMillis = 3000, easing = LinearEasing),
            )
        }
    }
    val smoothProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 300, easing = LinearEasing),
        label = "cassetteProgress",
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.55f)
        ) {
            val boxW = maxWidth
            val boxH = maxHeight

            Canvas(Modifier.fillMaxSize()) {
                drawCassetteShellBase()
            }

            if (!artworkUri.isNullOrBlank()) {
                AsyncImage(
                    model = artworkUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .offset(x = boxW * 0.075f, y = boxH * 0.075f)
                        .size(width = boxW * 0.83f, height = boxH * 0.545f)
                        .clip(RoundedCornerShape(boxW * 0.02f))
                        .alpha(0.24f),
                )
            }

            Canvas(Modifier.fillMaxSize()) {
                drawCassetteReelsAndWindow(
                    progress = smoothProgress,
                    rotationDegrees = rotation.value,
                    accent = accentColor,
                )
            }

            // Miniature sleeve stamp inside top-left of cream label
            if (!artworkUri.isNullOrBlank()) {
                AsyncImage(
                    model = artworkUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .offset(x = boxW * 0.10f, y = boxH * 0.10f)
                        .size(width = boxW * 0.055f, height = boxH * 0.085f)
                        .clip(RoundedCornerShape(boxW * 0.008f))
                        .border(1.dp, CassetteInk.copy(alpha = 0.6f), RoundedCornerShape(boxW * 0.008f)),
                )
            }

            Text(
                text = sideLabel,
                color = CassetteInk,
                fontWeight = FontWeight.Black,
                fontSize = (boxW.value * 0.045f).coerceIn(11f, 20f).sp,
                modifier = Modifier.offset(x = boxW * 0.182f, y = boxH * 0.095f),
            )
            Text(
                text = tapeBadge,
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = (boxW.value * 0.050f).coerceIn(11f, 22f).sp,
                modifier = Modifier.offset(x = boxW * 0.82f, y = boxH * 0.465f),
            )
        }

        if (showWaveformCard) {
            Spacer(Modifier.height(12.dp))
            CassetteWaveformBarCard(
                progress = smoothProgress,
                accentColor = accentColor,
                positionLabel = positionLabel,
                durationLabel = durationLabel,
                onSeek = onSeek,
            )
        }
    }
}

@Composable
private fun CassetteWaveformBarCard(
    progress: Float,
    accentColor: Color,
    positionLabel: String,
    durationLabel: String,
    onSeek: ((Float) -> Unit)?,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .background(CassetteCream)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        if (positionLabel.isNotBlank() || durationLabel.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(positionLabel, color = CassetteInk, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text(durationLabel, color = CassetteInk, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(4.dp))
        }
        AudioBarsSeekbar(
            progress = progress,
            onSeek = { onSeek?.invoke(it) },
            isPlaying = false,
            barCount = 34,
            activeColor = accentColor,
            inactiveColor = CassetteInk.copy(alpha = 0.25f),
            modifier = Modifier.height(32.dp),
        )
    }
}

/**
 * Cubic Ring Progress Surface: circular artwork wrapped in an animated rainbow perimeter progress ring
 * with radial touch scrubbing.
 */
@Composable
fun RingProgressSurface(
    artworkUri: String?,
    progress: Float,
    onSeek: ((Float) -> Unit)? = null,
    modifier: Modifier = Modifier,
    ringStrokeWidth: Dp = 5.dp,
    rainbowColors: List<Color> = listOf(
        Color(0xFF7C3AED),
        Color(0xFFEC4899),
        Color(0xFF22D3EE),
        Color(0xFF34D399),
        Color(0xFF7C3AED),
    ),
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progress.coerceIn(0f, 1f)) }
    val shown = if (dragging) dragFraction else progress.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .let { mod ->
                if (onSeek == null) mod
                else mod
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val center = Offset(size.width / 2f, size.height / 2f)
                            onSeek(ringTouchFraction(offset, center))
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                dragging = true
                                val center = Offset(size.width / 2f, size.height / 2f)
                                dragFraction = ringTouchFraction(offset, center)
                                onSeek(dragFraction)
                            },
                            onDrag = { change, _ ->
                                val center = Offset(size.width / 2f, size.height / 2f)
                                dragFraction = ringTouchFraction(change.position, center)
                                onSeek(dragFraction)
                                change.consume()
                            },
                            onDragEnd = { dragging = false },
                            onDragCancel = { dragging = false },
                        )
                    }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(ringStrokeWidth + 10.dp)
                .shadow(16.dp, CircleShape)
                .clip(CircleShape)
                .background(Color(0xFF171A2B)),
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
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.size(48.dp),
                )
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = ringStrokeWidth.toPx()
            val inset = strokePx + 3.dp.toPx()
            val diameter = size.minDimension - inset * 2f
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            val brush = Brush.sweepGradient(rainbowColors)

            drawArc(
                brush = brush,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
                alpha = 0.20f,
            )

            val sweep = 360f * shown
            drawArc(
                brush = brush,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            val angleRad = Math.toRadians((-90f + sweep).toDouble())
            val radius = diameter / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val dotCenter = Offset(
                center.x + (radius * cos(angleRad)).toFloat(),
                center.y + (radius * sin(angleRad)).toFloat(),
            )
            val dotR = if (dragging) 8.dp.toPx() else 6.dp.toPx()
            drawCircle(Color.White.copy(alpha = 0.35f), dotR + 3.dp.toPx(), dotCenter)
            drawCircle(Color.White, dotR, dotCenter)
        }
    }
}

/**
 * BitChord 6x6 Averaged Blurred Sleeve Backdrop: samples a 6x6 color grid from [artworkUri] and
 * blends overlapping radial cells with smooth color transitions and gentle ambient drift.
 */
@Composable
fun ArtworkMeshBackdrop(
    artworkUri: String?,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = true,
    blurRadius: Dp = 44.dp,
    scrimAlpha: Float = 0.36f,
) {
    val sampled = rememberArtworkMeshGrid(artworkUri, rows = 6, cols = 6)
    val animatedCells = List(sampled.size.coerceAtMost(36)) { index ->
        animateColorAsState(
            targetValue = sampled[index],
            animationSpec = tween(durationMillis = 900),
            label = "meshCell$index",
        ).value
    }

    val driftClock = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var startNanos = -1L
        val base = driftClock.floatValue
        while (true) {
            withFrameNanos { now ->
                if (startNanos < 0L) startNanos = now
                driftClock.floatValue = base + (now - startNanos) / 1_000_000_000f
            }
            delay(36L)
        }
    }

    Box(modifier = modifier.background(Color(0xFF0A0B12))) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .blur(blurRadius)
        ) {
            val w = size.width
            val h = size.height
            val t = driftClock.floatValue
            val baseColor = animatedCells.firstOrNull()?.let { lerp(it, Color.Black, 0.55f) } ?: Color(0xFF101325)
            drawRect(baseColor)

            val rows = 6
            val cols = 6
            if (animatedCells.size >= rows * cols) {
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val idx = r * cols + c
                        val cellColor = animatedCells[idx]
                        val nx = (c + 0.5f) / cols + 0.05f * sin(t * 0.4f + idx * 0.7f)
                        val ny = (r + 0.5f) / rows + 0.05f * cos(t * 0.35f + idx * 0.5f)
                        val center = Offset(w * nx, h * ny)
                        val radius = maxOf(w / cols, h / rows) * 1.45f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(cellColor.copy(alpha = 0.85f), Color.Transparent),
                                center = center,
                                radius = radius,
                            ),
                            radius = radius,
                            center = center,
                        )
                    }
                }
            } else {
                animatedCells.forEachIndexed { idx, color ->
                    val center = Offset(
                        w * (0.25f + 0.5f * (idx % 2)),
                        h * (0.25f + 0.5f * (idx / 2 % 2)),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(color.copy(alpha = 0.85f), Color.Transparent),
                            center = center,
                            radius = maxOf(w, h) * 0.72f,
                        ),
                        radius = maxOf(w, h) * 0.72f,
                        center = center,
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = scrimAlpha * 0.6f),
                            Color.Transparent,
                            Color.Black.copy(alpha = scrimAlpha * 1.25f),
                        )
                    )
                )
        )
    }
}

private fun DrawScope.drawCassetteShellBase() {
    val width = size.width
    val height = size.height

    // Layered drop shadow
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.14f),
        topLeft = Offset(width * 0.035f, height * 0.075f),
        size = Size(width * 0.965f, height * 0.925f),
        cornerRadius = CornerRadius(width * 0.055f, width * 0.055f),
    )

    val shellTopLeft = Offset(width * 0.005f, 0f)
    val shellSize = Size(width * 0.97f, height * 0.955f)
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(CassetteShellTop, CassetteShellMid, CassetteShellBottom)),
        topLeft = shellTopLeft,
        size = shellSize,
        cornerRadius = CornerRadius(width * 0.045f, width * 0.045f),
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.12f),
        topLeft = shellTopLeft,
        size = shellSize,
        cornerRadius = CornerRadius(width * 0.045f, width * 0.045f),
        style = Stroke(width = width * 0.003f),
    )

    // 4 Corner screws
    for ((x, y) in listOf(0.045f to 0.07f, 0.935f to 0.07f, 0.045f to 0.87f, 0.935f to 0.87f)) {
        val c = Offset(width * x, height * y)
        drawCircle(Color(0xFF1C1712), radius = width * 0.016f, center = c)
        drawLine(Color(0xFF54463A), c - Offset(width * 0.008f, 0f), c + Offset(width * 0.008f, 0f), strokeWidth = width * 0.004f)
    }

    // Cream Label
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(CassetteCream, CassetteCreamDark)),
        topLeft = Offset(width * 0.075f, height * 0.075f),
        size = Size(width * 0.83f, height * 0.545f),
        cornerRadius = CornerRadius(width * 0.02f, width * 0.02f),
    )
}

private fun DrawScope.drawCassetteReelsAndWindow(
    progress: Float,
    rotationDegrees: Float,
    accent: Color,
) {
    val width = size.width
    val height = size.height

    drawRoundRect(
        color = CassetteLabelBorder,
        topLeft = Offset(width * 0.075f, height * 0.075f),
        size = Size(width * 0.83f, height * 0.545f),
        cornerRadius = CornerRadius(width * 0.02f, width * 0.02f),
        style = Stroke(width = width * 0.004f),
    )
    drawRect(
        color = accent,
        topLeft = Offset(width * 0.075f, height * 0.455f),
        size = Size(width * 0.83f, height * 0.105f),
    )

    val windowTopLeft = Offset(width * 0.285f, height * 0.155f)
    val windowSize = Size(width * 0.43f, height * 0.27f)
    val windowRadius = width * 0.02f
    drawRoundRect(color = CassetteWindow, topLeft = windowTopLeft, size = windowSize, cornerRadius = CornerRadius(windowRadius, windowRadius))

    val windowPath = Path().apply {
        addRoundRect(
            RoundRect(
                left = windowTopLeft.x,
                top = windowTopLeft.y,
                right = windowTopLeft.x + windowSize.width,
                bottom = windowTopLeft.y + windowSize.height,
                cornerRadius = CornerRadius(windowRadius, windowRadius),
            )
        )
    }

    val reelY = height * 0.29f
    val leftCenter = Offset(width * 0.385f, reelY)
    val rightCenter = Offset(width * 0.615f, reelY)
    val minSpool = width * 0.055f
    val maxSpool = width * 0.115f
    val leftSpool = minSpool + (maxSpool - minSpool) * (1f - progress)
    val rightSpool = minSpool + (maxSpool - minSpool) * progress

    clipPath(windowPath) {
        drawLine(
            CassetteSpool,
            Offset(leftCenter.x, windowTopLeft.y + windowSize.height - height * 0.02f),
            Offset(rightCenter.x, windowTopLeft.y + windowSize.height - height * 0.02f),
            strokeWidth = height * 0.026f,
        )
        for ((center, spool) in listOf(leftCenter to leftSpool, rightCenter to rightSpool)) {
            drawCircle(CassetteSpool, radius = spool, center = center)
            drawCircle(Color.White.copy(alpha = 0.07f), radius = spool * 0.78f, center = center, style = Stroke(1.2f))
            val hubRadius = width * 0.036f
            drawCircle(CassetteHub, radius = hubRadius, center = center)
            drawCircle(CassetteSpool, radius = hubRadius * 0.50f, center = center)
            rotate(degrees = rotationDegrees, pivot = center) {
                for (tooth in 0 until 6) {
                    val angle = Math.toRadians((tooth * 60).toDouble())
                    val inner = Offset(
                        center.x + (hubRadius * 0.45f * cos(angle)).toFloat(),
                        center.y + (hubRadius * 0.45f * sin(angle)).toFloat(),
                    )
                    val outer = Offset(
                        center.x + (hubRadius * 0.85f * cos(angle)).toFloat(),
                        center.y + (hubRadius * 0.85f * sin(angle)).toFloat(),
                    )
                    drawLine(CassetteSpool, inner, outer, strokeWidth = width * 0.006f, cap = StrokeCap.Round)
                }
            }
        }
    }

    // Bottom trapezoid tape head shield
    val bridgePath = Path().apply {
        moveTo(width * 0.21f, height * 0.955f)
        lineTo(width * 0.255f, height * 0.72f)
        lineTo(width * 0.725f, height * 0.72f)
        lineTo(width * 0.77f, height * 0.955f)
        close()
    }
    drawPath(bridgePath, color = Color(0xFF1F1A14))
    drawPath(bridgePath, color = Color.White.copy(alpha = 0.08f), style = Stroke(width = 1.dp.toPx()))
}

private fun ringTouchFraction(offset: Offset, center: Offset): Float {
    var deg = Math.toDegrees(atan2((offset.y - center.y).toDouble(), (offset.x - center.x).toDouble())).toFloat()
    if (deg < 0f) deg += 360f
    // Top is -90° / 270°. Map clockwise starting from top (270° -> 0.0, 0° -> 0.25, etc.)
    val clockwiseFromTop = (deg - 270f + 360f) % 360f
    return (clockwiseFromTop / 360f).coerceIn(0f, 1f)
}
