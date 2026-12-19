package com.studylog.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "subjects")
data class SubjectEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val colorArgb: Long,
    val iconKey: String,
    val sortOrder: Int = 0,
    val isArchived: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

object SubjectIconKeys {
    const val BOOK = "book"
    const val MATH = "math"
    const val CODE = "code"
    const val LANGUAGE = "language"
    const val SCIENCE = "science"
    const val WRITING = "writing"
    const val EXAM = "exam"
    const val ART = "art"
    const val MUSIC = "music"
    const val HEADPHONES = "headphones"
    const val LAW = "law"
    const val GENERAL = "general"

    val all: List<String> = listOf(
        BOOK, MATH, CODE, LANGUAGE, SCIENCE, WRITING,
        EXAM, ART, MUSIC, HEADPHONES, LAW, GENERAL
    )
}

object SubjectColorPalette {
    val presets: List<Long> = listOf(
        0xFF3B82F6, // Ocean Blue
        0xFF10B981, // Emerald
        0xFFF59E0B, // Amber
        0xFFEF4444, // Coral Red
        0xFF8B5CF6, // Violet
        0xFFEC4899, // Rose
        0xFF06B6D4, // Cyan
        0xFF84CC16, // Lime
        0xFFF97316, // Tangerine
        0xFF6366F1, // Indigo
        0xFF14B8A6, // Teal
        0xFFD946EF, // Fuchsia
        0xFF64748B, // Slate
        0xFFB45309, // Terracotta
        0xFF0F766E, // Deep Pine
        0xFFBE123C  // Crimson
    )
}
