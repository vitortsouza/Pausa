package com.pausa.app.data.backup

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.pausa.app.data.PomodoroDataStore
import com.pausa.app.data.ReminderDao
import com.pausa.app.data.SettingsDataStore
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

/**
 * Weekly automatic backup. Skips silently when the user is not signed in.
 * Payload is encrypted on the client before upload (see [BackupCipher]).
 */
class WeeklyBackupWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface BackupEntryPoint {
        fun reminderDao(): ReminderDao
        fun settingsStore(): SettingsDataStore
        fun pomodoroStore(): PomodoroDataStore
        fun syncClient(): CloudflareSyncClient
    }

    override suspend fun doWork(): Result {
        return try {
            val entry = EntryPointAccessors.fromApplication(applicationContext, BackupEntryPoint::class.java)
            val settings = entry.settingsStore().settings.first()
            val token = settings.syncToken ?: return Result.success()
            val payload = BackupPayload(
                reminders = entry.reminderDao().observeAll().first(),
                settings = settings,
                pomodoroConfig = entry.pomodoroStore().config.first(),
                logs = entry.reminderDao().getLogsSince(0L),
            )
            val json = BackupCipher.encrypt(BackupSerializer.toJson(payload), token)
            when (val r = entry.syncClient().uploadBackup(settings.syncWorkerUrl, token, json, payload.updatedAtUtcMs)) {
                is SyncResult.Success -> {
                    entry.settingsStore().setLastSyncAt(System.currentTimeMillis())
                    Result.success()
                }
                SyncResult.Unauthorized -> {
                    // Session expired: stop retrying and ask the user to sign in again.
                    entry.settingsStore().setSyncToken(null)
                    Result.failure()
                }
                is SyncResult.Error -> {
                    if (r.status == 409) {
                        // Cloud has a newer backup; do not overwrite it automatically.
                        Log.w(TAG, "Weekly backup skipped: cloud is newer")
                        Result.success()
                    } else {
                        Log.w(TAG, "Weekly backup failed: ${r.message}")
                        Result.retry()
                    }
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Weekly backup failed", t)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "PausaBackup"
        private const val WORK_NAME = "pausa_weekly_backup"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<WeeklyBackupWorker>(7, TimeUnit.DAYS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
