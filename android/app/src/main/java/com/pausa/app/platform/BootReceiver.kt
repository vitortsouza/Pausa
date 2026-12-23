package com.pausa.app.platform

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.pausa.app.data.ReminderDao
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject lateinit var dao: ReminderDao
    @Inject lateinit var scheduler: ReminderScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val valid = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED

        if (!valid) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val reminders = dao.observeAll().first()
                reminders.forEach { r ->
                    if (!r.enabled) {
                        scheduler.cancel(r.id)
                    } else {
                        val nextAt = scheduler.schedule(r)
                        dao.update(r.copy(nextTriggerAt = nextAt))
                    }
                }
                runCatching { PausaWidgetUpdater.update(context) }
            } catch (t: Throwable) {
                Log.e("PausaBoot", "Failed to reschedule reminders", t)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
