package com.studylog.app.ui.common

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

data class SliceGradientColors(
    val startArgb: Int,
    val endArgb: Int,
    val accentArgb: Int
)

/**
 * Shared aesthetic palette harmonizer and exact geometric placement solver for
 * solid gradient Pie Charts (used in both StatsScreen and DailyPosterExporter).
 */
object PieChartStyle {

    /**
     * Softens raw high-saturation accent colors into a cohesive satin 2-stop gradient
     * that maintains crisp contrast for white on-slice typography while harmonizing with
     * pastel light cards and deep dark themes alike.
     */
    fun sliceGradient(rawArgb: Long): SliceGradientColors {
        val c = rawArgb.toInt()
        val r = ((c shr 16) and 0xFF) / 255f
        val g = ((c shr 8) and 0xFF) / 255f
        val b = (c and 0xFF) / 255f

        val (h, s, l) = rgbToHsl(r, g, b)

        // Editorial satin saturation and rich mid-lightness for crisp white text contrast
        val satinS = s.coerceIn(0.46f, 0.68f)
        val deepL = l.coerceIn(0.46f, 0.54f)
        val lightL = (deepL + 0.11f).coerceAtMost(0.67f)
        val shiftedH = (h + 10f) % 360f

        val startArgb = hslToArgb(h, satinS, deepL)
        val endArgb = hslToArgb(shiftedH, (satinS * 0.96f).coerceIn(0.42f, 0.68f), lightL)
        val accentArgb = hslToArgb(h, (satinS * 1.04f).coerceIn(0.48f, 0.72f), (deepL - 0.03f).coerceAtLeast(0.40f))

        return SliceGradientColors(
            startArgb = startArgb,
            endArgb = endArgb,
            accentArgb = accentArgb
        )
    }

    /**
     * Finds the optimal (dx, dy) offset from pie center (0, 0) to draw a label box of
     * (boxWidth, boxHeight) strictly inside a pie wedge [startAngleDeg, startAngleDeg + sweepAngleDeg].
     *
     * Returns null if the wedge is too narrow to hold the text comfortably without clipping
     * across radial seams or the outer rim — signaling that a rim-hugging floating pill should be used.
     */
    fun findInsideLabelOffset(
        startAngleDeg: Float,
        sweepAngleDeg: Float,
        radius: Float,
        boxWidth: Float,
        boxHeight: Float,
        rimPadding: Float = radius * 0.065f,
        edgeAnglePaddingDeg: Float = 2.0f
    ): Pair<Float, Float>? {
        if (radius <= 0f || sweepAngleDeg <= 0f) return null

        // Full 360-degree single-subject pie: place cleanly at dead center
        if (sweepAngleDeg >= 358f) {
            return if (hypot(boxWidth / 2f, boxHeight / 2f) <= radius - rimPadding) {
                0f to 0f
            } else {
                null
            }
        }

        // Minimum sweep guard so tiny slivers never attempt cramped internal labels
        if (sweepAngleDeg < 40f) return null

        val midAngleDeg = startAngleDeg + sweepAngleDeg / 2f
        val midRad = midAngleDeg * PI / 180.0
        val cosM = cos(midRad).toFloat()
        val sinM = sin(midRad).toFloat()

        // Smooth radial candidates ordered from most visually balanced outward/inward
        val candidates = when {
            sweepAngleDeg >= 260f -> floatArrayOf(0.24f, 0.30f, 0.38f, 0.16f, 0.44f)
            sweepAngleDeg >= 200f -> floatArrayOf(0.36f, 0.42f, 0.30f, 0.48f, 0.24f)
            sweepAngleDeg >= 130f -> floatArrayOf(0.46f, 0.42f, 0.50f, 0.38f, 0.54f, 0.58f)
            else -> floatArrayOf(0.58f, 0.62f, 0.54f, 0.66f, 0.50f, 0.70f)
        }

        val halfW = boxWidth / 2f + radius * 0.015f
        val halfH = boxHeight / 2f + radius * 0.015f
        val maxDist = (radius - rimPadding).coerceAtLeast(1f)
        val minAngle = edgeAnglePaddingDeg
        val maxAngle = sweepAngleDeg - edgeAnglePaddingDeg

        for (frac in candidates) {
            val cx = radius * frac * cosM
            val cy = radius * frac * sinM

            val corners = arrayOf(
                (cx - halfW) to (cy - halfH),
                (cx + halfW) to (cy - halfH),
                (cx - halfW) to (cy + halfH),
                (cx + halfW) to (cy + halfH)
            )

            var allInside = true
            for ((x, y) in corners) {
                val dist = hypot(x, y)
                if (dist > maxDist) {
                    allInside = false
                    break
                }
                // For corners very near the pie center on >180° slices, allow crossing center only if sweep >= 200°
                if (dist < radius * 0.06f && sweepAngleDeg < 200f) {
                    allInside = false
                    break
                }
                val cornerAngle = (atan2(y.toDouble(), x.toDouble()) * 180.0 / PI).toFloat()
                val relAngle = normalizeAngle360(cornerAngle - startAngleDeg)
                if (relAngle < minAngle || relAngle > maxAngle) {
                    allInside = false
                    break
                }
            }

            if (allInside) {
                return cx to cy
            }
        }

        return null
    }

    /**
     * Formats a slice ratio (0..1) cleanly as a percentage string for pie chart breakdowns.
     */
    fun formatPercent(ratio: Float): String {
        val pct = (ratio.coerceIn(0f, 1f) * 100f)
        return when {
            pct >= 99.95f -> "100%"
            pct <= 0f -> "0%"
            pct < 0.1f -> "<0.1%"
            else -> String.format(java.util.Locale.US, "%.1f%%", pct)
        }
    }

    /**
     * Computes the starting angle (in degrees, 0 = 3 o'clock, 90 = 6 o'clock) so that
     * the largest slice (index 0) is centered symmetrically at the bottom (6 o'clock).
     * Consequently, smaller slices split evenly across the left and right of 12 o'clock
     * instead of crowding into one corner and misaligning labels.
     */
    fun balancedStartAngle(firstSliceSweepDeg: Float, sliceCount: Int): Float {
        if (sliceCount <= 1) return -90f
        return 90f - firstSliceSweepDeg / 2f
    }

    private fun normalizeAngle360(deg: Float): Float {
        var a = deg % 360f
        if (a < 0f) a += 360f
        return a
    }

    private fun rgbToHsl(r: Float, g: Float, b: Float): Triple<Float, Float, Float> {
        val cMax = max(r, max(g, b))
        val cMin = min(r, min(g, b))
        val delta = cMax - cMin
        val l = (cMax + cMin) / 2f

        val s = if (delta == 0f) {
            0f
        } else {
            delta / (1f - kotlin.math.abs(2f * l - 1f))
        }

        val h = when {
            delta == 0f -> 0f
            cMax == r -> 60f * (((g - b) / delta) % 6f)
            cMax == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

        return Triple(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
    }

    private fun hslToArgb(h: Float, s: Float, l: Float): Int {
        val c = (1f - kotlin.math.abs(2f * l - 1f)) * s
        val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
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
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}
