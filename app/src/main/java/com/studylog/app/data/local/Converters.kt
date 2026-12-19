package com.studylog.app.data.local

import androidx.room.TypeConverter
import com.studylog.app.data.local.entity.SessionMode

class Converters {
    @TypeConverter
    fun fromSessionMode(mode: SessionMode): String = mode.name

    @TypeConverter
    fun toSessionMode(value: String): SessionMode =
        runCatching { SessionMode.valueOf(value) }.getOrDefault(SessionMode.STOPWATCH)
}
