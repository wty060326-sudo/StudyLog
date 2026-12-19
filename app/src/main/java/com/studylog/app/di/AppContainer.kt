package com.studylog.app.di

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.studylog.app.data.local.StudyDatabase
import com.studylog.app.data.preferences.UserPreferencesRepository
import com.studylog.app.data.repository.StudyRepository
import com.studylog.app.service.TimerController
import com.studylog.app.widget.StudyGlanceWidget

class AppContainer(private val appContext: Context) {

    val database: StudyDatabase = StudyDatabase.create(appContext)

    val preferencesRepository: UserPreferencesRepository = UserPreferencesRepository(appContext)

    suspend fun refreshWidgets() {
        runCatching {
            StudyGlanceWidget().updateAll(appContext)
        }
    }

    val repository: StudyRepository = StudyRepository(
        database = database,
        onDataMutated = { refreshWidgets() }
    )

    val timerController: TimerController = TimerController(
        context = appContext,
        repository = repository,
        preferencesRepository = preferencesRepository
    )
}
