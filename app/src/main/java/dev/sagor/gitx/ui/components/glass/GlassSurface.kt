package dev.sagor.gitx.ui.components.glass

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.sagor.gitx.ui.theme.GlassRadius
import dev.sagor.gitx.ui.theme.GlassVariant
import dev.sagor.gitx.ui.theme.LocalGlassConfig
import dev.sagor.gitx.ui.theme.LocalGlassPalette

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    variant: GlassVariant = GlassVariant.Regular,
    shape: Shape? = null,
    tintColor: Color? = null,
    elevation: Dp = 10.dp,
    borderWidth: Dp = 1.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalGlassPalette.current
    val config = LocalGlassConfig.current
    val resolvedShape = shape ?: RoundedCornerShape(config.cardRadius)

    val (topColor, bottomColor) = when (variant) {
        GlassVariant.Thin -> palette.thinFillTop to palette.thinFillBottom
        GlassVariant.Regular -> palette.regularFillTop to palette.regularFillBottom
        GlassVariant.Thick -> palette.thickFillTop to palette.thickFillBottom
        GlassVariant.Tinted -> {
            val base = tintColor ?: palette.accent
            base.copy(alpha = if (palette.isDark) 0.34f else 0.24f) to
                base.copy(alpha = if (palette.isDark) 0.18f else 0.14f)
        }
    }

    val effectiveShadow = if (config.batterySaverVisuals || variant == GlassVariant.Thin) 0.dp else elevation
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            palette.borderTopLeft,
            palette.borderTopLeft.copy(alpha = 0.20f),
            palette.borderBottomRight
        ),
        start = Offset.Zero,
        end = Offset(600f, 600f)
    )

    Box(
        modifier = modifier
            .then(
                if (effectiveShadow > 0.dp) {
                    Modifier.shadow(
                        elevation = effectiveShadow,
                        shape = resolvedShape,
                        ambientColor = palette.shadowTint,
                        spotColor = palette.shadowTint
                    )
                } else {
                    Modifier
                }
            )
            .clip(resolvedShape)
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
            .border(width = borderWidth, brush = borderBrush, shape = resolvedShape)
            .drawBehind {
                // Subtle 1.5dp top inner glow highlight
                drawLine(
                    color = palette.innerGlowTop,
                    start = Offset(24f, 1.5f),
                    end = Offset((size.width - 24f).coerceAtLeast(24f), 1.5f),
                    strokeWidth = 2f
                )
            },
        content = content
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    variant: GlassVariant = GlassVariant.Regular,
    shape: Shape? = null,
    tintColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val config = LocalGlassConfig.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed && !config.reduceMotion) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "glass_card_scale"
    )

    val clickMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = androidx.compose.material3.ripple(),
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
        )
    } else {
        Modifier
    }

    GlassSurface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(clickMod),
        variant = variant,
        shape = shape,
        tintColor = tintColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun GlassDivider(
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 0.dp
) {
    val palette = LocalGlassPalette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        Color.Transparent,
                        palette.divider,
                        palette.divider,
                        Color.Transparent
                    )
                )
            )
    )
}
