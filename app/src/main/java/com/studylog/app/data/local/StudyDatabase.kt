package com.studylog.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.studylog.app.data.local.dao.StudySessionDao
import com.studylog.app.data.local.dao.SubjectDao
import com.studylog.app.data.local.entity.StudySessionEntity
import com.studylog.app.data.local.entity.SubjectEntity

@Database(
    entities = [
        SubjectEntity::class,
        StudySessionEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class StudyDatabase : RoomDatabase() {
    abstract fun subjectDao(): SubjectDao
    abstract fun studySessionDao(): StudySessionDao

    companion object {
        private const val DATABASE_NAME = "studylog.db"

        fun create(context: Context): StudyDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                StudyDatabase::class.java,
                DATABASE_NAME
            ).build()
        }
    }
}
