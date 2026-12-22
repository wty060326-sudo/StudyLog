package com.studylog.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.studylog.app.domain.CountdownItem
import com.studylog.app.ui.theme.AppearanceMode
import com.studylog.app.ui.theme.CardCornerStyle
import com.studylog.app.ui.theme.ThemeConfig
import com.studylog.app.ui.theme.ThemePreset
import com.studylog.app.ui.theme.TimerVisualStyle
import com.studylog.app.ui.theme.WallpaperType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "studylog_prefs")

data class PomodoroConfig(
    val focusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val cyclesBeforeLongBreak: Int = 4,
    val autoStartBreak: Boolean = false,
    val enableSound: Boolean = true,
    val enableVibration: Boolean = true
)

data class ReminderConfig(
    val enabled: Boolean = false,
    val hour: Int = 20,
    val minute: Int = 0,
    val skipIfGoalMet: Boolean = true
)

@Serializable
data class ActiveTimerSnapshot(
    val mode: String = "STOPWATCH", // STOPWATCH | POMODORO
    val phase: String = "IDLE", // IDLE | FOCUS | SHORT_BREAK | LONG_BREAK
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val subjectId: Long = 1L,
    val sessionStartWallMillis: Long = 0L,
    val segmentStartElapsedRealtime: Long = 0L,
    val segmentStartWallMillis: Long = 0L,
    val accumulatedMillis: Long = 0L,
    val targetDurationMillis: Long = 0L,
    val completedPomodoroCycles: Int = 0,
    val waitingForBreakStart: Boolean = false
)

data class UserPreferences(
    val theme: ThemeConfig = ThemeConfig(),
    val dailyGoalMinutes: Int = 120,
    val pomodoro: PomodoroConfig = PomodoroConfig(),
    val reminder: ReminderConfig = ReminderConfig(),
    val selectedSubjectId: Long = -1L,
    val customStatsStartEpochDay: Long? = null,
    val countdowns: List<CountdownItem> = emptyList()
)

class UserPreferencesRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val APPEARANCE_MODE = stringPreferencesKey("appearance_mode")
        val USE_CUSTOM_ACCENT = booleanPreferencesKey("use_custom_accent")
        val CUSTOM_ACCENT_ARGB = longPreferencesKey("custom_accent_argb")
        val TIMER_VISUAL_STYLE = stringPreferencesKey("timer_visual_style")
        val CARD_CORNER_STYLE = stringPreferencesKey("card_corner_style")
        val WALLPAPER_TYPE = stringPreferencesKey("wallpaper_type")
        val CUSTOM_WALLPAPER_PATH = stringPreferencesKey("custom_wallpaper_path")
        val WALLPAPER_DIM_ALPHA = floatPreferencesKey("wallpaper_dim_alpha")
        val WALLPAPER_BLUR_DP = floatPreferencesKey("wallpaper_blur_dp")
        val CARD_TRANSPARENCY = floatPreferencesKey("card_transparency")
        val HAS_SEEDED_DEFAULTS = booleanPreferencesKey("has_seeded_defaults")

        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val SELECTED_SUBJECT_ID = longPreferencesKey("selected_subject_id")

        val POMO_FOCUS_MIN = intPreferencesKey("pomo_focus_min")
        val POMO_SHORT_BREAK_MIN = intPreferencesKey("pomo_short_break_min")
        val POMO_LONG_BREAK_MIN = intPreferencesKey("pomo_long_break_min")
        val POMO_CYCLES = intPreferencesKey("pomo_cycles")
        val POMO_AUTO_BREAK = booleanPreferencesKey("pomo_auto_break")
        val POMO_SOUND = booleanPreferencesKey("pomo_sound")
        val POMO_VIBRATION = booleanPreferencesKey("pomo_vibration")

        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val REMINDER_SKIP_IF_MET = booleanPreferencesKey("reminder_skip_if_met")

        val ACTIVE_TIMER_JSON = stringPreferencesKey("active_timer_json")
        val CUSTOM_STATS_START_EPOCH_DAY = longPreferencesKey("custom_stats_start_epoch_day")
        val COUNTDOWNS_JSON = stringPreferencesKey("countdowns_json")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            theme = ThemeConfig(
                preset = prefs[Keys.THEME_PRESET]?.let { runCatching { ThemePreset.valueOf(it) }.getOrNull() }
                    ?: ThemePreset.LAVENDER_STAR,
                appearanceMode = prefs[Keys.APPEARANCE_MODE]?.let { runCatching { AppearanceMode.valueOf(it) }.getOrNull() }
                    ?: AppearanceMode.SYSTEM,
                useCustomAccent = prefs[Keys.USE_CUSTOM_ACCENT] ?: false,
                customAccentArgb = prefs[Keys.CUSTOM_ACCENT_ARGB] ?: 0xFF7C4DFF,
                timerVisualStyle = prefs[Keys.TIMER_VISUAL_STYLE]?.let { runCatching { TimerVisualStyle.valueOf(it) }.getOrNull() }
                    ?: TimerVisualStyle.RING,
                cardCornerStyle = prefs[Keys.CARD_CORNER_STYLE]?.let { runCatching { CardCornerStyle.valueOf(it) }.getOrNull() }
                    ?: CardCornerStyle.ROUNDED,
                wallpaperType = prefs[Keys.WALLPAPER_TYPE]?.let { runCatching { WallpaperType.valueOf(it) }.getOrNull() }
                    ?: WallpaperType.LAVENDER_DREAM,
                customWallpaperPath = prefs[Keys.CUSTOM_WALLPAPER_PATH] ?: "",
                wallpaperDimAlpha = (prefs[Keys.WALLPAPER_DIM_ALPHA] ?: 0.22f).coerceIn(0f, 0.85f),
                wallpaperBlurDp = (prefs[Keys.WALLPAPER_BLUR_DP] ?: 0f).coerceIn(0f, 24f),
                cardTransparency = (prefs[Keys.CARD_TRANSPARENCY] ?: 0.82f).coerceIn(0.5f, 1f)
            ),
            dailyGoalMinutes = (prefs[Keys.DAILY_GOAL_MINUTES] ?: 120).coerceIn(10, 1440),
            pomodoro = PomodoroConfig(
                focusMinutes = (prefs[Keys.POMO_FOCUS_MIN] ?: 25).coerceIn(1, 180),
                shortBreakMinutes = (prefs[Keys.POMO_SHORT_BREAK_MIN] ?: 5).coerceIn(1, 60),
                longBreakMinutes = (prefs[Keys.POMO_LONG_BREAK_MIN] ?: 15).coerceIn(1, 90),
                cyclesBeforeLongBreak = (prefs[Keys.POMO_CYCLES] ?: 4).coerceIn(2, 8),
                autoStartBreak = prefs[Keys.POMO_AUTO_BREAK] ?: false,
                enableSound = prefs[Keys.POMO_SOUND] ?: true,
                enableVibration = prefs[Keys.POMO_VIBRATION] ?: true
            ),
            reminder = ReminderConfig(
                enabled = prefs[Keys.REMINDER_ENABLED] ?: false,
                hour = (prefs[Keys.REMINDER_HOUR] ?: 20).coerceIn(0, 23),
                minute = (prefs[Keys.REMINDER_MINUTE] ?: 0).coerceIn(0, 59),
                skipIfGoalMet = prefs[Keys.REMINDER_SKIP_IF_MET] ?: true
            ),
            selectedSubjectId = prefs[Keys.SELECTED_SUBJECT_ID] ?: -1L,
            customStatsStartEpochDay = prefs[Keys.CUSTOM_STATS_START_EPOCH_DAY],
            countdowns = prefs[Keys.COUNTDOWNS_JSON]?.let { raw ->
                runCatching { json.decodeFromString<List<CountdownItem>>(raw) }.getOrNull()
            } ?: emptyList()
        )
    }

    suspend fun getPreferencesOnce(): UserPreferences = preferencesFlow.first()

    suspend fun updateTheme(transform: (ThemeConfig) -> ThemeConfig) {
        context.dataStore.edit { prefs ->
            val current = ThemeConfig(
                preset = prefs[Keys.THEME_PRESET]?.let { runCatching { ThemePreset.valueOf(it) }.getOrNull() }
                    ?: ThemePreset.LAVENDER_STAR,
                appearanceMode = prefs[Keys.APPEARANCE_MODE]?.let { runCatching { AppearanceMode.valueOf(it) }.getOrNull() }
                    ?: AppearanceMode.SYSTEM,
                useCustomAccent = prefs[Keys.USE_CUSTOM_ACCENT] ?: false,
                customAccentArgb = prefs[Keys.CUSTOM_ACCENT_ARGB] ?: 0xFF7C4DFF,
                timerVisualStyle = prefs[Keys.TIMER_VISUAL_STYLE]?.let { runCatching { TimerVisualStyle.valueOf(it) }.getOrNull() }
                    ?: TimerVisualStyle.RING,
                cardCornerStyle = prefs[Keys.CARD_CORNER_STYLE]?.let { runCatching { CardCornerStyle.valueOf(it) }.getOrNull() }
                    ?: CardCornerStyle.ROUNDED,
                wallpaperType = prefs[Keys.WALLPAPER_TYPE]?.let { runCatching { WallpaperType.valueOf(it) }.getOrNull() }
                    ?: WallpaperType.LAVENDER_DREAM,
                customWallpaperPath = prefs[Keys.CUSTOM_WALLPAPER_PATH] ?: "",
                wallpaperDimAlpha = (prefs[Keys.WALLPAPER_DIM_ALPHA] ?: 0.22f).coerceIn(0f, 0.85f),
                wallpaperBlurDp = (prefs[Keys.WALLPAPER_BLUR_DP] ?: 0f).coerceIn(0f, 24f),
                cardTransparency = (prefs[Keys.CARD_TRANSPARENCY] ?: 0.82f).coerceIn(0.5f, 1f)
            )
            val updated = transform(current)
            prefs[Keys.THEME_PRESET] = updated.preset.name
            prefs[Keys.APPEARANCE_MODE] = updated.appearanceMode.name
            prefs[Keys.USE_CUSTOM_ACCENT] = updated.useCustomAccent
            prefs[Keys.CUSTOM_ACCENT_ARGB] = updated.customAccentArgb
            prefs[Keys.TIMER_VISUAL_STYLE] = updated.timerVisualStyle.name
            prefs[Keys.CARD_CORNER_STYLE] = updated.cardCornerStyle.name
            prefs[Keys.WALLPAPER_TYPE] = updated.wallpaperType.name
            prefs[Keys.CUSTOM_WALLPAPER_PATH] = updated.customWallpaperPath
            prefs[Keys.WALLPAPER_DIM_ALPHA] = updated.wallpaperDimAlpha
            prefs[Keys.WALLPAPER_BLUR_DP] = updated.wallpaperBlurDp
            prefs[Keys.CARD_TRANSPARENCY] = updated.cardTransparency
        }
    }

    suspend fun hasSeededDefaults(): Boolean =
        context.dataStore.data.first()[Keys.HAS_SEEDED_DEFAULTS] ?: false

    suspend fun markDefaultsSeeded() {
        context.dataStore.edit { it[Keys.HAS_SEEDED_DEFAULTS] = true }
    }

    suspend fun setDailyGoalMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.DAILY_GOAL_MINUTES] = minutes.coerceIn(10, 1440) }
    }

    suspend fun setSelectedSubjectId(subjectId: Long) {
        context.dataStore.edit { it[Keys.SELECTED_SUBJECT_ID] = subjectId }
    }

    suspend fun setCustomStatsStartEpochDay(epochDay: Long) {
        context.dataStore.edit { it[Keys.CUSTOM_STATS_START_EPOCH_DAY] = epochDay }
    }

    suspend fun saveCountdowns(items: List<CountdownItem>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.COUNTDOWNS_JSON] = json.encodeToString(items)
        }
    }

    suspend fun upsertCountdown(item: CountdownItem) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.COUNTDOWNS_JSON]?.let { raw ->
                runCatching { json.decodeFromString<List<CountdownItem>>(raw) }.getOrNull()
            } ?: emptyList()
            val clean = item.copy(title = item.title.trim())
            val idx = current.indexOfFirst { it.id == clean.id }
            val updated = if (idx >= 0) {
                current.toMutableList().apply { set(idx, clean) }
            } else {
                current + clean
            }
            prefs[Keys.COUNTDOWNS_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun deleteCountdown(id: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.COUNTDOWNS_JSON]?.let { raw ->
                runCatching { json.decodeFromString<List<CountdownItem>>(raw) }.getOrNull()
            } ?: emptyList()
            val updated = current.filterNot { it.id == id }
            prefs[Keys.COUNTDOWNS_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun updatePomodoro(config: PomodoroConfig) {
        context.dataStore.edit { prefs ->
            prefs[Keys.POMO_FOCUS_MIN] = config.focusMinutes.coerceIn(1, 180)
            prefs[Keys.POMO_SHORT_BREAK_MIN] = config.shortBreakMinutes.coerceIn(1, 60)
            prefs[Keys.POMO_LONG_BREAK_MIN] = config.longBreakMinutes.coerceIn(1, 90)
            prefs[Keys.POMO_CYCLES] = config.cyclesBeforeLongBreak.coerceIn(2, 8)
            prefs[Keys.POMO_AUTO_BREAK] = config.autoStartBreak
            prefs[Keys.POMO_SOUND] = config.enableSound
            prefs[Keys.POMO_VIBRATION] = config.enableVibration
        }
    }

    suspend fun updateReminder(config: ReminderConfig) {
        context.dataStore.edit { prefs ->
            prefs[Keys.REMINDER_ENABLED] = config.enabled
            prefs[Keys.REMINDER_HOUR] = config.hour.coerceIn(0, 23)
            prefs[Keys.REMINDER_MINUTE] = config.minute.coerceIn(0, 59)
            prefs[Keys.REMINDER_SKIP_IF_MET] = config.skipIfGoalMet
        }
    }

    suspend fun saveActiveTimerSnapshot(snapshot: ActiveTimerSnapshot?) {
        context.dataStore.edit { prefs ->
            if (snapshot == null) {
                prefs.remove(Keys.ACTIVE_TIMER_JSON)
            } else {
                prefs[Keys.ACTIVE_TIMER_JSON] = json.encodeToString(snapshot)
            }
        }
    }

    suspend fun loadActiveTimerSnapshot(): ActiveTimerSnapshot? {
        val raw = context.dataStore.data.first()[Keys.ACTIVE_TIMER_JSON] ?: return null
        return runCatching { json.decodeFromString<ActiveTimerSnapshot>(raw) }.getOrNull()
    }
}
