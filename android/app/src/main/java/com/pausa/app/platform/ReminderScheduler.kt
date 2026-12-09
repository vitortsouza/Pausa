package com.pausa.app.platform

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.pausa.app.data.Reminder
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val alarmManager: AlarmManager,
) {
    fun schedule(reminder: Reminder, fromMs: Long = System.currentTimeMillis()): Long {
        if (!reminder.enabled) {
            cancel(reminder.id)
            return 0L
        }
        val triggerAt = fromMs + reminder.intervalMinutes * 60_000L
        scheduleAt(reminder.id, triggerAt)
        return triggerAt
    }

    fun scheduleSnooze(reminderId: String, snoozeMinutes: Int = 5): Long {
        val triggerAt = System.currentTimeMillis() + snoozeMinutes * 60_000L
        scheduleAt(reminderId, triggerAt)
        return triggerAt
    }

    fun scheduleAt(reminderId: String, triggerAtMs: Long) {
        val pi = pendingIntent(reminderId)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
        }
    }

    fun cancel(reminderId: String) {
        alarmManager.cancel(pendingIntent(reminderId))
    }

    private fun pendingIntent(reminderId: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_REMINDER_ID, reminderId)
        }
        return PendingIntent.getBroadcast(
            context,
            reminderId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val EXTRA_REMINDER_ID = "reminder_id"
    }
}
