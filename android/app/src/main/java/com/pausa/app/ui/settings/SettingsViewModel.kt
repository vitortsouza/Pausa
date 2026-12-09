package com.pausa.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pausa.app.data.AppSettings
import com.pausa.app.data.PausaDatabase
import com.pausa.app.data.PomodoroDataStore
import com.pausa.app.data.Reminder
import com.pausa.app.data.ReminderDao
import com.pausa.app.data.SettingsDataStore
import com.pausa.app.data.backup.BackupSerializer
import com.pausa.app.data.backup.CloudflareSyncClient
import com.pausa.app.data.backup.SyncResult
import com.pausa.app.platform.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsStore: SettingsDataStore,
    private val dao: ReminderDao,
    private val scheduler: ReminderScheduler,
    private val pomodoroStore: PomodoroDataStore,
    private val syncClient: CloudflareSyncClient,
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsStore.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings(),
    )

    fun setQuietEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setQuietEnabled(enabled) }
    }

    fun setQuietHours(fromHour: Int, untilHour: Int) {
        viewModelScope.launch { settingsStore.setQuietHours(fromHour, untilHour) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setSoundEnabled(enabled) }
    }

    fun setVibrateEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setVibrateEnabled(enabled) }
    }

    fun setPrimaryColorIndex(index: Int) {
        viewModelScope.launch { settingsStore.setPrimaryColorIndex(index) }
    }

    fun setAppIconIndex(index: Int) {
        viewModelScope.launch { settingsStore.setAppIconIndex(index) }
    }

    fun restoreDefaults() {
        viewModelScope.launch {
            PausaDatabase.defaultReminders().forEach { r ->
                val next = scheduler.schedule(r)
                dao.upsert(r.copy(nextTriggerAt = next))
            }
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch { settingsStore.setOnboardingDone() }
    }

    suspend fun exportBackupJson(): String {
        val reminders = dao.observeAll().first()
        val settings = settingsStore.settings.first()
        val pomodoroConfig = pomodoroStore.config.first()
        return BackupSerializer.toJson(
            com.pausa.app.data.backup.BackupPayload(
                reminders = reminders,
                settings = settings,
                pomodoroConfig = pomodoroConfig,
            ),
        )
    }

    suspend fun syncRegister(email: String, password: String): String {
        val url = settingsStore.settings.first().syncWorkerUrl
        return when (val r = syncClient.register(url, email, password)) {
            is SyncResult.Success -> {
                r.token?.let { settingsStore.setSyncToken(it) }
                "Conta criada"
            }
            is SyncResult.Error -> r.message
        }
    }

    suspend fun syncLogin(email: String, password: String): String {
        val url = settingsStore.settings.first().syncWorkerUrl
        return when (val r = syncClient.login(url, email, password)) {
            is SyncResult.Success -> {
                r.token?.let { settingsStore.setSyncToken(it) }
                "Login OK"
            }
            is SyncResult.Error -> r.message
        }
    }

    suspend fun syncUpload(): String {
        val s = settingsStore.settings.first()
        val token = s.syncToken ?: return "Faça login primeiro"
        val json = exportBackupJson()
        return when (val r = syncClient.uploadBackup(s.syncWorkerUrl, token, json)) {
            is SyncResult.Success -> "Backup enviado"
            is SyncResult.Error -> r.message
        }
    }

    suspend fun syncDownload(): String {
        val s = settingsStore.settings.first()
        val token = s.syncToken ?: return "Faça login primeiro"
        return when (val r = syncClient.downloadBackup(s.syncWorkerUrl, token)) {
            is SyncResult.Success -> {
                val body = r.backupJson ?: return "Resposta vazia"
                if (importBackupJson(body)) "Backup importado" else "Falha ao importar"
            }
            is SyncResult.Error -> r.message
        }
    }

    suspend fun syncLogout() {
        settingsStore.setSyncToken(null)
    }

    suspend fun setSyncWorkerUrl(url: String) = settingsStore.setSyncWorkerUrl(url)

    suspend fun importBackupJson(json: String): Boolean = runCatching {
        val payload = BackupSerializer.fromJson(json)
        payload.reminders.forEach { r ->
            val next = if (r.enabled) scheduler.schedule(r) else 0L
            dao.upsert(r.copy(nextTriggerAt = if (r.enabled) next else r.nextTriggerAt))
        }
        settingsStore.setAllPaused(payload.settings.allPaused)
        settingsStore.setQuietEnabled(payload.settings.quietEnabled)
        settingsStore.setQuietHours(payload.settings.quietFromHour, payload.settings.quietUntilHour)
        settingsStore.setSoundEnabled(payload.settings.soundEnabled)
        settingsStore.setVibrateEnabled(payload.settings.vibrateEnabled)
        settingsStore.setPrimaryColorIndex(payload.settings.primaryColorIndex)
        settingsStore.setAppIconIndex(payload.settings.appIconIndex)
        pomodoroStore.saveConfig(payload.pomodoroConfig)
    }.isSuccess
}
