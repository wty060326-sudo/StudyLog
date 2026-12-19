package com.studylog.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.studylog.app.StudyLogApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? StudyLogApplication ?: return@launch
                val prefs = app.container.preferencesRepository.getPreferencesOnce()
                DailyReminderScheduler.sync(context, prefs.reminder)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
