package dev.sagor.gitx.ui.theme

import androidx.compose.ui.graphics.Color

// Base Canvas Colors
val DarkBase = Color(0xFF06080F)
val DarkSurface = Color(0xFF0C101C)
val AmoledBase = Color(0xFF000000)
val LightBase = Color(0xFFF3F6FF)
val LightSurface = Color(0xFFFFFFFF)

// Mesh Gradient Blob Colors (Dark)
val BlobBlue = Color(0xFF3D7BFF)
val BlobViolet = Color(0xFF8B5CF6)
val BlobTeal = Color(0xFF14B8A6)
val BlobMagenta = Color(0xFFEC4899)

// Mesh Gradient Blob Colors (Light)
val LightBlobSky = Color(0xFF93C5FD)
val LightBlobLavender = Color(0xFFC4B5FD)
val LightBlobMint = Color(0xFF99F6E4)
val LightBlobPeach = Color(0xFFFBCFE8)

// Semantic GitHub Status Colors
val GitOpenGreen = Color(0xFF22C55E)
val GitMergedPurple = Color(0xFFA855F7)
val GitClosedRed = Color(0xFFEF4444)
val GitDraftGray = Color(0xFF94A3B8)
val GitWarningAmber = Color(0xFFF59E0B)
val GitInfoCyan = Color(0xFF06B6D4)

// Contribution Heatmap Greens (Dark & Light)
val ContribDarkLevels = listOf(
    Color(0x18FFFFFF),
    Color(0xFF0E4429),
    Color(0xFF006D32),
    Color(0xFF26A641),
    Color(0xFF39D353)
)

val ContribLightLevels = listOf(
    Color(0x180F172A),
    Color(0xFF9BE9A8),
    Color(0xFF40C463),
    Color(0xFF30A14E),
    Color(0xFF216E39)
)

// 8 Accent Presets
data class AccentPreset(val id: String, val name: String, val primary: Color, val secondary: Color)

val AccentPresets = listOf(
    AccentPreset("electric_blue", "Electric Blue", Color(0xFF3D7BFF), Color(0xFF8B5CF6)),
    AccentPreset("cosmic_violet", "Cosmic Violet", Color(0xFF8B5CF6), Color(0xFFEC4899)),
    AccentPreset("aurora_teal", "Aurora Teal", Color(0xFF14B8A6), Color(0xFF3D7BFF)),
    AccentPreset("neon_magenta", "Neon Magenta", Color(0xFFEC4899), Color(0xFF8B5CF6)),
    AccentPreset("emerald_pulse", "Emerald Pulse", Color(0xFF10B981), Color(0xFF06B6D4)),
    AccentPreset("solar_amber", "Solar Amber", Color(0xFFF59E0B), Color(0xFFEF4444)),
    AccentPreset("crimson_rose", "Crimson Rose", Color(0xFFF43F5E), Color(0xFFFB7185)),
    AccentPreset("arctic_cyan", "Arctic Cyan", Color(0xFF06B6D4), Color(0xFF3B82F6))
)

// Language Colors
val LanguageColors: Map<String, Color> = mapOf(
    "Kotlin" to Color(0xFFA97BFF),
    "Java" to Color(0xFFB07219),
    "Python" to Color(0xFF3572A5),
    "TypeScript" to Color(0xFF3178C6),
    "JavaScript" to Color(0xFFF1E05A),
    "Go" to Color(0xFF00ADD8),
    "Rust" to Color(0xFFDEA584),
    "C++" to Color(0xFFF34B7D),
    "C" to Color(0xFF555555),
    "C#" to Color(0xFF178600),
    "Swift" to Color(0xFFF05138),
    "Dart" to Color(0xFF00B4AB),
    "Ruby" to Color(0xFF701516),
    "PHP" to Color(0xFF4F5D95),
    "HTML" to Color(0xFFE34C26),
    "CSS" to Color(0xFF563D7C),
    "SCSS" to Color(0xFFC6538C),
    "Shell" to Color(0xFF89E051),
    "YAML" to Color(0xFFCB171E),
    "JSON" to Color(0xFF292929),
    "Markdown" to Color(0xFF083FA1),
    "Dockerfile" to Color(0xFF384D54),
    "Vue" to Color(0xFF41B883),
    "Svelte" to Color(0xFFFF3E00),
    "Scala" to Color(0xFFC22D40),
    "Elixir" to Color(0xFF6E4A7E),
    "Haskell" to Color(0xFF5E5086),
    "Lua" to Color(0xFF000080),
    "Zig" to Color(0xFFEC915C),
    "Nix" to Color(0xFF7E7EFF)
)

fun languageColor(language: String?): Color {
    if (language.isNullOrBlank()) return GitDraftGray
    return LanguageColors[language] ?: Color(0xFF64748B)
}
