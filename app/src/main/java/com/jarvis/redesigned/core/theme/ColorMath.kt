package com.jarvis.redesigned.core.theme

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure Kotlin HSL/RGB/Hex engine for custom user accent colors.
 * Zero Android framework dependencies so it is 100% JVM unit-testable.
 */
object ColorMath {

    data class Hsl(val hue: Float, val saturation: Float, val lightness: Float)

    fun normalizeHex(raw: String, fallback: String = "#E5A93B"): String {
        val cleaned = raw.trim().removePrefix("#").uppercase()
        if (cleaned.length == 6 && cleaned.all { it in '0'..'9' || it in 'A'..'F' }) {
            return "#$cleaned"
        }
        return fallback
    }

    fun parseHexToArgb(hex: String, fallbackArgb: Long = 0xFFE5A93BL): Long {
        val norm = normalizeHex(hex, "")
        if (norm.length != 7) return fallbackArgb
        val rgb = norm.substring(1).toLongOrNull(16) ?: return fallbackArgb
        return 0xFF000000L or rgb
    }

    fun argbToHex(argb: Long): String {
        val r = ((argb shr 16) and 0xFF).toInt()
        val g = ((argb shr 8) and 0xFF).toInt()
        val b = (argb and 0xFF).toInt()
        return String.format("#%02X%02X%02X", r, g, b)
    }

    fun hslToArgb(hue: Float, saturation: Float, lightness: Float): Long {
        val h = ((hue % 360f) + 360f) % 360f
        val s = saturation.coerceIn(0f, 1f)
        val l = lightness.coerceIn(0f, 1f)

        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f

        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }

        val r = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255)
        val g = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255)
        val b = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)
        return 0xFF000000L or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
    }

    fun argbToHsl(argb: Long): Hsl {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f

        val maxVal = max(r, max(g, b))
        val minVal = min(r, min(g, b))
        val delta = maxVal - minVal
        val l = (maxVal + minVal) / 2f

        val s = if (delta == 0f) 0f else delta / (1f - abs(2f * l - 1f))
        val h = when {
            delta == 0f -> 0f
            maxVal == r -> 60f * (((g - b) / delta) % 6f)
            maxVal == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }
        return Hsl(
            hue = if (h < 0f) h + 360f else h,
            saturation = s.coerceIn(0f, 1f),
            lightness = l.coerceIn(0f, 1f)
        )
    }

    fun deriveSecondaryArgb(primaryArgb: Long): Long {
        val hsl = argbToHsl(primaryArgb)
        return hslToArgb(
            hue = (hsl.hue + 14f) % 360f,
            saturation = (hsl.saturation * 0.88f).coerceIn(0.15f, 0.92f),
            lightness = (hsl.lightness + 0.12f).coerceIn(0.25f, 0.85f)
        )
    }

    fun deriveLightModeAccent(primaryArgb: Long): Long {
        val hsl = argbToHsl(primaryArgb)
        return hslToArgb(
            hue = hsl.hue,
            saturation = hsl.saturation.coerceIn(0.20f, 0.85f),
            lightness = hsl.lightness.coerceAtMost(0.42f)
        )
    }

    fun isBrightColor(argb: Long): Boolean {
        val r = ((argb shr 16) and 0xFF) / 255.0
        val g = ((argb shr 8) and 0xFF) / 255.0
        val b = (argb and 0xFF) / 255.0
        val luminance = 0.2126 * r + 0.7152 * g + 0.0722 * b
        return luminance > 0.56
    }
}
