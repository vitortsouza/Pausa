package com.pausa.app.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.pausa.app.data.ReminderDao
import com.pausa.app.data.SettingsDataStore
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalTime
import javax.inject.Inject

@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {

    @Inject lateinit var dao: ReminderDao
    @Inject lateinit var settingsStore: SettingsDataStore
    @Inject lateinit var scheduler: ReminderScheduler
    @Inject lateinit var notifier: NotificationHelper

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_ID) ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val reminder = dao.getById(id) ?: return@launch
                if (!reminder.enabled) return@launch

                val settings = settingsStore.settings.first()
                val inQuietHours = settings.quietEnabled &&
                    isWithinQuietHours(LocalTime.now().hour, settings.quietFromHour, settings.quietUntilHour)

                if (!settings.allPaused && !inQuietHours) {
                    notifier.showReminder(reminder, settings.soundEnabled, settings.vibrateEnabled)
                }

                val nextAt = scheduler.schedule(reminder)
                dao.update(reminder.copy(nextTriggerAt = nextAt))
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun isWithinQuietHours(hour: Int, from: Int, until: Int): Boolean {
        return if (from < until) {
            hour in from until until
        } else {
            hour >= from || hour < until
        }
    }
}
