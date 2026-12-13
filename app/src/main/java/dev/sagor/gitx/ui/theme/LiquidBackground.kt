package dev.sagor.gitx.ui.theme

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun LiquidGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val config = LocalGlassConfig.current
    val palette = LocalGlassPalette.current

    val animateBlobs = !config.reduceMotion && !config.batterySaverVisuals
    val infiniteTransition = rememberInfiniteTransition(label = "liquid_mesh")

    val phase1 by if (animateBlobs) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 24000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "phase1"
        )
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0.4f) }
    }

    val phase2 by if (animateBlobs) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 32000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "phase2"
        )
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(1.8f) }
    }

    val phase3 by if (animateBlobs) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 38000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "phase3"
        )
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(3.1f) }
    }

    val blobAlpha = when {
        config.reduceTransparency -> 0.14f
        config.isAmoled -> 0.16f
        config.isDark -> 0.30f
        else -> 0.42f
    }

    val c1 = if (config.isDark) config.accentColor else LightBlobSky
    val c2 = if (config.isDark) config.secondaryAccent else LightBlobLavender
    val c3 = if (config.isDark) BlobTeal else LightBlobMint
    val c4 = if (config.isDark) BlobMagenta else LightBlobPeach

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.baseBackground)
    ) {
        if (!config.batterySaverVisuals) {
            val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && config.blurStrengthDp > 4f) {
                val radiusPx = (config.blurStrengthDp * 2.2f).coerceIn(12f, 90f)
                Modifier.graphicsLayer {
                    renderEffect = RenderEffect.createBlurEffect(
                        radiusPx,
                        radiusPx,
                        Shader.TileMode.CLAMP
                    ).asComposeRenderEffect()
                }
            } else {
                Modifier
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .then(blurModifier)
            ) {
                val w = size.width
                val h = size.height

                val center1 = Offset(
                    x = w * (0.25f + 0.16f * cos(phase1)),
                    y = h * (0.18f + 0.10f * sin(phase1))
                )
                val center2 = Offset(
                    x = w * (0.78f + 0.14f * sin(phase2)),
                    y = h * (0.28f + 0.12f * cos(phase2))
                )
                val center3 = Offset(
                    x = w * (0.30f + 0.18f * sin(phase3)),
                    y = h * (0.74f + 0.11f * cos(phase3))
                )
                val center4 = Offset(
                    x = w * (0.76f + 0.15f * cos(phase1 + 1.2f)),
                    y = h * (0.82f + 0.10f * sin(phase2 + 0.7f))
                )

                val r1 = w * 0.65f
                val r2 = w * 0.58f
                val r3 = w * 0.60f
                val r4 = w * 0.54f

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(c1.copy(alpha = blobAlpha), Color.Transparent),
                        center = center1,
                        radius = r1
                    ),
                    radius = r1,
                    center = center1
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(c2.copy(alpha = blobAlpha * 0.9f), Color.Transparent),
                        center = center2,
                        radius = r2
                    ),
                    radius = r2,
                    center = center2
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(c3.copy(alpha = blobAlpha * 0.75f), Color.Transparent),
                        center = center3,
                        radius = r3
                    ),
                    radius = r3,
                    center = center3
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(c4.copy(alpha = blobAlpha * 0.65f), Color.Transparent),
                        center = center4,
                        radius = r4
                    ),
                    radius = r4,
                    center = center4
                )
            }
        }
        content()
    }
}
