package com.pausa.app

import android.app.Application
import com.pausa.app.data.PausaDatabase
import com.pausa.app.data.ReminderDao
import com.pausa.app.data.SettingsDataStore
import com.pausa.app.platform.ReminderScheduler
import com.pausa.app.ui.settings.applyAppIcon
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class PausaApp : Application() {
    @Inject lateinit var dao: ReminderDao
    @Inject lateinit var scheduler: ReminderScheduler
    @Inject lateinit var settingsStore: SettingsDataStore

    override fun onCreate() {
        super.onCreate()
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { applyAppIcon(this@PausaApp, settingsStore.settings.first().appIconIndex) }
            val now = System.currentTimeMillis()
            runCatching {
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
                }
            }
        }
    }
}
