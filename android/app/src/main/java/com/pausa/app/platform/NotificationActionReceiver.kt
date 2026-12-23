package com.pausa.app.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.pausa.app.data.PauseAction
import com.pausa.app.data.PauseLog
import com.pausa.app.data.ReminderDao
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class NotificationActionReceiver : BroadcastReceiver() {

    @Inject lateinit var dao: ReminderDao
    @Inject lateinit var scheduler: ReminderScheduler
    @Inject lateinit var notifier: NotificationHelper

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_ID) ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val now = System.currentTimeMillis()
                when (intent.action) {
                    ACTION_DONE -> {
                        dao.insertLog(PauseLog(reminderId = id, atEpochMs = now, action = PauseAction.DONE))
                        notifier.cancel(id)
                    }
                    ACTION_SNOOZE -> {
                        dao.insertLog(PauseLog(reminderId = id, atEpochMs = now, action = PauseAction.SNOOZED))
                        val snoozeAt = scheduler.scheduleSnooze(id, snoozeMinutes = 5)
                        dao.getById(id)?.let { dao.update(it.copy(nextTriggerAt = snoozeAt)) }
                        notifier.cancel(id)
                    }
                }
                runCatching { PausaWidgetUpdater.update(context) }
            } catch (t: Throwable) {
                Log.e("PausaAction", "Notification action failed", t)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_DONE = "com.pausa.app.ACTION_DONE"
        const val ACTION_SNOOZE = "com.pausa.app.ACTION_SNOOZE"
    }
}
