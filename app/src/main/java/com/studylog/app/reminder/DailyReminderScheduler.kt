package com.studylog.app.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.studylog.app.data.preferences.ReminderConfig
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

object DailyReminderScheduler {

    private const val REQUEST_CODE = 3001

    fun sync(context: Context, config: ReminderConfig) {
        if (config.enabled) {
            scheduleNext(context, config.hour, config.minute)
        } else {
            cancel(context)
        }
    }

    fun scheduleNext(context: Context, hour: Int, minute: Int, forceTomorrow: Boolean = false) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = buildPendingIntent(context)

        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        var target = ZonedDateTime.of(
            LocalDate.now(zone),
            LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)),
            zone
        )
        if (forceTomorrow || !target.isAfter(now)) {
            target = target.plusDays(1)
        }

        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            target.toInstant().toEpochMilli(),
            pendingIntent
        )
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(buildPendingIntent(context))
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, DailyReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
