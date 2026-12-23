package com.pausa.app.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.pausa.app.data.ReminderDao
import com.pausa.app.data.SettingsDataStore
import com.pausa.app.domain.QuietHours
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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
                val inQuietHours = QuietHours.isQuiet(
                    epochMs = System.currentTimeMillis(),
                    enabled = settings.quietEnabled,
                    fromHour = settings.quietFromHour,
                    untilHour = settings.quietUntilHour,
                )

                if (!settings.allPaused && !inQuietHours) {
                    notifier.showReminder(reminder, settings.soundEnabled, settings.vibrateEnabled)
                }

                val nextAt = scheduler.schedule(reminder)
                dao.update(reminder.copy(nextTriggerAt = nextAt))
                runCatching { PausaWidgetUpdater.update(context) }
            } catch (t: Throwable) {
                Log.e("PausaReminder", "Reminder receiver failed for $id", t)
            } finally {
                pendingResult.finish()
            }
        }
    }

}
