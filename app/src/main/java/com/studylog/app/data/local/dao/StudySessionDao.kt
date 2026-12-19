package com.studylog.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.studylog.app.data.local.entity.DailyDurationTuple
import com.studylog.app.data.local.entity.StudySessionEntity
import com.studylog.app.data.local.entity.StudySessionWithSubject
import com.studylog.app.data.local.entity.SubjectDurationTuple
import kotlinx.coroutines.flow.Flow

@Dao
interface StudySessionDao {

    @Transaction
    @Query("SELECT * FROM study_sessions WHERE dateEpochDay = :epochDay ORDER BY startTimeMillis DESC")
    fun observeSessionsForDay(epochDay: Long): Flow<List<StudySessionWithSubject>>

    @Transaction
    @Query("SELECT * FROM study_sessions WHERE dateEpochDay BETWEEN :startDay AND :endDay ORDER BY startTimeMillis DESC")
    fun observeSessionsBetween(startDay: Long, endDay: Long): Flow<List<StudySessionWithSubject>>

    @Query("SELECT COALESCE(SUM(durationSeconds), 0) FROM study_sessions WHERE dateEpochDay = :epochDay")
    fun observeTotalSecondsForDay(epochDay: Long): Flow<Long>

    @Query("SELECT COALESCE(SUM(durationSeconds), 0) FROM study_sessions WHERE dateEpochDay = :epochDay")
    suspend fun getTotalSecondsForDayOnce(epochDay: Long): Long

    @Query(
        """
        SELECT subjectId, COALESCE(SUM(durationSeconds), 0) AS totalSeconds, COUNT(*) AS sessionCount
        FROM study_sessions
        WHERE dateEpochDay = :epochDay
        GROUP BY subjectId
        """
    )
    fun observeSubjectDurationsForDay(epochDay: Long): Flow<List<SubjectDurationTuple>>

    @Query("SELECT COUNT(*) FROM study_sessions WHERE subjectId = :subjectId")
    suspend fun countBySubjectId(subjectId: Long): Int

    @Query("DELETE FROM study_sessions WHERE subjectId = :subjectId")
    suspend fun deleteBySubjectId(subjectId: Long)

    @Query(
        """
        SELECT dateEpochDay, COALESCE(SUM(durationSeconds), 0) AS totalSeconds
        FROM study_sessions
        WHERE dateEpochDay BETWEEN :startDay AND :endDay
        GROUP BY dateEpochDay
        ORDER BY dateEpochDay ASC
        """
    )
    fun observeDailyDurationsBetween(startDay: Long, endDay: Long): Flow<List<DailyDurationTuple>>

    @Query(
        """
        SELECT dateEpochDay, COALESCE(SUM(durationSeconds), 0) AS totalSeconds
        FROM study_sessions
        GROUP BY dateEpochDay
        ORDER BY dateEpochDay ASC
        """
    )
    fun observeAllDailyDurations(): Flow<List<DailyDurationTuple>>

    @Query(
        """
        SELECT dateEpochDay, COALESCE(SUM(durationSeconds), 0) AS totalSeconds
        FROM study_sessions
        GROUP BY dateEpochDay
        ORDER BY dateEpochDay ASC
        """
    )
    suspend fun getAllDailyDurationsOnce(): List<DailyDurationTuple>

    @Transaction
    @Query("SELECT * FROM study_sessions ORDER BY startTimeMillis DESC")
    suspend fun getAllSessionsWithSubjectOnce(): List<StudySessionWithSubject>

    @Query("SELECT * FROM study_sessions ORDER BY startTimeMillis ASC")
    suspend fun getAllSessionsOnce(): List<StudySessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: StudySessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(sessions: List<StudySessionEntity>): List<Long>

    @Update
    suspend fun update(session: StudySessionEntity)

    @Delete
    suspend fun delete(session: StudySessionEntity)

    @Query("DELETE FROM study_sessions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM study_sessions")
    suspend fun deleteAll()
}
