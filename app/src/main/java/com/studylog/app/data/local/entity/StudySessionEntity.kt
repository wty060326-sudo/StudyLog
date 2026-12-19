package com.studylog.app.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class SessionMode {
    STOPWATCH,
    POMODORO,
    MANUAL
}

@Entity(
    tableName = "study_sessions",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["dateEpochDay"]),
        Index(value = ["subjectId"]),
        Index(value = ["startTimeMillis"])
    ]
)
data class StudySessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val subjectId: Long,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val durationSeconds: Long,
    val dateEpochDay: Long,
    val mode: SessionMode,
    val pomodoroCount: Int = 0,
    val note: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class StudySessionWithSubject(
    @Embedded val session: StudySessionEntity,
    @Relation(
        parentColumn = "subjectId",
        entityColumn = "id"
    )
    val subject: SubjectEntity
)

data class DailyDurationTuple(
    val dateEpochDay: Long,
    val totalSeconds: Long
)

data class SubjectDurationTuple(
    val subjectId: Long,
    val totalSeconds: Long,
    val sessionCount: Int
)
