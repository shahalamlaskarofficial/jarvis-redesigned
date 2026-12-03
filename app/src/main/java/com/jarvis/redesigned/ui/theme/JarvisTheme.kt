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
import com.jarvis.redesigned.data.preferences.AccentPreset
import com.jarvis.redesigned.data.preferences.ThemeMode

@Immutable
data class JarvisColors(
    val bgTop: Color,
    val bgBottom: Color,
    val glassSurface: Color,
    val glassSurfaceStrong: Color,
    val glassBorder: Color,
    val accent: Color,
    val accentSecondary: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val isLight: Boolean
)

val LocalJarvisColors = staticCompositionLocalOf {
    JarvisColors(
        bgTop = Color(0xFF000000),
        bgBottom = Color(0xFF030A16),
        glassSurface = Color(0x1AFFFFFF),
        glassSurfaceStrong = Color(0x2B0C1829),
        glassBorder = Color(0x3300E5FF),
        accent = Color(0xFF00E5FF),
        accentSecondary = Color(0xFF38BDF8),
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xFF94A3B8),
        success = Color(0xFF10B981),
        warning = Color(0xFFF59E0B),
        danger = Color(0xFFEF4444),
        isLight = false
    )
}

private val JarvisTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        letterSpacing = 0.4.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        letterSpacing = 0.2.sp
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
        letterSpacing = 0.8.sp
    )
)

@Composable
fun JarvisTheme(
    themeMode: ThemeMode,
    accentPreset: AccentPreset,
    content: @Composable () -> Unit
) {
    val (accent, accentSecondary) = when (accentPreset) {
        AccentPreset.CYAN_ARC -> Color(0xFF00E5FF) to Color(0xFF38BDF8)
        AccentPreset.EMERALD_PULSE -> Color(0xFF10B981) to Color(0xFF34D399)
        AccentPreset.AMBER_STARK -> Color(0xFFF59E0B) to Color(0xFFFBBF24)
        AccentPreset.VIOLET_NEURAL -> Color(0xFFA855F7) to Color(0xFF38BDF8)
    }

    val jarvisColors = when (themeMode) {
        ThemeMode.AMOLED -> JarvisColors(
            bgTop = Color(0xFF000000),
            bgBottom = Color(0xFF040B16),
            glassSurface = Color(0x16FFFFFF),
            glassSurfaceStrong = Color(0xCC07101E),
            glassBorder = accent.copy(alpha = 0.28f),
            accent = accent,
            accentSecondary = accentSecondary,
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFF94A3B8),
            success = Color(0xFF10B981),
            warning = Color(0xFFF59E0B),
            danger = Color(0xFFEF4444),
            isLight = false
        )
        ThemeMode.DARK -> JarvisColors(
            bgTop = Color(0xFF071120),
            bgBottom = Color(0xFF0D1B2E),
            glassSurface = Color(0x1CFFFFFF),
            glassSurfaceStrong = Color(0xCC0F2038),
            glassBorder = accent.copy(alpha = 0.30f),
            accent = accent,
            accentSecondary = accentSecondary,
            textPrimary = Color(0xFFF1F5F9),
            textSecondary = Color(0xFF94A3B8),
            success = Color(0xFF10B981),
            warning = Color(0xFFF59E0B),
            danger = Color(0xFFEF4444),
            isLight = false
        )
        ThemeMode.LIGHT -> JarvisColors(
            bgTop = Color(0xFFEFF6FF),
            bgBottom = Color(0xFFE2E8F0),
            glassSurface = Color(0xBFFFFFFF),
            glassSurfaceStrong = Color(0xE6FFFFFF),
            glassBorder = accent.copy(alpha = 0.40f),
            accent = if (accentPreset == AccentPreset.CYAN_ARC) Color(0xFF0284C7) else accent,
            accentSecondary = accentSecondary,
            textPrimary = Color(0xFF0F172A),
            textSecondary = Color(0xFF475569),
            success = Color(0xFF059669),
            warning = Color(0xFFD97706),
            danger = Color(0xFFDC2626),
            isLight = true
        )
    }

    val m3Scheme = if (jarvisColors.isLight) {
        lightColorScheme(
            primary = jarvisColors.accent,
            secondary = jarvisColors.accentSecondary,
            background = jarvisColors.bgTop,
            surface = jarvisColors.glassSurfaceStrong,
            onPrimary = Color.White,
            onBackground = jarvisColors.textPrimary,
            onSurface = jarvisColors.textPrimary,
            error = jarvisColors.danger
        )
    } else {
        darkColorScheme(
            primary = jarvisColors.accent,
            secondary = jarvisColors.accentSecondary,
            background = jarvisColors.bgTop,
            surface = jarvisColors.glassSurfaceStrong,
            onPrimary = Color(0xFF020617),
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
