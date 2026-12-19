package com.studylog.app.service

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.studylog.app.data.local.entity.SessionMode
import com.studylog.app.data.preferences.ActiveTimerSnapshot
import com.studylog.app.data.preferences.PomodoroConfig
import com.studylog.app.data.preferences.UserPreferencesRepository
import com.studylog.app.data.repository.StudyRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class TimerMode(val label: String) {
    STOPWATCH("正计时"),
    POMODORO("番茄钟")
}

enum class TimerPhase(val label: String) {
    IDLE("准备就绪"),
    FOCUS("专注中"),
    SHORT_BREAK("短休息"),
    LONG_BREAK("长休息")
}

data class TimerState(
    val mode: TimerMode = TimerMode.STOPWATCH,
    val phase: TimerPhase = TimerPhase.IDLE,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val waitingForBreakStart: Boolean = false,
    val subjectId: Long = 1L,
    val subjectName: String = "学习",
    val elapsedMillis: Long = 0L,
    val targetDurationMillis: Long = 25 * 60 * 1000L,
    val completedPomodoroCycles: Int = 0,
    val sessionStartWallMillis: Long = 0L,
    val chronometerBaseElapsedRealtime: Long = 0L
) {
    val isActive: Boolean get() = isRunning || isPaused || waitingForBreakStart

    val displaySeconds: Long
        get() = when {
            mode == TimerMode.STOPWATCH -> (elapsedMillis / 1000L).coerceAtLeast(0L)
            phase == TimerPhase.IDLE -> (targetDurationMillis / 1000L).coerceAtLeast(0L)
            else -> ((targetDurationMillis - elapsedMillis + 999L) / 1000L).coerceAtLeast(0L)
        }

    val progress: Float
        get() = when {
            mode == TimerMode.STOPWATCH -> ((elapsedMillis / 1000L) % 3600L) / 3600f
            targetDurationMillis <= 0L -> 0f
            phase == TimerPhase.IDLE -> 0f
            else -> (elapsedMillis.toFloat() / targetDurationMillis.toFloat()).coerceIn(0f, 1f)
        }
}

sealed interface TimerEvent {
    data class SessionSaved(val durationSeconds: Long, val subjectName: String, val mode: SessionMode) : TimerEvent
    data class PomodoroPhaseCompleted(val finishedPhase: TimerPhase, val nextPhase: TimerPhase) : TimerEvent
    data class Message(val text: String) : TimerEvent
}

class TimerController(
    private val context: Context,
    private val repository: StudyRepository,
    private val preferencesRepository: UserPreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(TimerState())
    val state: StateFlow<TimerState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<TimerEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<TimerEvent> = _events.asSharedFlow()

    private var pomodoroConfig: PomodoroConfig = PomodoroConfig()
    private var accumulatedMillis: Long = 0L
    private var segmentStartElapsedRealtime: Long = 0L
    private var segmentStartWallMillis: Long = 0L
    private var tickerJob: Job? = null

    init {
        scope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                pomodoroConfig = prefs.pomodoro
                val cur = _state.value
                if (!cur.isActive && cur.mode == TimerMode.POMODORO) {
                    _state.update {
                        it.copy(targetDurationMillis = prefs.pomodoro.focusMinutes * 60_000L)
                    }
                }
            }
        }
        scope.launch {
            restoreSnapshotIfPresent()
        }
    }

    private suspend fun restoreSnapshotIfPresent() {
        val snap = preferencesRepository.loadActiveTimerSnapshot() ?: return
        val mode = runCatching { TimerMode.valueOf(snap.mode) }.getOrDefault(TimerMode.STOPWATCH)
        val phase = runCatching { TimerPhase.valueOf(snap.phase) }.getOrDefault(TimerPhase.IDLE)
        if (phase == TimerPhase.IDLE && !snap.waitingForBreakStart) return

        val subject = repository.getSubjectById(snap.subjectId)
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()

        // If device rebooted, elapsedRealtime resets; fall back to wall-clock delta safely
        val segmentDelta = if (snap.isRunning) {
            if (nowElapsed >= snap.segmentStartElapsedRealtime && snap.segmentStartElapsedRealtime > 0L) {
                nowElapsed - snap.segmentStartElapsedRealtime
            } else {
                (nowWall - snap.segmentStartWallMillis).coerceAtLeast(0L)
            }
        } else {
            0L
        }

        accumulatedMillis = snap.accumulatedMillis
        segmentStartElapsedRealtime = nowElapsed - segmentDelta
        segmentStartWallMillis = nowWall - segmentDelta
        val totalElapsed = accumulatedMillis + segmentDelta

        val baseForChronometer = computeChronometerBase(
            mode = mode,
            nowElapsed = nowElapsed,
            totalElapsed = totalElapsed,
            targetMillis = snap.targetDurationMillis
        )

        _state.value = TimerState(
            mode = mode,
            phase = phase,
            isRunning = snap.isRunning,
            isPaused = snap.isPaused,
            waitingForBreakStart = snap.waitingForBreakStart,
            subjectId = snap.subjectId,
            subjectName = subject?.name ?: "学习",
            elapsedMillis = totalElapsed,
            targetDurationMillis = snap.targetDurationMillis,
            completedPomodoroCycles = snap.completedPomodoroCycles,
            sessionStartWallMillis = snap.sessionStartWallMillis,
            chronometerBaseElapsedRealtime = baseForChronometer
        )

        if (snap.isRunning) {
            if (mode == TimerMode.POMODORO && totalElapsed >= snap.targetDurationMillis) {
                handlePomodoroTargetReached()
            } else {
                startTicker()
                notifyServiceUpdate()
            }
        } else if (snap.isPaused || snap.waitingForBreakStart) {
            notifyServiceUpdate()
        }
    }

    fun selectMode(mode: TimerMode) {
        if (_state.value.isActive) return
        _state.update {
            it.copy(
                mode = mode,
                phase = TimerPhase.IDLE,
                elapsedMillis = 0L,
                targetDurationMillis = if (mode == TimerMode.POMODORO) {
                    pomodoroConfig.focusMinutes * 60_000L
                } else {
                    0L
                }
            )
        }
    }

    fun selectSubject(subjectId: Long, subjectName: String) {
        _state.update { it.copy(subjectId = subjectId, subjectName = subjectName) }
        if (_state.value.isActive) {
            persistSnapshot()
            notifyServiceUpdate()
        }
    }

    fun launchWithSubject(subjectId: Long, subjectName: String, mode: TimerMode, autoStart: Boolean = true) {
        val current = _state.value
        if (current.isActive) {
            // If already active on another session, don't clobber it silently
            return
        }
        selectMode(mode)
        selectSubject(subjectId, subjectName)
        if (autoStart) {
            start(subjectId, subjectName)
        }
    }

    fun discardIfSubjectMatches(subjectId: Long) {
        if (_state.value.isActive && _state.value.subjectId == subjectId) {
            resetToIdle()
        }
    }

    fun start(subjectId: Long = _state.value.subjectId, subjectName: String = _state.value.subjectName) {
        val current = _state.value
        if (current.isRunning) return

        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()

        if (current.waitingForBreakStart) {
            startPendingBreak()
            return
        }

        if (current.isPaused) {
            resume()
            return
        }

        accumulatedMillis = 0L
        segmentStartElapsedRealtime = nowElapsed
        segmentStartWallMillis = nowWall

        val targetMillis = if (current.mode == TimerMode.POMODORO) {
            pomodoroConfig.focusMinutes * 60_000L
        } else {
            0L
        }

        val chronoBase = computeChronometerBase(current.mode, nowElapsed, 0L, targetMillis)

        _state.update {
            it.copy(
                phase = TimerPhase.FOCUS,
                isRunning = true,
                isPaused = false,
                waitingForBreakStart = false,
                subjectId = subjectId,
                subjectName = subjectName,
                elapsedMillis = 0L,
                targetDurationMillis = targetMillis,
                sessionStartWallMillis = nowWall,
                chronometerBaseElapsedRealtime = chronoBase
            )
        }

        persistSnapshot()
        startTicker()
        startOrUpdateService()
    }

    fun pause() {
        val current = _state.value
        if (!current.isRunning) return

        val nowElapsed = SystemClock.elapsedRealtime()
        val delta = (nowElapsed - segmentStartElapsedRealtime).coerceAtLeast(0L)
        accumulatedMillis += delta

        tickerJob?.cancel()
        tickerJob = null

        _state.update {
            it.copy(
                isRunning = false,
                isPaused = true,
                elapsedMillis = accumulatedMillis
            )
        }
        persistSnapshot()
        notifyServiceUpdate()
    }

    fun resume() {
        val current = _state.value
        if (!current.isPaused) return

        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        segmentStartElapsedRealtime = nowElapsed
        segmentStartWallMillis = nowWall

        val chronoBase = computeChronometerBase(
            current.mode,
            nowElapsed,
            accumulatedMillis,
            current.targetDurationMillis
        )

        _state.update {
            it.copy(
                isRunning = true,
                isPaused = false,
                chronometerBaseElapsedRealtime = chronoBase
            )
        }
        persistSnapshot()
        startTicker()
        startOrUpdateService()
    }

    fun togglePauseResume() {
        val current = _state.value
        when {
            current.isRunning -> pause()
            current.isPaused -> resume()
            current.waitingForBreakStart -> startPendingBreak()
        }
    }

    fun startPendingBreak() {
        val current = _state.value
        if (!current.waitingForBreakStart) return

        val isLongBreak = current.completedPomodoroCycles > 0 &&
            current.completedPomodoroCycles % pomodoroConfig.cyclesBeforeLongBreak == 0
        val breakPhase = if (isLongBreak) TimerPhase.LONG_BREAK else TimerPhase.SHORT_BREAK
        val breakMillis = (if (isLongBreak) pomodoroConfig.longBreakMinutes else pomodoroConfig.shortBreakMinutes) * 60_000L

        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        accumulatedMillis = 0L
        segmentStartElapsedRealtime = nowElapsed
        segmentStartWallMillis = nowWall

        val chronoBase = computeChronometerBase(TimerMode.POMODORO, nowElapsed, 0L, breakMillis)

        _state.update {
            it.copy(
                phase = breakPhase,
                isRunning = true,
                isPaused = false,
                waitingForBreakStart = false,
                elapsedMillis = 0L,
                targetDurationMillis = breakMillis,
                sessionStartWallMillis = nowWall,
                chronometerBaseElapsedRealtime = chronoBase
            )
        }
        persistSnapshot()
        startTicker()
        startOrUpdateService()
    }

    fun skipBreak() {
        val current = _state.value
        if (current.phase == TimerPhase.SHORT_BREAK || current.phase == TimerPhase.LONG_BREAK || current.waitingForBreakStart) {
            resetToIdle()
        }
    }

    fun finishAndSave(note: String = "") {
        val current = _state.value
        if (!current.isActive) return

        // If currently in break phase or waiting for break, focus was already saved!
        if (current.phase == TimerPhase.SHORT_BREAK || current.phase == TimerPhase.LONG_BREAK || current.waitingForBreakStart) {
            resetToIdle()
            return
        }

        val nowElapsed = SystemClock.elapsedRealtime()
        val totalMillis = if (current.isRunning) {
            accumulatedMillis + (nowElapsed - segmentStartElapsedRealtime).coerceAtLeast(0L)
        } else {
            accumulatedMillis
        }
        val durationSeconds = (totalMillis / 1000L).coerceAtLeast(0L)
        val startWall = if (current.sessionStartWallMillis > 0L) current.sessionStartWallMillis else (System.currentTimeMillis() - totalMillis)
        val endWall = System.currentTimeMillis()
        val mode = if (current.mode == TimerMode.POMODORO) SessionMode.POMODORO else SessionMode.STOPWATCH

        resetToIdle()

        if (durationSeconds < 10L) {
            _events.tryEmit(TimerEvent.Message("专注不足 10 秒，未计入学习记录"))
            return
        }

        scope.launch {
            repository.recordSession(
                subjectId = current.subjectId,
                startTimeMillis = startWall,
                endTimeMillis = endWall,
                durationSeconds = durationSeconds,
                mode = mode,
                pomodoroCount = if (mode == SessionMode.POMODORO && durationSeconds >= pomodoroConfig.focusMinutes * 60L) 1 else 0,
                note = note
            )
            _events.tryEmit(TimerEvent.SessionSaved(durationSeconds, current.subjectName, mode))
        }
    }

    fun discard() {
        resetToIdle()
        _events.tryEmit(TimerEvent.Message("已放弃本次计时"))
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                val cur = _state.value
                if (!cur.isRunning) break

                val nowElapsed = SystemClock.elapsedRealtime()
                val totalMillis = accumulatedMillis + (nowElapsed - segmentStartElapsedRealtime).coerceAtLeast(0L)

                if (cur.mode == TimerMode.POMODORO && totalMillis >= cur.targetDurationMillis) {
                    _state.update { it.copy(elapsedMillis = cur.targetDurationMillis) }
                    handlePomodoroTargetReached()
                    break
                } else {
                    _state.update { it.copy(elapsedMillis = totalMillis) }
                }
                delay(250L)
            }
        }
    }

    private fun handlePomodoroTargetReached() {
        val current = _state.value
        tickerJob?.cancel()
        tickerJob = null

        val finishedPhase = current.phase
        if (finishedPhase == TimerPhase.FOCUS) {
            val savedSeconds = (current.targetDurationMillis / 1000L).coerceAtLeast(1L)
            val startWall = if (current.sessionStartWallMillis > 0L) {
                current.sessionStartWallMillis
            } else {
                System.currentTimeMillis() - current.targetDurationMillis
            }
            val endWall = System.currentTimeMillis()
            val newCycles = current.completedPomodoroCycles + 1
            val nextBreak = if (newCycles % pomodoroConfig.cyclesBeforeLongBreak == 0) {
                TimerPhase.LONG_BREAK
            } else {
                TimerPhase.SHORT_BREAK
            }

            scope.launch {
                repository.recordSession(
                    subjectId = current.subjectId,
                    startTimeMillis = startWall,
                    endTimeMillis = endWall,
                    durationSeconds = savedSeconds,
                    mode = SessionMode.POMODORO,
                    pomodoroCount = 1,
                    note = ""
                )
                _events.tryEmit(TimerEvent.SessionSaved(savedSeconds, current.subjectName, SessionMode.POMODORO))
            }

            _events.tryEmit(TimerEvent.PomodoroPhaseCompleted(TimerPhase.FOCUS, nextBreak))
            notifyPhaseAlert(finishedPhase = TimerPhase.FOCUS, nextPhase = nextBreak)

            accumulatedMillis = 0L
            val nextBreakMillis = (if (nextBreak == TimerPhase.LONG_BREAK) {
                pomodoroConfig.longBreakMinutes
            } else {
                pomodoroConfig.shortBreakMinutes
            }) * 60_000L

            _state.update {
                it.copy(
                    phase = nextBreak,
                    isRunning = false,
                    isPaused = false,
                    waitingForBreakStart = true,
                    elapsedMillis = 0L,
                    targetDurationMillis = nextBreakMillis,
                    completedPomodoroCycles = newCycles
                )
            }
            persistSnapshot()

            if (pomodoroConfig.autoStartBreak) {
                startPendingBreak()
            } else {
                notifyServiceUpdate()
            }
        } else {
            // Break finished -> back to ready for next Focus
            _events.tryEmit(TimerEvent.PomodoroPhaseCompleted(finishedPhase, TimerPhase.FOCUS))
            notifyPhaseAlert(finishedPhase = finishedPhase, nextPhase = TimerPhase.FOCUS)
            resetToIdle(keepCycles = true)
        }
    }

    private fun resetToIdle(keepCycles: Boolean = false) {
        tickerJob?.cancel()
        tickerJob = null
        accumulatedMillis = 0L
        segmentStartElapsedRealtime = 0L
        segmentStartWallMillis = 0L

        val mode = _state.value.mode
        val cycles = if (keepCycles) _state.value.completedPomodoroCycles else 0

        _state.update {
            it.copy(
                phase = TimerPhase.IDLE,
                isRunning = false,
                isPaused = false,
                waitingForBreakStart = false,
                elapsedMillis = 0L,
                targetDurationMillis = if (mode == TimerMode.POMODORO) {
                    pomodoroConfig.focusMinutes * 60_000L
                } else {
                    0L
                },
                completedPomodoroCycles = cycles,
                sessionStartWallMillis = 0L
            )
        }

        scope.launch { preferencesRepository.saveActiveTimerSnapshot(null) }
        stopService()
    }

    private fun persistSnapshot() {
        val cur = _state.value
        val snapshot = ActiveTimerSnapshot(
            mode = cur.mode.name,
            phase = cur.phase.name,
            isRunning = cur.isRunning,
            isPaused = cur.isPaused,
            subjectId = cur.subjectId,
            sessionStartWallMillis = cur.sessionStartWallMillis,
            segmentStartElapsedRealtime = segmentStartElapsedRealtime,
            segmentStartWallMillis = segmentStartWallMillis,
            accumulatedMillis = accumulatedMillis,
            targetDurationMillis = cur.targetDurationMillis,
            completedPomodoroCycles = cur.completedPomodoroCycles,
            waitingForBreakStart = cur.waitingForBreakStart
        )
        scope.launch { preferencesRepository.saveActiveTimerSnapshot(snapshot) }
    }

    private fun computeChronometerBase(
        mode: TimerMode,
        nowElapsed: Long,
        totalElapsed: Long,
        targetMillis: Long
    ): Long {
        return if (mode == TimerMode.STOPWATCH) {
            nowElapsed - totalElapsed
        } else {
            val remaining = (targetMillis - totalElapsed).coerceAtLeast(0L)
            nowElapsed + remaining
        }
    }

    private fun startOrUpdateService() {
        val intent = Intent(context, StudyTimerService::class.java).apply {
            action = StudyTimerService.ACTION_SYNC
        }
        runCatching {
            ContextCompat.startForegroundService(context, intent)
        }
    }

    private fun notifyServiceUpdate() {
        val intent = Intent(context, StudyTimerService::class.java).apply {
            action = StudyTimerService.ACTION_SYNC
        }
        runCatching {
            context.startService(intent)
        }
    }

    private fun notifyPhaseAlert(finishedPhase: TimerPhase, nextPhase: TimerPhase) {
        val intent = Intent(context, StudyTimerService::class.java).apply {
            action = StudyTimerService.ACTION_PHASE_COMPLETE
            putExtra(StudyTimerService.EXTRA_FINISHED_PHASE, finishedPhase.name)
            putExtra(StudyTimerService.EXTRA_NEXT_PHASE, nextPhase.name)
        }
        runCatching {
            context.startService(intent)
        }
    }

    private fun stopService() {
        val intent = Intent(context, StudyTimerService::class.java).apply {
            action = StudyTimerService.ACTION_STOP
        }
        runCatching {
            context.startService(intent)
        }
    }
}
