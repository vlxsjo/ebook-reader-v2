package com.lumen.reader.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class ReaderThemeMode(val displayName: String) {
    PURE_WHITE("Bianco"),
    WARM_IVORY("Avorio"),
    BLACK_BEIGE("Nero")
}

@Immutable
data class LumenExtendedColors(
    val paperBackground: Color,
    val paperSurface: Color,
    val paperElevated: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val hairlineBorder: Color,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassHighlightBorder: Color,
    val bookSpineShadow: Color,
    val bookSpineHighlight: Color,
    val bookPageEdge: Color,
    val accentWarm: Color,
    val progressTrack: Color
)

private val PureWhiteExtended = LumenExtendedColors(
    paperBackground = Color(0xFFFAFAFA),
    paperSurface = Color(0xFFFFFFFF),
    paperElevated = Color(0xFFF3F3F5),
    inkPrimary = Color(0xFF141416),
    inkSecondary = Color(0xFF4A4A50),
    inkMuted = Color(0xFF888890),
    hairlineBorder = Color(0x18141416),
    glassFillTop = Color(0xE6FFFFFF),
    glassFillBottom = Color(0xCCFAFAFA),
    glassHighlightBorder = Color(0x99FFFFFF),
    bookSpineShadow = Color(0x33000000),
    bookSpineHighlight = Color(0x66FFFFFF),
    bookPageEdge = Color(0xFFEAEAEF),
    accentWarm = Color(0xFF2B2B30),
    progressTrack = Color(0x1A141416)
)

private val WarmIvoryExtended = LumenExtendedColors(
    paperBackground = Color(0xFFF4EFE4),
    paperSurface = Color(0xFFFAF6EE),
    paperElevated = Color(0xFFEBE3D3),
    inkPrimary = Color(0xFF241E17),
    inkSecondary = Color(0xFF594E41),
    inkMuted = Color(0xFF8C7E6D),
    hairlineBorder = Color(0x20241E17),
    glassFillTop = Color(0xE8FAF6EE),
    glassFillBottom = Color(0xCCF4EFE4),
    glassHighlightBorder = Color(0xB3FFFDF8),
    bookSpineShadow = Color(0x3D241E17),
    bookSpineHighlight = Color(0x73FFFDF8),
    bookPageEdge = Color(0xFFE5DCCB),
    accentWarm = Color(0xFF7A5633),
    progressTrack = Color(0x1F241E17)
)

private val BlackBeigeExtended = LumenExtendedColors(
    paperBackground = Color(0xFF0E0E0D),
    paperSurface = Color(0xFF171614),
    paperElevated = Color(0xFF211F1C),
    inkPrimary = Color(0xFFE6DEC8),
    inkSecondary = Color(0xFFB5AC96),
    inkMuted = Color(0xFF7A7364),
    hairlineBorder = Color(0x26E6DEC8),
    glassFillTop = Color(0xE01C1B18),
    glassFillBottom = Color(0xCC111110),
    glassHighlightBorder = Color(0x33E6DEC8),
    bookSpineShadow = Color(0x80000000),
    bookSpineHighlight = Color(0x26E6DEC8),
    bookPageEdge = Color(0xFF2A2722),
    accentWarm = Color(0xFFC9B486),
    progressTrack = Color(0x24E6DEC8)
)

val LocalLumenColors = staticCompositionLocalOf { WarmIvoryExtended }

@Composable
fun LumenReaderTheme(
    themeMode: ReaderThemeMode = ReaderThemeMode.WARM_IVORY,
    content: @Composable () -> Unit
) {
    val extendedColors = when (themeMode) {
        ReaderThemeMode.PURE_WHITE -> PureWhiteExtended
        ReaderThemeMode.WARM_IVORY -> WarmIvoryExtended
        ReaderThemeMode.BLACK_BEIGE -> BlackBeigeExtended
    }

    val colorScheme = if (themeMode == ReaderThemeMode.BLACK_BEIGE) {
        darkColorScheme(
            primary = extendedColors.accentWarm,
            onPrimary = extendedColors.paperBackground,
            background = extendedColors.paperBackground,
            onBackground = extendedColors.inkPrimary,
            surface = extendedColors.paperSurface,
            onSurface = extendedColors.inkPrimary,
            surfaceVariant = extendedColors.paperElevated,
            onSurfaceVariant = extendedColors.inkSecondary,
            outline = extendedColors.hairlineBorder
        )
    } else {
        lightColorScheme(
            primary = extendedColors.accentWarm,
            onPrimary = extendedColors.paperSurface,
            background = extendedColors.paperBackground,
            onBackground = extendedColors.inkPrimary,
            surface = extendedColors.paperSurface,
            onSurface = extendedColors.inkPrimary,
            surfaceVariant = extendedColors.paperElevated,
            onSurfaceVariant = extendedColors.inkSecondary,
            outline = extendedColors.hairlineBorder
        )
    }

    CompositionLocalProvider(LocalLumenColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LumenTypography,
            content = content
        )
    }
}
