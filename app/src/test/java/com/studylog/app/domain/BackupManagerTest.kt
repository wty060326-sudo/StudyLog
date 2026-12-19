package com.studylog.app.domain

import com.studylog.app.data.local.entity.SessionMode
import com.studylog.app.data.local.entity.StudySessionEntity
import com.studylog.app.data.local.entity.StudySessionWithSubject
import com.studylog.app.data.local.entity.SubjectEntity
import com.studylog.app.data.preferences.UserPreferences
import com.studylog.app.domain.backup.BackupManager
import com.studylog.app.ui.theme.ThemeConfig
import com.studylog.app.ui.theme.ThemePreset
import com.studylog.app.ui.theme.WallpaperType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class BackupManagerTest {

    @Test
    fun jsonExportAndImportRoundTripMatchesOriginal() {
        val subjects = listOf(
            SubjectEntity(1, "英语", 0xFF10B981, "language", sortOrder = 0),
            SubjectEntity(2, "数学", 0xFFF59E0B, "math", sortOrder = 1)
        )
        val todayEpoch = LocalDate.of(2026, 12, 19).toEpochDay()
        val sessions = listOf(
            StudySessionEntity(
                id = 10,
                subjectId = 1,
                startTimeMillis = 1797660000000L,
                endTimeMillis = 1797661800000L,
                durationSeconds = 1800L,
                dateEpochDay = todayEpoch,
                mode = SessionMode.POMODORO,
                pomodoroCount = 1,
                note = "背诵核心词汇"
            )
        )
        val prefs = UserPreferences(
            theme = ThemeConfig(
                preset = ThemePreset.WARM_PAPER,
                useCustomAccent = true,
                customAccentArgb = 0xFFC2593E,
                wallpaperType = WallpaperType.SUNSET_PAPER,
                cardTransparency = 0.78f
            ),
            dailyGoalMinutes = 150
        )

        val json = BackupManager.exportToJson(subjects, sessions, prefs)
        val parsed = BackupManager.parseFromJson(json).getOrThrow()

        assertEquals(2, parsed.subjects.size)
        assertEquals(1, parsed.sessions.size)
        assertEquals("背诵核心词汇", parsed.sessions[0].note)
        assertEquals(150, parsed.preferences?.dailyGoalMinutes)
        assertEquals(ThemePreset.WARM_PAPER, parsed.preferences?.theme?.preset)
        assertEquals(WallpaperType.SUNSET_PAPER, parsed.preferences?.theme?.wallpaperType)
        assertTrue(parsed.preferences?.theme?.useCustomAccent == true)
    }

    @Test
    fun csvExportIncludesUtf8BomAndEscapesCommasAndQuotes() {
        val subject = SubjectEntity(1, "编程, Kotlin", 0xFF8B5CF6, "code")
        val todayEpoch = LocalDate.of(2026, 12, 19).toEpochDay()
        val item = StudySessionWithSubject(
            session = StudySessionEntity(
                id = 1,
                subjectId = 1,
                startTimeMillis = 1797660000000L,
                endTimeMillis = 1797661800000L,
                durationSeconds = 1800L,
                dateEpochDay = todayEpoch,
                mode = SessionMode.MANUAL,
                note = "学习 \"Room\", 进展顺利"
            ),
            subject = subject
        )

        val csv = BackupManager.exportToCsv(listOf(item), ZoneId.of("Asia/Shanghai"))

        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("\"编程, Kotlin\""))
        assertTrue(csv.contains("\"学习 \"\"Room\"\", 进展顺利\""))
        assertTrue(csv.contains("30.00"))
    }

    @Test
    fun invalidJsonReturnsFailure() {
        val result = BackupManager.parseFromJson("{not valid json")
        assertTrue(result.isFailure)
    }
}
