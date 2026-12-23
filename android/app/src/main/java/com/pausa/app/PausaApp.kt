package com.pausa.app

import android.app.Application
import android.util.Log
import com.pausa.app.data.PausaDatabase
import com.pausa.app.data.ReminderDao
import com.pausa.app.data.backup.WeeklyBackupWorker
import com.pausa.app.platform.ReminderReconcileWorker
import com.pausa.app.platform.ReminderScheduler
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltAndroidApp
class PausaApp : Application() {
    @Inject lateinit var dao: ReminderDao
    @Inject lateinit var scheduler: ReminderScheduler

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // Watchdog: re-arms lost alarms every 15 minutes.
        ReminderReconcileWorker.schedule(this)
        WeeklyBackupWorker.schedule(this)
        appScope.launch {
            runCatching { rescheduleOnStart() }
                .onFailure { Log.e(TAG, "Failed to reschedule reminders on start", it) }
        }
    }

    private suspend fun rescheduleOnStart() {
        val now = System.currentTimeMillis()
        dao.insertAll(PausaDatabase.defaultReminders(now))
        dao.observeAll().first().forEach { r ->
            if (!r.enabled) {
                scheduler.cancel(r.id)
                return@forEach
            }
            val next = if (r.nextTriggerAt > now) {
                r.nextTriggerAt
            } else {
                val n = now + r.intervalMinutes * 60_000L
                dao.update(r.copy(nextTriggerAt = n))
                n
            }
            runCatching { scheduler.scheduleAt(r.id, next) }
                .onFailure { Log.e(TAG, "Failed to schedule ${r.id}", it) }
        }
    }

    companion object {
        private const val TAG = "PausaApp"
    }
}
