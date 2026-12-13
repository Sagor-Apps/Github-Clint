package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val GitGlassShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun GitGlassTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentHex: String = "electric_blue",
    customAccentColor: Color? = null,
    blurStrengthDp: Float = 26f,
    glassIntensity: Float = 1f,
    reduceTransparency: Boolean = false,
    reduceMotion: Boolean = false,
    batterySaverVisuals: Boolean = false,
    uiFontScale: Float = 1f,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val isAmoled = themeMode == ThemeMode.AMOLED

    val preset = remember(accentHex) {
        AccentPresets.find { it.id == accentHex } ?: AccentPresets.first()
    }
    val primary = customAccentColor ?: preset.primary
    val secondary = preset.secondary

    val config = remember(
        themeMode, isDark, isAmoled, primary, secondary,
        blurStrengthDp, glassIntensity, reduceTransparency,
        reduceMotion, batterySaverVisuals, uiFontScale
    ) {
        GlassConfig(
            themeMode = themeMode,
            isDark = isDark,
            isAmoled = isAmoled,
            accentColor = primary,
            secondaryAccent = secondary,
            blurStrengthDp = blurStrengthDp,
            glassIntensity = glassIntensity,
            reduceTransparency = reduceTransparency,
            reduceMotion = reduceMotion,
            batterySaverVisuals = batterySaverVisuals,
            uiFontScale = uiFontScale
        )
    }

    val palette = remember(config) { buildGlassPalette(config) }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color.White,
            secondary = secondary,
            onSecondary = Color.White,
            tertiary = BlobTeal,
            background = palette.baseBackground,
            onBackground = palette.textPrimary,
            surface = if (isAmoled) AmoledBase else DarkSurface,
            onSurface = palette.textPrimary,
            surfaceVariant = Color.White.copy(alpha = 0.08f),
            onSurfaceVariant = palette.textSecondary,
            outline = palette.divider,
            error = GitClosedRed,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            secondary = secondary,
            onSecondary = Color.White,
            tertiary = BlobTeal,
            background = palette.baseBackground,
            onBackground = palette.textPrimary,
            surface = LightSurface,
            onSurface = palette.textPrimary,
            surfaceVariant = Color(0xFFE2E8F0),
            onSurfaceVariant = palette.textSecondary,
            outline = palette.divider,
            error = GitClosedRed,
            onError = Color.White
        )
    }

    val typography = remember(uiFontScale) { createGitGlassTypography(uiFontScale) }

    CompositionLocalProvider(
        LocalGlassConfig provides config,
        LocalGlassPalette provides palette
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = GitGlassShapes,
            content = content
        )
    }
}
