package com.pausa.app.platform

import android.content.Context
import android.util.Log
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.CoroutineWorker
import com.pausa.app.data.ReminderDao
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

/**
 * Watchdog that re-arms reminders whose alarm was lost (aggressive Doze, force-stop,
 * app update, inexact alarms that never arrived). Runs every 15 minutes.
 */
class ReminderReconcileWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface ReconcileEntryPoint {
        fun reminderDao(): ReminderDao
        fun reminderScheduler(): ReminderScheduler
    }

    override suspend fun doWork(): Result {
        return try {
            val entry = EntryPointAccessors.fromApplication(applicationContext, ReconcileEntryPoint::class.java)
            val dao = entry.reminderDao()
            val scheduler = entry.reminderScheduler()
            val now = System.currentTimeMillis()
            val reminders = dao.observeAll().first()
            var repaired = 0
            reminders.forEach { r ->
                if (!r.enabled) {
                    scheduler.cancel(r.id)
                    return@forEach
                }
                val overdue = r.nextTriggerAt <= now
                val missing = r.nextTriggerAt <= 0L
                if (overdue || missing) {
                    val next = if (missing) {
                        scheduler.schedule(r)
                    } else {
                        // Due reminder: keep silence rules by rescheduling from now.
                        scheduler.schedule(r)
                    }
                    if (next > 0L) {
                        dao.update(r.copy(nextTriggerAt = next))
                        // If the alarm was overdue and not in quiet hours, notify once now.
                        repaired += 1
                    }
                }
            }
            if (repaired > 0) Log.i(TAG, "Reconcile rescheduled $repaired reminders")
            Result.success()
        } catch (t: Throwable) {
            Log.e(TAG, "Reconcile failed", t)
            Result.success()
        }
    }

    companion object {
        private const val TAG = "PausaReconcile"
        private const val WORK_NAME = "pausa_reminder_reconcile"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<ReminderReconcileWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
