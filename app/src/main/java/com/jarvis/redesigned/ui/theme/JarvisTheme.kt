package com.jarvis.redesigned.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.jarvis.redesigned.core.theme.ColorMath
import com.jarvis.redesigned.data.preferences.AccentPreset
import com.jarvis.redesigned.data.preferences.ThemeMode

@Immutable
data class JarvisColors(
    val bgTop: Color,
    val bgBottom: Color,
    val surfaceElevated: Color,
    val glassSurface: Color,
    val glassSurfaceStrong: Color,
    val glassBorder: Color,
    val glassHighlight: Color,
    val accent: Color,
    val accentSecondary: Color,
    val onAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val isLight: Boolean
)

val LocalJarvisColors = staticCompositionLocalOf {
    JarvisColors(
        bgTop = Color(0xFF0B0B0D),
        bgBottom = Color(0xFF131317),
        surfaceElevated = Color(0xFF1A1A20),
        glassSurface = Color(0x14FFFFFF),
        glassSurfaceStrong = Color(0xDC18181E),
        glassBorder = Color(0x1EFFFFFF),
        glassHighlight = Color(0x33FFFFFF),
        accent = Color(0xFFE5A93B),
        accentSecondary = Color(0xFFF3CA7A),
        onAccent = Color(0xFF12100C),
        textPrimary = Color(0xFFEDEDEF),
        textSecondary = Color(0xFFA1A1AA),
        textMuted = Color(0xFF71717A),
        success = Color(0xFF42B883),
        warning = Color(0xFFE5A93B),
        danger = Color(0xFFE06C75),
        isLight = false
    )
}

private val JarvisTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        letterSpacing = 0.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.6.sp
    )
)

@Composable
fun JarvisTheme(
    themeMode: ThemeMode,
    accentPreset: AccentPreset,
    customAccentHex: String = "#E5A93B",
    content: @Composable () -> Unit
) {
    val rawPrimaryArgb = when (accentPreset) {
        AccentPreset.CUSTOM -> ColorMath.parseHexToArgb(customAccentHex)
        else -> ColorMath.parseHexToArgb(accentPreset.defaultHex)
    }

    val isLight = themeMode == ThemeMode.LIGHT
    val finalPrimaryArgb = if (isLight) {
        ColorMath.deriveLightModeAccent(rawPrimaryArgb)
    } else {
        rawPrimaryArgb
    }
    val secondaryArgb = ColorMath.deriveSecondaryArgb(finalPrimaryArgb)

    val accent = Color(finalPrimaryArgb.toInt())
    val accentSecondary = Color(secondaryArgb.toInt())
    val onAccent = if (ColorMath.isBrightColor(finalPrimaryArgb)) Color(0xFF111114) else Color(0xFFFAFAFA)

    // 100% Neutral Matte Carbon / Pure Obsidian / Warm Alabaster — ZERO blue cast
    val jarvisColors = when (themeMode) {
        ThemeMode.DARK -> JarvisColors(
            bgTop = Color(0xFF0B0B0D),
            bgBottom = Color(0xFF141418),
            surfaceElevated = Color(0xFF1C1C22),
            glassSurface = Color(0x12FFFFFF),
            glassSurfaceStrong = Color(0xE017171C),
            glassBorder = Color(0x1EFFFFFF),
            glassHighlight = Color(0x36FFFFFF),
            accent = accent,
            accentSecondary = accentSecondary,
            onAccent = onAccent,
            textPrimary = Color(0xFFEEEEF0),
            textSecondary = Color(0xFFA1A1AA),
            textMuted = Color(0xFF71717A),
            success = Color(0xFF42B883),
            warning = Color(0xFFE5A93B),
            danger = Color(0xFFE06C75),
            isLight = false
        )
        ThemeMode.AMOLED -> JarvisColors(
            bgTop = Color(0xFF040405),
            bgBottom = Color(0xFF09090B),
            surfaceElevated = Color(0xFF121216),
            glassSurface = Color(0x10FFFFFF),
            glassSurfaceStrong = Color(0xE6101013),
            glassBorder = Color(0x1AFFFFFF),
            glassHighlight = Color(0x2EFFFFFF),
            accent = accent,
            accentSecondary = accentSecondary,
            onAccent = onAccent,
            textPrimary = Color(0xFFE8E8EB),
            textSecondary = Color(0xFF9A9AA3),
            textMuted = Color(0xFF6B6B73),
            success = Color(0xFF42B883),
            warning = Color(0xFFE5A93B),
            danger = Color(0xFFE06C75),
            isLight = false
        )
        ThemeMode.LIGHT -> JarvisColors(
            bgTop = Color(0xFFF6F5F0),
            bgBottom = Color(0xFFECEAE3),
            surfaceElevated = Color(0xFFFFFFFF),
            glassSurface = Color(0xC8FFFFFF),
            glassSurfaceStrong = Color(0xF2FFFFFF),
            glassBorder = Color(0x1F18181B),
            glassHighlight = Color(0xFFFFFFFF),
            accent = accent,
            accentSecondary = accentSecondary,
            onAccent = onAccent,
            textPrimary = Color(0xFF18181B),
            textSecondary = Color(0xFF52525B),
            textMuted = Color(0xFF71717A),
            success = Color(0xFF28875B),
            warning = Color(0xFFB87918),
            danger = Color(0xFFC53D45),
            isLight = true
        )
    }

    val m3Scheme = if (jarvisColors.isLight) {
        lightColorScheme(
            primary = jarvisColors.accent,
            secondary = jarvisColors.accentSecondary,
            background = jarvisColors.bgTop,
            surface = jarvisColors.surfaceElevated,
            surfaceVariant = jarvisColors.glassSurface,
            onPrimary = jarvisColors.onAccent,
            onBackground = jarvisColors.textPrimary,
            onSurface = jarvisColors.textPrimary,
            error = jarvisColors.danger
        )
    } else {
        darkColorScheme(
            primary = jarvisColors.accent,
            secondary = jarvisColors.accentSecondary,
            background = jarvisColors.bgTop,
            surface = jarvisColors.surfaceElevated,
            surfaceVariant = jarvisColors.glassSurface,
            onPrimary = jarvisColors.onAccent,
            onBackground = jarvisColors.textPrimary,
            onSurface = jarvisColors.textPrimary,
            error = jarvisColors.danger
        )
    }

    CompositionLocalProvider(LocalJarvisColors provides jarvisColors) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = JarvisTypography,
            content = content
        )
    }
}
