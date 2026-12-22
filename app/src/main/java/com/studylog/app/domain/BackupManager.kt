package com.studylog.app.domain.backup

import com.studylog.app.data.local.entity.SessionMode
import com.studylog.app.data.local.entity.StudySessionEntity
import com.studylog.app.data.local.entity.StudySessionWithSubject
import com.studylog.app.data.local.entity.SubjectEntity
import com.studylog.app.data.preferences.PomodoroConfig
import com.studylog.app.data.preferences.ReminderConfig
import com.studylog.app.data.preferences.UserPreferences
import com.studylog.app.domain.CountdownItem
import com.studylog.app.ui.theme.AppearanceMode
import com.studylog.app.ui.theme.CardCornerStyle
import com.studylog.app.ui.theme.ThemeConfig
import com.studylog.app.ui.theme.ThemePreset
import com.studylog.app.ui.theme.TimerVisualStyle
import com.studylog.app.ui.theme.WallpaperType
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Serializable
data class StudyLogBackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val subjects: List<SubjectBackupDto>,
    val sessions: List<SessionBackupDto>,
    val settings: SettingsBackupDto? = null
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@Serializable
data class SubjectBackupDto(
    val id: Long,
    val name: String,
    val colorArgb: Long,
    val iconKey: String,
    val sortOrder: Int = 0,
    val isArchived: Boolean = false,
    val createdAtMillis: Long = 0L
)

@Serializable
data class SessionBackupDto(
    val id: Long = 0L,
    val subjectId: Long,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val durationSeconds: Long,
    val dateEpochDay: Long,
    val mode: String,
    val pomodoroCount: Int = 0,
    val note: String = "",
    val createdAtMillis: Long = 0L
)

@Serializable
data class SettingsBackupDto(
    val dailyGoalMinutes: Int = 120,
    val focusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val cyclesBeforeLongBreak: Int = 4,
    val autoStartBreak: Boolean = false,
    val enableSound: Boolean = true,
    val enableVibration: Boolean = true,
    val themePreset: String = ThemePreset.LAVENDER_STAR.name,
    val appearanceMode: String = AppearanceMode.SYSTEM.name,
    val useCustomAccent: Boolean = false,
    val customAccentArgb: Long = 0xFF7C4DFF,
    val timerVisualStyle: String = TimerVisualStyle.RING.name,
    val cardCornerStyle: String = CardCornerStyle.ROUNDED.name,
    val wallpaperType: String = WallpaperType.LAVENDER_DREAM.name,
    val wallpaperDimAlpha: Float = 0.22f,
    val wallpaperBlurDp: Float = 0f,
    val cardTransparency: Float = 0.82f,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val reminderSkipIfGoalMet: Boolean = true,
    val countdowns: List<CountdownItem> = emptyList()
)

data class ParsedBackup(
    val subjects: List<SubjectEntity>,
    val sessions: List<StudySessionEntity>,
    val preferences: UserPreferences?
)

object BackupManager {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

    fun exportToJson(
        subjects: List<SubjectEntity>,
        sessions: List<StudySessionEntity>,
        preferences: UserPreferences? = null,
        exportedAtMillis: Long = System.currentTimeMillis()
    ): String {
        val payload = StudyLogBackupPayload(
            schemaVersion = StudyLogBackupPayload.CURRENT_SCHEMA_VERSION,
            exportedAtMillis = exportedAtMillis,
            subjects = subjects.map {
                SubjectBackupDto(
                    id = it.id,
                    name = it.name,
                    colorArgb = it.colorArgb,
                    iconKey = it.iconKey,
                    sortOrder = it.sortOrder,
                    isArchived = it.isArchived,
                    createdAtMillis = it.createdAtMillis
                )
            },
            sessions = sessions.map {
                SessionBackupDto(
                    id = it.id,
                    subjectId = it.subjectId,
                    startTimeMillis = it.startTimeMillis,
                    endTimeMillis = it.endTimeMillis,
                    durationSeconds = it.durationSeconds,
                    dateEpochDay = it.dateEpochDay,
                    mode = it.mode.name,
                    pomodoroCount = it.pomodoroCount,
                    note = it.note,
                    createdAtMillis = it.createdAtMillis
                )
            },
            settings = preferences?.let { prefs ->
                SettingsBackupDto(
                    dailyGoalMinutes = prefs.dailyGoalMinutes,
                    focusMinutes = prefs.pomodoro.focusMinutes,
                    shortBreakMinutes = prefs.pomodoro.shortBreakMinutes,
                    longBreakMinutes = prefs.pomodoro.longBreakMinutes,
                    cyclesBeforeLongBreak = prefs.pomodoro.cyclesBeforeLongBreak,
                    autoStartBreak = prefs.pomodoro.autoStartBreak,
                    enableSound = prefs.pomodoro.enableSound,
                    enableVibration = prefs.pomodoro.enableVibration,
                    themePreset = prefs.theme.preset.name,
                    appearanceMode = prefs.theme.appearanceMode.name,
                    useCustomAccent = prefs.theme.useCustomAccent,
                    customAccentArgb = prefs.theme.customAccentArgb,
                    timerVisualStyle = prefs.theme.timerVisualStyle.name,
                    cardCornerStyle = prefs.theme.cardCornerStyle.name,
                    wallpaperType = prefs.theme.wallpaperType.name,
                    wallpaperDimAlpha = prefs.theme.wallpaperDimAlpha,
                    wallpaperBlurDp = prefs.theme.wallpaperBlurDp,
                    cardTransparency = prefs.theme.cardTransparency,
                    reminderEnabled = prefs.reminder.enabled,
                    reminderHour = prefs.reminder.hour,
                    reminderMinute = prefs.reminder.minute,
                    reminderSkipIfGoalMet = prefs.reminder.skipIfGoalMet,
                    countdowns = prefs.countdowns
                )
            }
        )
        return json.encodeToString(payload)
    }

    fun parseFromJson(rawJson: String): Result<ParsedBackup> = runCatching {
        val payload = json.decodeFromString<StudyLogBackupPayload>(rawJson)
        require(payload.schemaVersion in 1..StudyLogBackupPayload.CURRENT_SCHEMA_VERSION) {
            "不支持的备份版本: v${payload.schemaVersion}"
        }
        require(payload.subjects.isNotEmpty()) {
            "备份文件中缺少科目数据"
        }

        val validSubjectIds = payload.subjects.map { it.id }.toHashSet()
        val subjects = payload.subjects.map {
            SubjectEntity(
                id = it.id,
                name = it.name.ifBlank { "未命名科目" },
                colorArgb = it.colorArgb,
                iconKey = it.iconKey.ifBlank { "book" },
                sortOrder = it.sortOrder,
                isArchived = it.isArchived,
                createdAtMillis = if (it.createdAtMillis > 0L) it.createdAtMillis else System.currentTimeMillis()
            )
        }

        val sessions = payload.sessions
            .filter { it.subjectId in validSubjectIds && it.durationSeconds > 0L }
            .map {
                StudySessionEntity(
                    id = it.id,
                    subjectId = it.subjectId,
                    startTimeMillis = it.startTimeMillis,
                    endTimeMillis = it.endTimeMillis.coerceAtLeast(it.startTimeMillis),
                    durationSeconds = it.durationSeconds,
                    dateEpochDay = it.dateEpochDay,
                    mode = runCatching { SessionMode.valueOf(it.mode) }.getOrDefault(SessionMode.MANUAL),
                    pomodoroCount = it.pomodoroCount.coerceAtLeast(0),
                    note = it.note,
                    createdAtMillis = if (it.createdAtMillis > 0L) it.createdAtMillis else System.currentTimeMillis()
                )
            }

        val prefs = payload.settings?.let { s ->
            UserPreferences(
                theme = ThemeConfig(
                    preset = runCatching { ThemePreset.valueOf(s.themePreset) }.getOrDefault(ThemePreset.LAVENDER_STAR),
                    appearanceMode = runCatching { AppearanceMode.valueOf(s.appearanceMode) }.getOrDefault(AppearanceMode.SYSTEM),
                    useCustomAccent = s.useCustomAccent,
                    customAccentArgb = s.customAccentArgb,
                    timerVisualStyle = runCatching { TimerVisualStyle.valueOf(s.timerVisualStyle) }.getOrDefault(TimerVisualStyle.RING),
                    cardCornerStyle = runCatching { CardCornerStyle.valueOf(s.cardCornerStyle) }.getOrDefault(CardCornerStyle.ROUNDED),
                    wallpaperType = runCatching { WallpaperType.valueOf(s.wallpaperType) }.getOrDefault(WallpaperType.LAVENDER_DREAM),
                    wallpaperDimAlpha = s.wallpaperDimAlpha.coerceIn(0f, 0.85f),
                    wallpaperBlurDp = s.wallpaperBlurDp.coerceIn(0f, 24f),
                    cardTransparency = s.cardTransparency.coerceIn(0.5f, 1f)
                ),
                dailyGoalMinutes = s.dailyGoalMinutes.coerceIn(10, 1440),
                pomodoro = PomodoroConfig(
                    focusMinutes = s.focusMinutes.coerceIn(1, 180),
                    shortBreakMinutes = s.shortBreakMinutes.coerceIn(1, 60),
                    longBreakMinutes = s.longBreakMinutes.coerceIn(1, 90),
                    cyclesBeforeLongBreak = s.cyclesBeforeLongBreak.coerceIn(2, 8),
                    autoStartBreak = s.autoStartBreak,
                    enableSound = s.enableSound,
                    enableVibration = s.enableVibration
                ),
                reminder = ReminderConfig(
                    enabled = s.reminderEnabled,
                    hour = s.reminderHour.coerceIn(0, 23),
                    minute = s.reminderMinute.coerceIn(0, 59),
                    skipIfGoalMet = s.reminderSkipIfGoalMet
                ),
                countdowns = s.countdowns.filter { it.title.isNotBlank() }
            )
        }

        ParsedBackup(subjects = subjects, sessions = sessions, preferences = prefs)
    }

    /**
     * Generates a UTF-8 with BOM CSV string so Excel/WPS on Windows displays Chinese characters cleanly.
     */
    fun exportToCsv(
        sessions: List<StudySessionWithSubject>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM
        sb.appendLine("日期,开始时间,结束时间,科目,专注时长(分钟),专注时长(秒),计时模式,番茄数,备注")

        val sorted = sessions.sortedByDescending { it.session.startTimeMillis }
        for (item in sorted) {
            val s = item.session
            val dateStr = LocalDate.ofEpochDay(s.dateEpochDay).format(dateFormatter)
            val startStr = Instant.ofEpochMilli(s.startTimeMillis).atZone(zoneId).format(timeFormatter)
            val endStr = Instant.ofEpochMilli(s.endTimeMillis).atZone(zoneId).format(timeFormatter)
            val minutes = String.format(Locale.US, "%.2f", s.durationSeconds / 60.0)
            val modeLabel = when (s.mode) {
                SessionMode.STOPWATCH -> "正计时"
                SessionMode.POMODORO -> "番茄钟"
                SessionMode.MANUAL -> "手动补录"
            }

            sb.append(csvEscape(dateStr)).append(',')
                .append(csvEscape(startStr)).append(',')
                .append(csvEscape(endStr)).append(',')
                .append(csvEscape(item.subject.name)).append(',')
                .append(minutes).append(',')
                .append(s.durationSeconds).append(',')
                .append(csvEscape(modeLabel)).append(',')
                .append(s.pomodoroCount).append(',')
                .append(csvEscape(s.note))
                .append("\r\n")
        }
        return sb.toString()
    }

    fun csvEscape(value: String): String {
        val needsQuoting = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuoting) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
    }
}
