package com.studylog.app.domain

import com.studylog.app.data.local.entity.SessionMode
import com.studylog.app.data.local.entity.StudySessionEntity
import java.time.Instant
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * Splits a study session across local midnight boundaries so daily totals,
 * streaks, and heatmaps reflect accurate per-day study time.
 */
object SessionSplitter {

    fun splitByMidnight(
        subjectId: Long,
        startTimeMillis: Long,
        endTimeMillis: Long,
        durationSeconds: Long,
        mode: SessionMode,
        pomodoroCount: Int = 0,
        note: String = "",
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<StudySessionEntity> {
        val safeDuration = max(0L, durationSeconds)
        if (safeDuration == 0L) return emptyList()

        val safeEnd = max(startTimeMillis + 1000L, endTimeMillis)
        val startZdt = Instant.ofEpochMilli(startTimeMillis).atZone(zoneId)
        val endZdt = Instant.ofEpochMilli(safeEnd).atZone(zoneId)

        val startDate = startZdt.toLocalDate()
        val endDate = endZdt.toLocalDate()

        if (startDate == endDate) {
            return listOf(
                StudySessionEntity(
                    subjectId = subjectId,
                    startTimeMillis = startTimeMillis,
                    endTimeMillis = safeEnd,
                    durationSeconds = safeDuration,
                    dateEpochDay = startDate.toEpochDay(),
                    mode = mode,
                    pomodoroCount = pomodoroCount,
                    note = note.trim()
                )
            )
        }

        // Collect wall-clock spans for each calendar day covered by [startTimeMillis, safeEnd]
        data class DaySpan(
            val epochDay: Long,
            val spanStart: Long,
            val spanEnd: Long
        ) {
            val wallMillis: Long get() = max(0L, spanEnd - spanStart)
        }

        val spans = mutableListOf<DaySpan>()
        var cursorDate = startDate
        var cursorStart = startTimeMillis

        while (!cursorDate.isAfter(endDate)) {
            val nextMidnightMillis = cursorDate.plusDays(1)
                .atStartOfDay(zoneId)
                .toInstant()
                .toEpochMilli()
            val segmentEnd = minOf(safeEnd, nextMidnightMillis)
            if (segmentEnd > cursorStart) {
                spans += DaySpan(
                    epochDay = cursorDate.toEpochDay(),
                    spanStart = cursorStart,
                    spanEnd = segmentEnd
                )
            }
            cursorDate = cursorDate.plusDays(1)
            cursorStart = nextMidnightMillis
        }

        if (spans.isEmpty()) {
            return listOf(
                StudySessionEntity(
                    subjectId = subjectId,
                    startTimeMillis = startTimeMillis,
                    endTimeMillis = safeEnd,
                    durationSeconds = safeDuration,
                    dateEpochDay = startDate.toEpochDay(),
                    mode = mode,
                    pomodoroCount = pomodoroCount,
                    note = note.trim()
                )
            )
        }

        val totalWallMillis = spans.sumOf { it.wallMillis }.coerceAtLeast(1L)
        var remainingSeconds = safeDuration
        val result = mutableListOf<StudySessionEntity>()

        spans.forEachIndexed { index, span ->
            val allocated = if (index == spans.lastIndex) {
                remainingSeconds
            } else {
                val proportion = span.wallMillis.toDouble() / totalWallMillis.toDouble()
                (safeDuration * proportion).roundToLong().coerceIn(0L, remainingSeconds)
            }
            remainingSeconds -= allocated

            if (allocated > 0L) {
                result += StudySessionEntity(
                    subjectId = subjectId,
                    startTimeMillis = span.spanStart,
                    endTimeMillis = span.spanEnd,
                    durationSeconds = allocated,
                    dateEpochDay = span.epochDay,
                    mode = mode,
                    pomodoroCount = if (index == spans.lastIndex) pomodoroCount else 0,
                    note = note.trim()
                )
            }
        }

        return result
    }
}
