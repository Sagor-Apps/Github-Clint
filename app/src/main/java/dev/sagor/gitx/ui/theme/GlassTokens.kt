package dev.sagor.gitx.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class ThemeMode {
    SYSTEM, LIGHT, DARK, AMOLED
}

enum class GlassVariant {
    Thin, Regular, Thick, Tinted
}

@Immutable
data class GlassConfig(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val isDark: Boolean = true,
    val isAmoled: Boolean = false,
    val accentColor: Color = BlobBlue,
    val secondaryAccent: Color = BlobViolet,
    val blurStrengthDp: Float = 26f,
    val glassIntensity: Float = 1f,
    val cornerRadiusDp: Float = 20f,
    val reduceTransparency: Boolean = false,
    val reduceMotion: Boolean = false,
    val batterySaverVisuals: Boolean = false,
    val uiFontScale: Float = 1f
) {
    val cardRadius: Dp get() = cornerRadiusDp.coerceIn(0f, 28f).dp
    val inputRadius: Dp get() = (cornerRadiusDp * 0.78f).coerceIn(0f, 22f).dp
    val smallRadius: Dp get() = (cornerRadiusDp * 0.62f).coerceIn(0f, 18f).dp
    val sheetTopRadius: Dp get() = (cornerRadiusDp * 1.35f).coerceIn(0f, 34f).dp
}

@Immutable
data class GlassPalette(
    val isDark: Boolean,
    val isAmoled: Boolean,
    val baseBackground: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val secondaryAccent: Color,
    val thinFillTop: Color,
    val thinFillBottom: Color,
    val regularFillTop: Color,
    val regularFillBottom: Color,
    val thickFillTop: Color,
    val thickFillBottom: Color,
    val borderTopLeft: Color,
    val borderBottomRight: Color,
    val innerGlowTop: Color,
    val divider: Color,
    val shadowTint: Color
)

object GlassRadius {
    val Card: Dp = 20.dp
    val SheetTop: Dp = 28.dp
    val Input: Dp = 16.dp
    val Pill: Dp = 100.dp
    val Small: Dp = 12.dp
}

val LocalGlassConfig = compositionLocalOf { GlassConfig() }

val LocalGlassPalette = compositionLocalOf {
    buildGlassPalette(GlassConfig())
}

fun buildGlassPalette(config: GlassConfig): GlassPalette {
    val intensity = if (config.reduceTransparency) 1.6f else config.glassIntensity.coerceIn(0.4f, 1.5f)
    return if (config.isDark) {
        val base = if (config.isAmoled) AmoledBase else DarkBase
        val mult = if (config.reduceTransparency) 1.9f else intensity
        GlassPalette(
            isDark = true,
            isAmoled = config.isAmoled,
            baseBackground = base,
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFFCBD5E1),
            textMuted = Color(0xFF94A3B8),
            accent = config.accentColor,
            secondaryAccent = config.secondaryAccent,
            thinFillTop = Color.White.copy(alpha = (0.09f * mult).coerceAtMost(0.88f)),
            thinFillBottom = Color.White.copy(alpha = (0.04f * mult).coerceAtMost(0.82f)),
            regularFillTop = Color.White.copy(alpha = (0.14f * mult).coerceAtMost(0.92f)),
            regularFillBottom = Color.White.copy(alpha = (0.07f * mult).coerceAtMost(0.86f)),
            thickFillTop = if (config.reduceTransparency) Color(0xFF151B2B) else Color(0xFF141B2D).copy(alpha = 0.84f),
            thickFillBottom = if (config.reduceTransparency) Color(0xFF0D121F) else Color(0xFF0A0F1C).copy(alpha = 0.90f),
            borderTopLeft = Color.White.copy(alpha = 0.52f),
            borderBottomRight = Color.White.copy(alpha = 0.06f),
            innerGlowTop = Color.White.copy(alpha = 0.22f),
            divider = Color.White.copy(alpha = 0.11f),
            shadowTint = config.accentColor.copy(alpha = 0.22f)
        )
    } else {
        GlassPalette(
            isDark = false,
            isAmoled = false,
            baseBackground = LightBase,
            textPrimary = Color(0xFF0F172A),
            textSecondary = Color(0xFF334155),
            textMuted = Color(0xFF64748B),
            accent = config.accentColor,
            secondaryAccent = config.secondaryAccent,
            thinFillTop = Color.White.copy(alpha = if (config.reduceTransparency) 0.92f else 0.52f),
            thinFillBottom = Color.White.copy(alpha = if (config.reduceTransparency) 0.88f else 0.36f),
            regularFillTop = Color.White.copy(alpha = if (config.reduceTransparency) 0.95f else 0.66f),
            regularFillBottom = Color.White.copy(alpha = if (config.reduceTransparency) 0.90f else 0.46f),
            thickFillTop = Color.White.copy(alpha = if (config.reduceTransparency) 0.98f else 0.86f),
            thickFillBottom = Color(0xFFF1F5FF).copy(alpha = if (config.reduceTransparency) 0.96f else 0.78f),
            borderTopLeft = Color.White.copy(alpha = 0.88f),
            borderBottomRight = Color(0xFF94A3B8).copy(alpha = 0.18f),
            innerGlowTop = Color.White.copy(alpha = 0.65f),
            divider = Color(0xFF0F172A).copy(alpha = 0.09f),
            shadowTint = config.accentColor.copy(alpha = 0.16f)
        )
    }
}
