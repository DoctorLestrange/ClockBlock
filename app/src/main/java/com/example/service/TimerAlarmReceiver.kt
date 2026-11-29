package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.ClockBlockApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TimerAlarmReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_TIMER_COMPLETE = "com.example.action.TIMER_COMPLETE_ALARM"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_TIMER_COMPLETE) return
        val app = context.applicationContext as? ClockBlockApplication ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                app.container.timerController.reconcileNow(fromBackgroundAlarm = true)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
