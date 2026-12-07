package dev.auralis.studio.ui.experience.shared

import android.graphics.Bitmap
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Selectable animated player backdrops unified across BitChord, Cubic, LastWave, and Lyrune.
 */
enum class BackdropShaderStyle(val label: String) {
    ArtworkMesh("Artwork Mesh"),
    FluidWave("Fluid Wave"),
    MesmerizingLens("Mesmerizing Lens"),
    PurpleLiquid("Purple Liquid"),
    OilFlow("Oil Flow"),
    GoldenMagma("Golden Magma"),
    BlackCherryCosmos("Black Cherry Cosmos"),
    BlurredCover("Blurred Cover"),
}

/**
 * Renders an animated backdrop using AGSL [RuntimeShader] on API 33+ with smooth Canvas
 * multi-radial/wave fallbacks on API 26-32, plus real artwork blur for [BackdropShaderStyle.BlurredCover].
 */
@Composable
fun AnimatedShaderBackground(
    style: BackdropShaderStyle,
    modifier: Modifier = Modifier,
    artworkUri: String? = null,
    palette: ArtworkVisualPalette? = null,
    isPlaying: Boolean = true,
    blurStrength: Dp = 42.dp,
    scrimAlpha: Float = 0.42f,
) {
    val resolvedPalette = palette ?: rememberArtworkVisualPalette(artworkUri)
    val meshGrid = if (style == BackdropShaderStyle.ArtworkMesh) {
        rememberArtworkMeshGrid(artworkUri)
    } else {
        emptyList()
    }

    val clockSeconds = remember { mutableFloatStateOf(0f) }
    val shouldAnimate = isPlaying && style != BackdropShaderStyle.BlurredCover
    LaunchedEffect(shouldAnimate, style) {
        if (!shouldAnimate) return@LaunchedEffect
        var startNanos = -1L
        val baseTime = clockSeconds.floatValue
        while (true) {
            withFrameNanos { now ->
                if (startNanos < 0L) startNanos = now
                clockSeconds.floatValue = baseTime + ((now - startNanos) / 1_000_000_000f)
            }
            delay(28L)
        }
    }

    Box(modifier = modifier.background(resolvedPalette.darkBackdrop)) {
        if (style == BackdropShaderStyle.BlurredCover) {
            BlurredCoverBackdrop(
                artworkUri = artworkUri,
                palette = resolvedPalette,
                blurStrength = blurStrength,
                scrimAlpha = scrimAlpha,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val colors = remember(style, resolvedPalette, meshGrid) {
                resolveShaderColors(style, resolvedPalette, meshGrid)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                AgslShaderBackdrop(
                    style = style,
                    colors = colors,
                    timeProvider = { clockSeconds.floatValue },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                CanvasFallbackBackdrop(
                    style = style,
                    colors = colors,
                    timeProvider = { clockSeconds.floatValue },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = (scrimAlpha * 0.55f).coerceIn(0f, 0.8f)),
                                Color.Transparent,
                                Color.Black.copy(alpha = (scrimAlpha * 1.15f).coerceIn(0f, 0.88f)),
                            )
                        )
                    )
            )
        }
    }
}

@Composable
private fun BlurredCoverBackdrop(
    artworkUri: String?,
    palette: ArtworkVisualPalette,
    blurStrength: Dp,
    scrimAlpha: Float,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val radiusInt = blurStrength.value.toInt().coerceIn(2, 60)

    Box(modifier = modifier.background(palette.darkBackdrop)) {
        Crossfade(
            targetState = artworkUri,
            animationSpec = tween(durationMillis = 600),
            label = "blurredCoverCrossfade",
        ) { uri ->
            if (!uri.isNullOrBlank()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    AsyncImage(
                        model = uri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .blur(blurStrength),
                    )
                } else {
                    // Software stack-box blur on downsampled bitmap for API 26-30.
                    val blurredBitmap by produceState<Bitmap?>(initialValue = null, key1 = uri, key2 = radiusInt) {
                        value = withContext(Dispatchers.IO) {
                            loadArtworkBitmap(context.applicationContext, uri, targetSizePx = 96)?.let { bmp ->
                                boxBlurBitmap(bmp, radius = (radiusInt / 6).coerceIn(2, 10))
                            }
                        }
                    }
                    val bmp = blurredBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(listOf(palette.dominant, palette.darkBackdrop))
                                )
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    lerp(palette.darkBackdrop, palette.vibrant, 0.35f),
                                    palette.darkBackdrop,
                                    Color.Black,
                                )
                            )
                        )
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = (scrimAlpha * 0.65f).coerceIn(0.15f, 0.85f)),
                            Color.Black.copy(alpha = (scrimAlpha * 0.45f).coerceIn(0.10f, 0.75f)),
                            Color.Black.copy(alpha = (scrimAlpha * 1.25f).coerceIn(0.35f, 0.92f)),
                        )
                    )
                )
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslShaderBackdrop(
    style: BackdropShaderStyle,
    colors: List<Color>,
    timeProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val shaderSource = remember(style) { agslSourceFor(style) }
    val runtimeShader = remember(shaderSource) {
        runCatching { RuntimeShader(shaderSource) }.getOrNull()
    }
    if (runtimeShader == null) {
        CanvasFallbackBackdrop(
            style = style,
            colors = colors,
            timeProvider = timeProvider,
            modifier = modifier,
        )
        return
    }

    val brush = remember(runtimeShader) { ShaderBrush(runtimeShader) }
    Canvas(modifier = modifier) {
        val t = timeProvider()
        runtimeShader.setFloatUniform("uResolution", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
        runtimeShader.setFloatUniform("uTime", t)
        runtimeShader.setFloatUniform("uColor0", colors[0].red, colors[0].green, colors[0].blue)
        runtimeShader.setFloatUniform("uColor1", colors[1].red, colors[1].green, colors[1].blue)
        runtimeShader.setFloatUniform("uColor2", colors[2].red, colors[2].green, colors[2].blue)
        runtimeShader.setFloatUniform("uColor3", colors[3].red, colors[3].green, colors[3].blue)
        drawRect(brush = brush)
    }
}

@Composable
private fun CanvasFallbackBackdrop(
    style: BackdropShaderStyle,
    colors: List<Color>,
    timeProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val t = timeProvider()
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    lerp(colors[3], Color.Black, 0.45f),
                    lerp(colors[0], Color.Black, 0.6f),
                    Color(0xFF07080F),
                )
            )
        )
        when (style) {
            BackdropShaderStyle.FluidWave -> drawFluidFallback(colors, t)
            BackdropShaderStyle.MesmerizingLens -> drawLensFallback(colors, t)
            BackdropShaderStyle.OilFlow -> drawOilFallback(colors, t)
            else -> drawMeshOrBlobFallback(colors, t)
        }
    }
}

private fun DrawScope.drawMeshOrBlobFallback(colors: List<Color>, t: Float) {
    val w = size.width
    val h = size.height
    val blobs = listOf(
        Triple(colors[0], 0.25f + 0.16f * sin(t * 0.41f), 0.24f + 0.14f * cos(t * 0.37f)),
        Triple(colors[1], 0.78f + 0.14f * cos(t * 0.33f), 0.30f + 0.16f * sin(t * 0.47f)),
        Triple(colors[2], 0.30f + 0.18f * cos(t * 0.29f), 0.74f + 0.14f * sin(t * 0.39f)),
        Triple(colors[3], 0.72f + 0.16f * sin(t * 0.35f), 0.78f + 0.12f * cos(t * 0.43f)),
    )
    blobs.forEachIndexed { idx, (color, nx, ny) ->
        val radius = maxOf(w, h) * (0.58f + 0.08f * sin(t * 0.5f + idx))
        val center = Offset(w * nx, h * ny)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = 0.78f), color.copy(alpha = 0.22f), Color.Transparent),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
    }
}

private fun DrawScope.drawFluidFallback(colors: List<Color>, t: Float) {
    val w = size.width
    val h = size.height
    for (band in 0..3) {
        val phase = t * (0.45f + band * 0.13f) + band * 1.4f
        val cx = w * (0.5f + 0.32f * sin(phase))
        val cy = h * (0.22f + band * 0.20f + 0.08f * cos(phase * 1.3f))
        val radius = maxOf(w, h) * 0.65f
        val c = colors[band % colors.size]
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c.copy(alpha = 0.72f), c.copy(alpha = 0.15f), Color.Transparent),
                center = Offset(cx, cy),
                radius = radius,
            ),
            radius = radius,
            center = Offset(cx, cy),
        )
    }
}

private fun DrawScope.drawLensFallback(colors: List<Color>, t: Float) {
    val cx = size.width * (0.5f + 0.12f * sin(t * 0.4f))
    val cy = size.height * (0.45f + 0.10f * cos(t * 0.35f))
    val maxR = maxOf(size.width, size.height) * 0.78f
    for (ring in 0..3) {
        val factor = ((ring / 4f + (t * 0.08f)) % 1f)
        val r = maxR * (0.25f + factor * 0.85f)
        val color = colors[ring % colors.size]
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, color.copy(alpha = 0.45f), Color.Transparent),
                center = Offset(cx, cy),
                radius = r,
            ),
            radius = r,
            center = Offset(cx, cy),
        )
    }
}

private fun DrawScope.drawOilFallback(colors: List<Color>, t: Float) {
    drawMeshOrBlobFallback(colors, t * 1.15f)
    val sweepCenter = Offset(
        size.width * (0.5f + 0.2f * cos(t * 0.3f)),
        size.height * (0.5f + 0.2f * sin(t * 0.25f)),
    )
    drawRect(
        brush = Brush.sweepGradient(
            colors = listOf(
                colors[0].copy(alpha = 0.22f),
                colors[1].copy(alpha = 0.32f),
                colors[2].copy(alpha = 0.26f),
                colors[3].copy(alpha = 0.20f),
                colors[0].copy(alpha = 0.22f),
            ),
            center = sweepCenter,
        )
    )
}

private fun resolveShaderColors(
    style: BackdropShaderStyle,
    palette: ArtworkVisualPalette,
    meshGrid: List<Color>,
): List<Color> = when (style) {
    BackdropShaderStyle.ArtworkMesh -> {
        if (meshGrid.size >= 4) {
            listOf(
                meshGrid[0],
                meshGrid[meshGrid.size / 3],
                meshGrid[(meshGrid.size * 2) / 3],
                meshGrid.last(),
            )
        } else {
            listOf(palette.vibrant, palette.dominant, palette.muted, palette.darkBackdrop)
        }
    }
    BackdropShaderStyle.FluidWave -> listOf(
        palette.vibrant,
        palette.dominant,
        palette.muted,
        lerp(palette.darkBackdrop, Color(0xFF06B6D4), 0.28f),
    )
    BackdropShaderStyle.MesmerizingLens -> listOf(
        Color(0xFF38BDF8),
        Color(0xFFA855F7),
        Color(0xFFEC4899),
        Color(0xFF0F172A),
    )
    BackdropShaderStyle.PurpleLiquid -> listOf(
        Color(0xFF9333EA),
        Color(0xFFE879F9),
        Color(0xFF4C1D95),
        Color(0xFF140826),
    )
    BackdropShaderStyle.OilFlow -> listOf(
        Color(0xFF14B8A6),
        Color(0xFF6366F1),
        Color(0xFFF43F5E),
        Color(0xFF0B1020),
    )
    BackdropShaderStyle.GoldenMagma -> listOf(
        Color(0xFFF59E0B),
        Color(0xFFEF4444),
        Color(0xFF78350F),
        Color(0xFF1A0904),
    )
    BackdropShaderStyle.BlackCherryCosmos -> listOf(
        Color(0xFFBE123C),
        Color(0xFF881337),
        Color(0xFF4C0519),
        Color(0xFF090207),
    )
    BackdropShaderStyle.BlurredCover -> listOf(
        palette.dominant,
        palette.vibrant,
        palette.muted,
        palette.darkBackdrop,
    )
}

private fun agslSourceFor(style: BackdropShaderStyle): String {
    val modeIndex = when (style) {
        BackdropShaderStyle.ArtworkMesh -> 0
        BackdropShaderStyle.FluidWave -> 1
        BackdropShaderStyle.MesmerizingLens -> 2
        BackdropShaderStyle.PurpleLiquid -> 3
        BackdropShaderStyle.OilFlow -> 4
        BackdropShaderStyle.GoldenMagma -> 5
        BackdropShaderStyle.BlackCherryCosmos -> 6
        BackdropShaderStyle.BlurredCover -> 0
    }
    return """
        uniform float2 uResolution;
        uniform float uTime;
        uniform float3 uColor0;
        uniform float3 uColor1;
        uniform float3 uColor2;
        uniform float3 uColor3;

        float hash21(float2 p) {
            p = fract(p * float2(123.34, 456.21));
            p += dot(p, p + 45.32);
            return fract(p.x * p.y);
        }

        float noise2(float2 p) {
            float2 i = floor(p);
            float2 f = fract(p);
            f = f * f * (3.0 - 2.0 * f);
            float a = hash21(i);
            float b = hash21(i + float2(1.0, 0.0));
            float c = hash21(i + float2(0.0, 1.0));
            float d = hash21(i + float2(1.0, 1.0));
            return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
        }

        half4 main(float2 fragCoord) {
            float2 uv = fragCoord / max(uResolution, float2(1.0));
            float aspect = uResolution.x / max(uResolution.y, 1.0);
            float2 p = (uv - 0.5) * float2(aspect, 1.0);
            float t = uTime * 0.45;
            float3 col = uColor3 * 0.45;

            int mode = $modeIndex;
            if (mode == 0 || mode == 3 || mode == 6) {
                float2 q = p;
                q.x += 0.22 * sin(q.y * 3.1 + t * 1.1);
                q.y += 0.22 * cos(q.x * 2.7 - t * 0.9);
                float w0 = exp(-3.4 * dot(q - float2(-0.28, -0.24), q - float2(-0.28, -0.24)));
                float w1 = exp(-3.2 * dot(q - float2(0.30, -0.15), q - float2(0.30, -0.15)));
                float w2 = exp(-3.0 * dot(q - float2(-0.12, 0.30), q - float2(-0.12, 0.30)));
                float n = noise2(uv * 3.0 + float2(t * 0.3, -t * 0.2));
                col = mix(uColor3 * 0.55, uColor0, clamp(w0 + n * 0.25, 0.0, 1.0));
                col = mix(col, uColor1, clamp(w1 * 0.95, 0.0, 1.0));
                col = mix(col, uColor2, clamp(w2 * 0.85, 0.0, 1.0));
            } else if (mode == 1) {
                float wave1 = sin(p.x * 3.5 + t * 1.3 + sin(p.y * 2.4 - t));
                float wave2 = cos(p.y * 4.2 - t * 1.1 + cos(p.x * 2.8 + t * 0.7));
                float blend = 0.5 + 0.25 * wave1 + 0.25 * wave2;
                col = mix(uColor3 * 0.5, uColor0, smoothstep(0.15, 0.85, blend));
                col = mix(col, uColor1, smoothstep(0.35, 0.95, 0.5 + 0.5 * wave1) * 0.65);
                col += uColor2 * (0.18 * smoothstep(0.5, 1.0, wave2));
            } else if (mode == 2) {
                float r = length(p);
                float a = atan(p.y, p.x);
                float rings = 0.5 + 0.5 * sin(r * 11.0 - t * 2.0 + sin(a * 3.0 + t));
                float glow = exp(-2.4 * r);
                col = mix(uColor3, uColor0, rings * 0.7);
                col = mix(col, uColor1, glow * 0.75);
                col += uColor2 * pow(rings, 3.0) * 0.38;
            } else if (mode == 4) {
                float2 warp = p + 0.35 * float2(noise2(p * 2.4 + t * 0.5), noise2(p * 2.4 - t * 0.4));
                float swirl = sin(warp.x * 5.0 + warp.y * 4.0 + t);
                col = mix(uColor3, uColor0, 0.5 + 0.5 * sin(swirl));
                col = mix(col, uColor1, 0.45 + 0.45 * cos(swirl * 1.7 + 1.0));
                col = mix(col, uColor2, 0.30 * (0.5 + 0.5 * sin(swirl * 2.3 + 2.1)));
            } else {
                float n1 = noise2(p * 3.2 + float2(0.0, t * 0.7));
                float n2 = noise2(p * 6.0 - float2(t * 0.4, -t * 0.5));
                float magma = clamp(n1 * 0.65 + n2 * 0.45, 0.0, 1.0);
                col = mix(uColor3, uColor2, smoothstep(0.15, 0.55, magma));
                col = mix(col, uColor1, smoothstep(0.45, 0.80, magma));
                col = mix(col, uColor0, smoothstep(0.72, 0.98, magma));
            }

            // Subtle radial vignette for foreground legibility
            float vignette = smoothstep(1.15, 0.25, length(p));
            col *= (0.72 + 0.28 * vignette);
            return half4(clamp(col, 0.0, 1.0), 1.0);
        }
    """.trimIndent()
}

private fun boxBlurBitmap(source: Bitmap, radius: Int): Bitmap {
    val w = source.width
    val h = source.height
    val src = IntArray(w * h)
    val tmp = IntArray(w * h)
    val dst = IntArray(w * h)
    source.getPixels(src, 0, w, 0, 0, w, h)
    val window = radius * 2 + 1

    // Horizontal pass
    for (y in 0 until h) {
        val row = y * w
        for (x in 0 until w) {
            var r = 0
            var g = 0
            var b = 0
            for (k in -radius..radius) {
                val sx = (x + k).coerceIn(0, w - 1)
                val px = src[row + sx]
                r += (px shr 16) and 0xFF
                g += (px shr 8) and 0xFF
                b += px and 0xFF
            }
            tmp[row + x] = (0xFF shl 24) or ((r / window) shl 16) or ((g / window) shl 8) or (b / window)
        }
    }
    // Vertical pass
    for (x in 0 until w) {
        for (y in 0 until h) {
            var r = 0
            var g = 0
            var b = 0
            for (k in -radius..radius) {
                val sy = (y + k).coerceIn(0, h - 1)
                val px = tmp[sy * w + x]
                r += (px shr 16) and 0xFF
                g += (px shr 8) and 0xFF
                b += px and 0xFF
            }
            dst[y * w + x] = (0xFF shl 24) or ((r / window) shl 16) or ((g / window) shl 8) or (b / window)
        }
    }
    return Bitmap.createBitmap(dst, w, h, Bitmap.Config.ARGB_8888)
}
