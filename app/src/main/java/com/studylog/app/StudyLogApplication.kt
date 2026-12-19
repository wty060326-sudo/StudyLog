package com.studylog.app

import android.app.Application
import com.studylog.app.di.AppContainer
import com.studylog.app.reminder.DailyReminderScheduler
import com.studylog.app.service.StudyTimerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class StudyLogApplication : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        StudyTimerService.ensureNotificationChannels(this)

        appScope.launch {
            if (!container.preferencesRepository.hasSeededDefaults()) {
                container.repository.ensureDefaultSubjects()
                container.preferencesRepository.markDefaultsSeeded()
            }
            val prefs = container.preferencesRepository.getPreferencesOnce()
            DailyReminderScheduler.sync(this@StudyLogApplication, prefs.reminder)
            container.refreshWidgets()
        }
    }
}
