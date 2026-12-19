package com.studylog.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Pure-Kotlin tonal color scheme generator from an arbitrary user-picked seed color.
 * Keeps zero android.graphics.Color calls so it can be unit-tested on the JVM directly.
 */
object ColorGenerator {

    data class Hsl(val hue: Float, val saturation: Float, val lightness: Float)

    fun argbToHsl(argb: Long): Hsl {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f

        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val delta = maxC - minC
        val l = (maxC + minC) / 2f

        val s = if (delta == 0f) {
            0f
        } else {
            delta / (1f - abs(2f * l - 1f))
        }

        val h = when {
            delta == 0f -> 0f
            maxC == r -> 60f * (((g - b) / delta) % 6f)
            maxC == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

        return Hsl(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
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

        val r = ((r1 + m) * 255f).toInt().coerceIn(0, 255)
        val g = ((g1 + m) * 255f).toInt().coerceIn(0, 255)
        val b = ((b1 + m) * 255f).toInt().coerceIn(0, 255)

        return (0xFFL shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
    }

    fun relativeLuminance(argb: Long): Double {
        fun channel(v: Long): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        val r = channel((argb shr 16) and 0xFF)
        val g = channel((argb shr 8) and 0xFF)
        val b = channel(argb and 0xFF)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    fun contrastRatio(argb1: Long, argb2: Long): Double {
        val l1 = relativeLuminance(argb1)
        val l2 = relativeLuminance(argb2)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    fun bestOnColorArgb(backgroundArgb: Long): Long {
        val whiteContrast = contrastRatio(backgroundArgb, 0xFFFFFFFF)
        val darkContrast = contrastRatio(backgroundArgb, 0xFF101318)
        return if (whiteContrast >= darkContrast) 0xFFFFFFFF else 0xFF101318
    }

    fun parseHexColor(hex: String): Long? {
        val cleaned = hex.trim().removePrefix("#")
        if (cleaned.length != 6 && cleaned.length != 8) return null
        val parsed = cleaned.toLongOrNull(16) ?: return null
        return if (cleaned.length == 6) (0xFF000000L or parsed) else parsed
    }

    fun formatHexColor(argb: Long): String {
        val rgb = argb and 0xFFFFFFL
        return String.format("#%06X", rgb)
    }

    fun generateColorScheme(seedArgb: Long, darkTheme: Boolean): ColorScheme {
        val hsl = argbToHsl(seedArgb)
        val baseHue = hsl.hue
        val baseSat = hsl.saturation.coerceIn(0.28f, 0.85f)
        val secondaryHue = (baseHue + 34f) % 360f
        val tertiaryHue = (baseHue + 165f) % 360f

        return if (!darkTheme) {
            val primaryArgb = hslToArgb(baseHue, baseSat, 0.42f)
            val primaryContainerArgb = hslToArgb(baseHue, (baseSat * 0.72f).coerceAtMost(0.75f), 0.90f)
            val secondaryArgb = hslToArgb(secondaryHue, (baseSat * 0.55f).coerceIn(0.20f, 0.55f), 0.44f)
            val secondaryContainerArgb = hslToArgb(secondaryHue, (baseSat * 0.45f).coerceIn(0.18f, 0.50f), 0.91f)
            val tertiaryArgb = hslToArgb(tertiaryHue, (baseSat * 0.60f).coerceIn(0.25f, 0.65f), 0.42f)
            val tertiaryContainerArgb = hslToArgb(tertiaryHue, (baseSat * 0.50f).coerceIn(0.20f, 0.55f), 0.90f)

            lightColorScheme(
                primary = Color(primaryArgb),
                onPrimary = Color(bestOnColorArgb(primaryArgb)),
                primaryContainer = Color(primaryContainerArgb),
                onPrimaryContainer = Color(hslToArgb(baseHue, baseSat, 0.16f)),
                secondary = Color(secondaryArgb),
                onSecondary = Color(bestOnColorArgb(secondaryArgb)),
                secondaryContainer = Color(secondaryContainerArgb),
                onSecondaryContainer = Color(hslToArgb(secondaryHue, baseSat * 0.6f, 0.18f)),
                tertiary = Color(tertiaryArgb),
                onTertiary = Color(bestOnColorArgb(tertiaryArgb)),
                tertiaryContainer = Color(tertiaryContainerArgb),
                onTertiaryContainer = Color(hslToArgb(tertiaryHue, baseSat * 0.6f, 0.18f)),
                background = Color(hslToArgb(baseHue, 0.14f, 0.98f)),
                onBackground = Color(0xFF151821),
                surface = Color(hslToArgb(baseHue, 0.12f, 0.98f)),
                onSurface = Color(0xFF151821),
                surfaceVariant = Color(hslToArgb(baseHue, 0.16f, 0.92f)),
                onSurfaceVariant = Color(0xFF475063),
                surfaceContainerLowest = Color(0xFFFFFFFF),
                surfaceContainerLow = Color(hslToArgb(baseHue, 0.14f, 0.96f)),
                surfaceContainer = Color(hslToArgb(baseHue, 0.16f, 0.94f)),
                surfaceContainerHigh = Color(hslToArgb(baseHue, 0.18f, 0.91f)),
                outline = Color(hslToArgb(baseHue, 0.12f, 0.72f)),
                outlineVariant = Color(hslToArgb(baseHue, 0.12f, 0.85f))
            )
        } else {
            val primaryArgb = hslToArgb(baseHue, (baseSat * 0.92f).coerceIn(0.42f, 0.88f), 0.72f)
            val primaryContainerArgb = hslToArgb(baseHue, (baseSat * 0.70f).coerceIn(0.28f, 0.65f), 0.25f)
            val secondaryArgb = hslToArgb(secondaryHue, (baseSat * 0.55f).coerceIn(0.25f, 0.60f), 0.74f)
            val secondaryContainerArgb = hslToArgb(secondaryHue, (baseSat * 0.45f).coerceIn(0.20f, 0.50f), 0.24f)
            val tertiaryArgb = hslToArgb(tertiaryHue, (baseSat * 0.60f).coerceIn(0.30f, 0.65f), 0.72f)
            val tertiaryContainerArgb = hslToArgb(tertiaryHue, (baseSat * 0.50f).coerceIn(0.22f, 0.55f), 0.24f)

            darkColorScheme(
                primary = Color(primaryArgb),
                onPrimary = Color(bestOnColorArgb(primaryArgb)),
                primaryContainer = Color(primaryContainerArgb),
                onPrimaryContainer = Color(hslToArgb(baseHue, baseSat, 0.90f)),
                secondary = Color(secondaryArgb),
                onSecondary = Color(bestOnColorArgb(secondaryArgb)),
                secondaryContainer = Color(secondaryContainerArgb),
                onSecondaryContainer = Color(hslToArgb(secondaryHue, baseSat * 0.5f, 0.90f)),
                tertiary = Color(tertiaryArgb),
                onTertiary = Color(bestOnColorArgb(tertiaryArgb)),
                tertiaryContainer = Color(tertiaryContainerArgb),
                onTertiaryContainer = Color(hslToArgb(tertiaryHue, baseSat * 0.5f, 0.90f)),
                background = Color(hslToArgb(baseHue, 0.18f, 0.08f)),
                onBackground = Color(0xFFE9EDF5),
                surface = Color(hslToArgb(baseHue, 0.18f, 0.09f)),
                onSurface = Color(0xFFE9EDF5),
                surfaceVariant = Color(hslToArgb(baseHue, 0.18f, 0.17f)),
                onSurfaceVariant = Color(0xFFB3BCCB),
                surfaceContainerLowest = Color(hslToArgb(baseHue, 0.20f, 0.06f)),
                surfaceContainerLow = Color(hslToArgb(baseHue, 0.18f, 0.11f)),
                surfaceContainer = Color(hslToArgb(baseHue, 0.18f, 0.14f)),
                surfaceContainerHigh = Color(hslToArgb(baseHue, 0.18f, 0.18f)),
                outline = Color(hslToArgb(baseHue, 0.14f, 0.38f)),
                outlineVariant = Color(hslToArgb(baseHue, 0.14f, 0.24f))
            )
        }
    }
}
