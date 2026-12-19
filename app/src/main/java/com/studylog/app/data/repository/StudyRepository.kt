package com.studylog.app.data.repository

import androidx.room.withTransaction
import com.studylog.app.data.local.StudyDatabase
import com.studylog.app.data.local.entity.DailyDurationTuple
import com.studylog.app.data.local.entity.SessionMode
import com.studylog.app.data.local.entity.StudySessionEntity
import com.studylog.app.data.local.entity.StudySessionWithSubject
import com.studylog.app.data.local.entity.SubjectDurationTuple
import com.studylog.app.data.local.entity.SubjectEntity
import com.studylog.app.data.local.entity.SubjectIconKeys
import com.studylog.app.domain.SessionSplitter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.ZoneId

class StudyRepository(
    private val database: StudyDatabase,
    private val onDataMutated: suspend () -> Unit = {}
) {
    private val subjectDao = database.subjectDao()
    private val sessionDao = database.studySessionDao()
    private val seedMutex = Mutex()

    suspend fun ensureDefaultSubjects() {
        seedMutex.withLock {
            if (subjectDao.countAll() == 0) {
                val defaults = listOf(
                    SubjectEntity(name = "专业核心", colorArgb = 0xFF7C4DFF, iconKey = "banner_anime_night", sortOrder = 0),
                    SubjectEntity(name = "英语", colorArgb = 0xFF10B981, iconKey = "banner_art_monet", sortOrder = 1),
                    SubjectEntity(name = "数学", colorArgb = 0xFF3B82F6, iconKey = "banner_art_starry", sortOrder = 2),
                    SubjectEntity(name = "编程开发", colorArgb = 0xFF06B6D4, iconKey = "banner_nature_lake", sortOrder = 3),
                    SubjectEntity(name = "阅读思考", colorArgb = 0xFFF59E0B, iconKey = "banner_art_sunrise", sortOrder = 4)
                )
                subjectDao.insertAll(defaults)
            }
        }
    }

    fun observeActiveSubjects(): Flow<List<SubjectEntity>> = subjectDao.observeActiveSubjects()

    fun observeAllSubjects(): Flow<List<SubjectEntity>> = subjectDao.observeAllSubjects()

    suspend fun getAllSubjectsOnce(): List<SubjectEntity> = subjectDao.getAllSubjectsOnce()

    suspend fun getSubjectById(id: Long): SubjectEntity? = subjectDao.getById(id)

    suspend fun addSubject(name: String, colorArgb: Long, iconKey: String): Long {
        val nextOrder = subjectDao.maxSortOrder() + 1
        val id = subjectDao.insert(
            SubjectEntity(
                name = name.trim(),
                colorArgb = colorArgb,
                iconKey = iconKey,
                sortOrder = nextOrder
            )
        )
        onDataMutated()
        return id
    }

    suspend fun updateSubject(subject: SubjectEntity) {
        subjectDao.update(subject.copy(name = subject.name.trim()))
        onDataMutated()
    }

    suspend fun setSubjectArchived(subjectId: Long, archived: Boolean) {
        subjectDao.setArchived(subjectId, archived)
        onDataMutated()
    }

    suspend fun countSessionsForSubject(subjectId: Long): Int =
        sessionDao.countBySubjectId(subjectId)

    suspend fun deleteSubjectAndSessions(subjectId: Long) {
        database.withTransaction {
            sessionDao.deleteBySubjectId(subjectId)
            subjectDao.deleteById(subjectId)
        }
        onDataMutated()
    }

    fun observeSubjectDurationsForDate(date: LocalDate): Flow<List<SubjectDurationTuple>> =
        sessionDao.observeSubjectDurationsForDay(date.toEpochDay())

    fun observeSessionsForDate(date: LocalDate): Flow<List<StudySessionWithSubject>> =
        sessionDao.observeSessionsForDay(date.toEpochDay())

    fun observeSessionsBetween(startDate: LocalDate, endDate: LocalDate): Flow<List<StudySessionWithSubject>> =
        sessionDao.observeSessionsBetween(startDate.toEpochDay(), endDate.toEpochDay())

    fun observeTotalSecondsForDate(date: LocalDate): Flow<Long> =
        sessionDao.observeTotalSecondsForDay(date.toEpochDay())

    suspend fun getTotalSecondsForDateOnce(date: LocalDate): Long =
        sessionDao.getTotalSecondsForDayOnce(date.toEpochDay())

    fun observeDailyDurationsBetween(startDate: LocalDate, endDate: LocalDate): Flow<List<DailyDurationTuple>> =
        sessionDao.observeDailyDurationsBetween(startDate.toEpochDay(), endDate.toEpochDay())

    fun observeAllDailyDurations(): Flow<List<DailyDurationTuple>> =
        sessionDao.observeAllDailyDurations()

    suspend fun getAllDailyDurationsOnce(): List<DailyDurationTuple> =
        sessionDao.getAllDailyDurationsOnce()

    suspend fun getAllSessionsWithSubjectOnce(): List<StudySessionWithSubject> =
        sessionDao.getAllSessionsWithSubjectOnce()

    suspend fun getAllSessionsOnce(): List<StudySessionEntity> =
        sessionDao.getAllSessionsOnce()

    suspend fun recordSession(
        subjectId: Long,
        startTimeMillis: Long,
        endTimeMillis: Long,
        durationSeconds: Long,
        mode: SessionMode,
        pomodoroCount: Int = 0,
        note: String = "",
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<Long> {
        val segments = SessionSplitter.splitByMidnight(
            subjectId = subjectId,
            startTimeMillis = startTimeMillis,
            endTimeMillis = endTimeMillis,
            durationSeconds = durationSeconds,
            mode = mode,
            pomodoroCount = pomodoroCount,
            note = note,
            zoneId = zoneId
        )
        if (segments.isEmpty()) return emptyList()
        val ids = sessionDao.insertAll(segments)
        onDataMutated()
        return ids
    }

    suspend fun insertRawSession(session: StudySessionEntity): Long {
        val id = sessionDao.insert(session)
        onDataMutated()
        return id
    }

    suspend fun updateSession(session: StudySessionEntity) {
        sessionDao.update(session)
        onDataMutated()
    }

    suspend fun deleteSession(session: StudySessionEntity) {
        sessionDao.delete(session)
        onDataMutated()
    }

    suspend fun replaceAllData(
        subjects: List<SubjectEntity>,
        sessions: List<StudySessionEntity>
    ) {
        database.withTransaction {
            sessionDao.deleteAll()
            subjectDao.deleteAll()
            subjectDao.insertAll(subjects)
            sessionDao.insertAll(sessions)
        }
        onDataMutated()
    }

    suspend fun mergeData(
        incomingSubjects: List<SubjectEntity>,
        incomingSessions: List<StudySessionEntity>
    ): Pair<Int, Int> {
        var addedSubjects = 0
        var addedSessions = 0

        database.withTransaction {
            val existingSubjects = subjectDao.getAllSubjectsOnce()
            val subjectNameMap = existingSubjects.associateBy { it.name.lowercase() }.toMutableMap()
            val oldIdToNewId = mutableMapOf<Long, Long>()
            var nextSort = (existingSubjects.maxOfOrNull { it.sortOrder } ?: -1) + 1

            for (incoming in incomingSubjects) {
                val match = subjectNameMap[incoming.name.lowercase()]
                if (match != null) {
                    oldIdToNewId[incoming.id] = match.id
                } else {
                    val insertedId = subjectDao.insert(
                        incoming.copy(id = 0L, sortOrder = nextSort++)
                    )
                    oldIdToNewId[incoming.id] = insertedId
                    subjectNameMap[incoming.name.lowercase()] = incoming.copy(id = insertedId)
                    addedSubjects++
                }
            }

            val existingKeys = sessionDao.getAllSessionsOnce().map {
                Triple(it.startTimeMillis, it.durationSeconds, it.subjectId)
            }.toHashSet()

            val toInsert = mutableListOf<StudySessionEntity>()
            for (s in incomingSessions) {
                val mappedSubjectId = oldIdToNewId[s.subjectId] ?: continue
                val key = Triple(s.startTimeMillis, s.durationSeconds, mappedSubjectId)
                if (key !in existingKeys) {
                    existingKeys.add(key)
                    toInsert += s.copy(id = 0L, subjectId = mappedSubjectId)
                    addedSessions++
                }
            }
            if (toInsert.isNotEmpty()) {
                sessionDao.insertAll(toInsert)
            }
        }
        onDataMutated()
        return addedSubjects to addedSessions
    }
}
