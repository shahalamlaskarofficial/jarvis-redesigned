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
        bgTop = Color(0xFF0C121D),
        bgBottom = Color(0xFF131C2B),
        glassSurface = Color(0x14FFFFFF),
        glassSurfaceStrong = Color(0xCC172133),
        glassBorder = Color(0x24FFFFFF),
        accent = Color(0xFF6BA8E5),
        accentSecondary = Color(0xFF8AB4F8),
        textPrimary = Color(0xFFE4EAF3),
        textSecondary = Color(0xFF94A3B8),
        success = Color(0xFF4FB286),
        warning = Color(0xFFDFA356),
        danger = Color(0xFFE06C75),
        isLight = false
    )
}

private val JarvisTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        letterSpacing = 0.2.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        letterSpacing = 0.15.sp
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
    content: @Composable () -> Unit
) {
    // Eye-comfortable, muted, modern liquid-glass accents (zero harsh neon glare)
    val (accent, accentSecondary) = when (accentPreset) {
        AccentPreset.CYAN_ARC -> Color(0xFF6BA8E5) to Color(0xFF8AB4F8)      // Frost Sapphire
        AccentPreset.EMERALD_PULSE -> Color(0xFF52B788) to Color(0xFF74C69D) // Sage Mist
        AccentPreset.AMBER_STARK -> Color(0xFFDFA356) to Color(0xFFE8BA7A)   // Warm Sand
        AccentPreset.VIOLET_NEURAL -> Color(0xFF9B87F5) to Color(0xFFB4A5FA) // Soft Lilac
    }

    val jarvisColors = when (themeMode) {
        ThemeMode.DARK -> JarvisColors(
            bgTop = Color(0xFF0C121D),
            bgBottom = Color(0xFF131C2B),
            glassSurface = Color(0x14E2E8F0),
            glassSurfaceStrong = Color(0xCC162030),
            glassBorder = Color(0x22CBD5E1),
            accent = accent,
            accentSecondary = accentSecondary,
            textPrimary = Color(0xFFE4EAF3),
            textSecondary = Color(0xFF94A3B8),
            success = Color(0xFF4FB286),
            warning = Color(0xFFDFA356),
            danger = Color(0xFFE06C75),
            isLight = false
        )
        ThemeMode.AMOLED -> JarvisColors(
            bgTop = Color(0xFF06090F),
            bgBottom = Color(0xFF0B111C),
            glassSurface = Color(0x12E2E8F0),
            glassSurfaceStrong = Color(0xCC101724),
            glassBorder = Color(0x1ECBD5E1),
            accent = accent,
            accentSecondary = accentSecondary,
            textPrimary = Color(0xFFDFE6F0),
            textSecondary = Color(0xFF8C9BB0),
            success = Color(0xFF4FB286),
            warning = Color(0xFFDFA356),
            danger = Color(0xFFE06C75),
            isLight = false
        )
        ThemeMode.LIGHT -> JarvisColors(
            bgTop = Color(0xFFF2F5F9),
            bgBottom = Color(0xFFE5ECF4),
            glassSurface = Color(0xB8FFFFFF),
            glassSurfaceStrong = Color(0xE8FFFFFF),
            glassBorder = Color(0x3364748B),
            accent = when (accentPreset) {
                AccentPreset.CYAN_ARC -> Color(0xFF2F6FA8)
                AccentPreset.EMERALD_PULSE -> Color(0xFF2D7A59)
                AccentPreset.AMBER_STARK -> Color(0xFFB07222)
                AccentPreset.VIOLET_NEURAL -> Color(0xFF6653C4)
            },
            accentSecondary = accentSecondary,
            textPrimary = Color(0xFF1E293B),
            textSecondary = Color(0xFF475569),
            success = Color(0xFF2F855A),
            warning = Color(0xFFB7791F),
            danger = Color(0xFFC53030),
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
            onPrimary = Color(0xFF0B111C),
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
