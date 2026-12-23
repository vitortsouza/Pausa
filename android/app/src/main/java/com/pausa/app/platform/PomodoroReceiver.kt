package com.pausa.app.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.pausa.app.data.PomodoroDataStore
import com.pausa.app.data.ReminderDao
import com.pausa.app.data.SettingsDataStore
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class PomodoroReceiver : BroadcastReceiver() {

    @Inject lateinit var store: PomodoroDataStore
    @Inject lateinit var notifier: NotificationHelper
    @Inject lateinit var dao: ReminderDao
    @Inject lateinit var scheduler: ReminderScheduler
    @Inject lateinit var settingsStore: SettingsDataStore

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != PomodoroAlarm.ACTION) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val st = store.state.first()
                if (!st.running) return@launch
                val now = System.currentTimeMillis()
                if (st.endsAtMs > now) return@launch
                performPhaseAdvance(context, store, notifier, true, settingsStore, dao, scheduler)
            } catch (t: Throwable) {
                Log.e("PausaPomodoro", "Pomodoro receiver failed", t)
            } finally {
                pendingResult.finish()
            }
        }
    }
}