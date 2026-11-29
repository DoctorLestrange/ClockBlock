package com.example

import android.app.Application
import android.content.Context
import com.example.data.db.ClockBlockDatabase
import com.example.data.prefs.TimerPreferencesStore
import com.example.data.repository.FocusSessionRepository
import com.example.service.TimerController
import com.example.service.TimerNotificationHelper

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: ClockBlockDatabase by lazy {
        ClockBlockDatabase.getInstance(appContext)
    }

    val sessionRepository: FocusSessionRepository by lazy {
        FocusSessionRepository(database.focusSessionDao())
    }

    val preferencesStore: TimerPreferencesStore by lazy {
        TimerPreferencesStore(appContext)
    }

    val notificationHelper: TimerNotificationHelper by lazy {
        TimerNotificationHelper(appContext)
    }

    val timerController: TimerController by lazy {
        TimerController(
            context = appContext,
            preferencesStore = preferencesStore,
            sessionRepository = sessionRepository,
            notificationHelper = notificationHelper
        )
    }
}

class ClockBlockApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Eagerly initialize TimerController so saved timer state hydrates during app startup.
        container.timerController
    }
}
