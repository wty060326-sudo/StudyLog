package com.studylog.app.reminder

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.studylog.app.MainActivity
import com.studylog.app.R
import com.studylog.app.StudyLogApplication
import com.studylog.app.domain.DurationFormatter
import com.studylog.app.service.StudyTimerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

class DailyReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? StudyLogApplication ?: return@launch
                val container = app.container
                val prefs = container.preferencesRepository.getPreferencesOnce()
                val reminder = prefs.reminder

                if (!reminder.enabled) return@launch

                // Reschedule tomorrow first so the daily chain never drops
                DailyReminderScheduler.scheduleNext(
                    context = context,
                    hour = reminder.hour,
                    minute = reminder.minute,
                    forceTomorrow = true
                )

                val todaySeconds = container.repository.getTotalSecondsForDateOnce(LocalDate.now())
                val goalSeconds = prefs.dailyGoalMinutes * 60L

                if (reminder.skipIfGoalMet && todaySeconds >= goalSeconds) {
                    return@launch
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) return@launch
                }

                StudyTimerService.ensureNotificationChannels(context)

                val remaining = (goalSeconds - todaySeconds).coerceAtLeast(0L)
                val body = if (todaySeconds == 0L) {
                    "今天还没有开始学习哦，打开学迹开启一段专注吧！"
                } else {
                    "今日已学 ${DurationFormatter.formatHuman(todaySeconds)}，距离目标还差 ${DurationFormatter.formatHuman(remaining)}"
                }

                val openIntent = PendingIntent.getActivity(
                    context,
                    3002,
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val notification = NotificationCompat.Builder(context, StudyTimerService.CHANNEL_DAILY_REMINDER)
                    .setSmallIcon(R.drawable.ic_stat_timer)
                    .setContentTitle("每日学习提醒")
                    .setContentText(body)
                    .setContentIntent(openIntent)
                    .setAutoCancel(true)
                    .build()

                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(StudyTimerService.NOTIFICATION_ID_REMINDER, notification)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
