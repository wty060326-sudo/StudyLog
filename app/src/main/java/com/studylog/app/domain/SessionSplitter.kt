package com.studylog.app.domain

import com.studylog.app.data.local.entity.SessionMode
import com.studylog.app.data.local.entity.StudySessionEntity
import java.time.Instant
import java.time.ZoneId
import kotlin.math.max

/**
 * Attributes a study session to the local calendar day on which it started
 * (sessions started before 24:00 of Day 1 stay completely on Day 1 even if they finish after midnight).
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
        val startDate = Instant.ofEpochMilli(startTimeMillis).atZone(zoneId).toLocalDate()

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
}
