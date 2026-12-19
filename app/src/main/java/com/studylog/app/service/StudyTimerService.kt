package com.studylog.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.studylog.app.MainActivity
import com.studylog.app.R
import com.studylog.app.StudyLogApplication
import com.studylog.app.domain.DurationFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class StudyTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val timerController: TimerController
        get() = (application as StudyLogApplication).container.timerController

    private val preferencesRepository
        get() = (application as StudyLogApplication).container.preferencesRepository

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE_RESUME -> {
                timerController.togglePauseResume()
                syncNotification()
            }

            ACTION_FINISH_SAVE -> {
                timerController.finishAndSave()
                stopForegroundSelf()
            }

            ACTION_SKIP_BREAK -> {
                timerController.skipBreak()
                stopForegroundSelf()
            }

            ACTION_PHASE_COMPLETE -> {
                val finished = intent.getStringExtra(EXTRA_FINISHED_PHASE)
                    ?.let { runCatching { TimerPhase.valueOf(it) }.getOrNull() }
                    ?: TimerPhase.FOCUS
                val next = intent.getStringExtra(EXTRA_NEXT_PHASE)
                    ?.let { runCatching { TimerPhase.valueOf(it) }.getOrNull() }
                    ?: TimerPhase.SHORT_BREAK
                showPhaseCompleteAlert(finished, next)
                syncNotification()
            }

            ACTION_STOP -> {
                stopForegroundSelf()
            }

            else -> {
                syncNotification()
            }
        }
        return START_NOT_STICKY
    }

    private fun syncNotification() {
        val state = timerController.state.value
        if (!state.isActive) {
            stopForegroundSelf()
            return
        }

        val notification = buildOngoingNotification(state)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID_ONGOING,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID_ONGOING, notification)
        }
    }

    private fun buildOngoingNotification(state: TimerState): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            100,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val phaseTitle = when {
            state.waitingForBreakStart -> "专注完成 · 等待开始休息"
            state.isPaused -> "${state.phase.label}（已暂停）"
            else -> "${state.mode.label} · ${state.phase.label}"
        }

        val contentText = when {
            state.waitingForBreakStart -> "已完成「${state.subjectName}」，点击开始休息"
            state.isPaused -> "科目：${state.subjectName} · ${DurationFormatter.formatClock(state.displaySeconds)}"
            else -> "科目：${state.subjectName}"
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_TIMER_ONGOING)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle(phaseTitle)
            .setContentText(contentText)
            .setContentIntent(contentPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)

        if (state.isRunning) {
            // Convert elapsedRealtime base to wall-clock equivalent for Notification.when
            val delta = state.chronometerBaseElapsedRealtime - android.os.SystemClock.elapsedRealtime()
            val wallWhen = System.currentTimeMillis() + delta
            builder.setShowWhen(true)
                .setWhen(wallWhen)
                .setUsesChronometer(true)
                .setChronometerCountDown(state.mode == TimerMode.POMODORO)
        } else {
            builder.setShowWhen(false)
                .setUsesChronometer(false)
        }

        // Action 1: Pause / Resume / Start Break
        val toggleLabel = when {
            state.waitingForBreakStart -> "开始休息"
            state.isRunning -> "暂停"
            else -> "继续"
        }
        val toggleIntent = PendingIntent.getService(
            this,
            101,
            Intent(this, StudyTimerService::class.java).setAction(ACTION_PAUSE_RESUME),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        builder.addAction(0, toggleLabel, toggleIntent)

        // Action 2: Finish & Save or Skip Break
        if (state.phase == TimerPhase.SHORT_BREAK || state.phase == TimerPhase.LONG_BREAK || state.waitingForBreakStart) {
            val skipIntent = PendingIntent.getService(
                this,
                102,
                Intent(this, StudyTimerService::class.java).setAction(ACTION_SKIP_BREAK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "跳过休息", skipIntent)
        } else {
            val finishIntent = PendingIntent.getService(
                this,
                103,
                Intent(this, StudyTimerService::class.java).setAction(ACTION_FINISH_SAVE),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "结束保存", finishIntent)
        }

        return builder.build()
    }

    private fun showPhaseCompleteAlert(finished: TimerPhase, next: TimerPhase) {
        serviceScope.launch {
            val prefs = preferencesRepository.getPreferencesOnce()
            val title = if (finished == TimerPhase.FOCUS) "番茄专注完成！" else "休息时间结束"
            val body = if (finished == TimerPhase.FOCUS) {
                "学习记录已自动保存，准备进入${next.label}吧"
            } else {
                "精神满满，可以开启下一轮专注了"
            }

            val openIntent = PendingIntent.getActivity(
                this@StudyTimerService,
                104,
                Intent(this@StudyTimerService, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(this@StudyTimerService, CHANNEL_TIMER_ALERT)
                .setSmallIcon(R.drawable.ic_stat_timer)
                .setContentTitle(title)
                .setContentText(body)
                .setContentIntent(openIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)

            if (prefs.pomodoro.enableSound) {
                builder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
            } else {
                builder.setSilent(true)
            }

            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFICATION_ID_ALERT, builder.build())

            if (prefs.pomodoro.enableVibration) {
                triggerGentleVibration()
            }
        }
    }

    private fun triggerGentleVibration() {
        runCatching {
            val effect = VibrationEffect.createWaveform(longArrayOf(0, 220, 140, 260), -1)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                vibrator.vibrate(effect)
            }
        }
    }

    private fun stopForegroundSelf() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_TIMER_ONGOING = "studylog_timer_ongoing"
        const val CHANNEL_TIMER_ALERT = "studylog_timer_alert"
        const val CHANNEL_DAILY_REMINDER = "studylog_daily_reminder"

        const val NOTIFICATION_ID_ONGOING = 1001
        const val NOTIFICATION_ID_ALERT = 1002
        const val NOTIFICATION_ID_REMINDER = 1003

        const val ACTION_SYNC = "com.studylog.app.action.SYNC"
        const val ACTION_PAUSE_RESUME = "com.studylog.app.action.PAUSE_RESUME"
        const val ACTION_FINISH_SAVE = "com.studylog.app.action.FINISH_SAVE"
        const val ACTION_SKIP_BREAK = "com.studylog.app.action.SKIP_BREAK"
        const val ACTION_PHASE_COMPLETE = "com.studylog.app.action.PHASE_COMPLETE"
        const val ACTION_STOP = "com.studylog.app.action.STOP"

        const val EXTRA_FINISHED_PHASE = "finished_phase"
        const val EXTRA_NEXT_PHASE = "next_phase"

        fun ensureNotificationChannels(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val ongoing = NotificationChannel(
                CHANNEL_TIMER_ONGOING,
                "专注计时通知栏",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "实时显示正在进行的学习计时与快捷操作按钮"
                setShowBadge(false)
            }

            val alert = NotificationChannel(
                CHANNEL_TIMER_ALERT,
                "番茄钟完成提醒",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "番茄专注或休息阶段结束时的提醒"
            }

            val reminder = NotificationChannel(
                CHANNEL_DAILY_REMINDER,
                "每日学习提醒",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "每日定时提醒开启学习"
            }

            nm.createNotificationChannels(listOf(ongoing, alert, reminder))
        }
    }
}
