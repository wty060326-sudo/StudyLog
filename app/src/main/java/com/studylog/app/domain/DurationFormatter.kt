package com.studylog.app.domain

import java.util.Locale

object DurationFormatter {

    fun formatClock(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val seconds = safe % 60
        return if (hours > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatFullClock(totalSeconds: Long): Triple<String, String, String> {
        val safe = totalSeconds.coerceAtLeast(0L)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val seconds = safe % 60
        return Triple(
            String.format(Locale.US, "%02d", hours),
            String.format(Locale.US, "%02d", minutes),
            String.format(Locale.US, "%02d", seconds)
        )
    }

    fun formatHuman(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val totalMinutes = safe / 60
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            safe == 0L -> "0分钟"
            safe < 60L -> "${safe}秒"
            hours == 0L -> "${minutes}分钟"
            minutes == 0L -> "${hours}小时"
            else -> "${hours}小时${minutes}分"
        }
    }

    fun formatShortHours(totalSeconds: Long): String {
        val hours = totalSeconds.coerceAtLeast(0L) / 3600.0
        return if (hours >= 10.0) {
            String.format(Locale.US, "%.0fh", hours)
        } else if (hours >= 1.0) {
            String.format(Locale.US, "%.1fh", hours)
        } else {
            val mins = (totalSeconds.coerceAtLeast(0L) / 60L)
            "${mins}m"
        }
    }
}
