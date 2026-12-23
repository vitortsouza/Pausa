package com.pausa.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pausa.app.data.AppSettings
import com.pausa.app.data.PausaDatabase
import com.pausa.app.data.PomodoroDataStore
import com.pausa.app.data.ReminderDao
import com.pausa.app.data.SettingsDataStore
import com.pausa.app.data.backup.BackupCipher
import com.pausa.app.data.backup.BackupPayload
import com.pausa.app.data.backup.BackupSerializer
import com.pausa.app.data.backup.CloudflareSyncClient
import com.pausa.app.data.backup.SyncResult
import com.pausa.app.platform.ReminderScheduler
import android.util.Log
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Result shown in the UI with a clear success/error flag. */
data class SyncOutcome(val ok: Boolean, val message: String)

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

    private suspend fun buildBackup(): BackupPayload {
        val reminders = dao.observeAll().first()
        val settings = settingsStore.settings.first()
        val pomodoroConfig = pomodoroStore.config.first()
        return BackupPayload(
            reminders = reminders,
            settings = settings,
            pomodoroConfig = pomodoroConfig,
            logs = dao.getLogsSince(0L),
        )
    }

    suspend fun exportBackupJson(): String = BackupSerializer.toJson(buildBackup())

    suspend fun syncRegister(email: String, password: String): SyncOutcome {
        val url = settingsStore.settings.first().syncWorkerUrl
        return when (val r = syncClient.register(url, email, password)) {
            is SyncResult.Success -> {
                r.token?.let { settingsStore.setSyncToken(it) }
                SyncOutcome(true, "Conta criada")
            }
            is SyncResult.Error -> SyncOutcome(false, r.message)
            SyncResult.Unauthorized -> SyncOutcome(false, "Não autorizado")
        }
    }

    suspend fun syncLogin(email: String, password: String): SyncOutcome {
        val url = settingsStore.settings.first().syncWorkerUrl
        return when (val r = syncClient.login(url, email, password)) {
            is SyncResult.Success -> {
                r.token?.let { settingsStore.setSyncToken(it) }
                SyncOutcome(true, "Login OK")
            }
            is SyncResult.Error -> SyncOutcome(false, r.message)
            SyncResult.Unauthorized -> SyncOutcome(false, "Email ou senha inválidos")
        }
    }

    suspend fun syncUpload(): SyncOutcome {
        val s = settingsStore.settings.first()
        val token = s.syncToken ?: return SyncOutcome(false, "Faça login primeiro")
        val payload = buildBackup()
        val json = BackupCipher.encrypt(BackupSerializer.toJson(payload), token)
        return when (val r = syncClient.uploadBackup(s.syncWorkerUrl, token, json, payload.updatedAtUtcMs)) {
            is SyncResult.Success -> {
                settingsStore.setLastSyncAt(System.currentTimeMillis())
                SyncOutcome(true, "Backup enviado")
            }
            is SyncResult.Error -> SyncOutcome(false, r.message)
            SyncResult.Unauthorized -> {
                settingsStore.setSyncToken(null)
                SyncOutcome(false, "Sessão expirada. Entre novamente.")
            }
        }
    }

    suspend fun syncDownload(): SyncOutcome {
        val s = settingsStore.settings.first()
        val token = s.syncToken ?: return SyncOutcome(false, "Faça login primeiro")
        return when (val r = syncClient.downloadBackup(s.syncWorkerUrl, token)) {
            is SyncResult.Success -> {
                val body = r.backupJson ?: return SyncOutcome(false, "Resposta vazia")
                val plain = try {
                    BackupCipher.decrypt(body, token)
                } catch (e: Exception) {
                    return SyncOutcome(false, "Não foi possível descriptografar o backup")
                }
                val result = importBackupJsonChecked(plain)
                if (result == null) {
                    settingsStore.setLastSyncAt(System.currentTimeMillis())
                    SyncOutcome(true, "Backup importado")
                } else {
                    SyncOutcome(false, result)
                }
            }
            is SyncResult.Error -> SyncOutcome(false, r.message)
            SyncResult.Unauthorized -> {
                settingsStore.setSyncToken(null)
                SyncOutcome(false, "Sessão expirada. Entre novamente.")
            }
        }
    }

    suspend fun syncLogout() {
        val s = settingsStore.settings.first()
        val token = s.syncToken
        if (token != null) {
            // Best effort: clear local session even if the server is unreachable.
            syncClient.logout(s.syncWorkerUrl, token)
        }
        settingsStore.setSyncToken(null)
    }

    suspend fun setSyncWorkerUrl(url: String) = settingsStore.setSyncWorkerUrl(url)

    suspend fun importBackupJson(json: String): Boolean = importBackupJsonChecked(json) == null

    /** Returns null on success or a human-readable error message on failure. */
    suspend fun importBackupJsonChecked(json: String): String? {
        val payload = try {
            BackupSerializer.fromJson(json)
        } catch (e: Exception) {
            return e.message ?: "Backup inválido"
        }
        return try {
            val previous = dao.observeAll().first()
            val imported = payload.reminders.map { it.copy(nextTriggerAt = 0L) }
            // 1) Replace the table atomically (row + delete stale) without alarms yet.
            dao.restore(imported, imported.map { it.id }, payload.logs)
            // 2) Cancel alarms for reminders that disappeared from the backup.
            val importedIds = imported.map { it.id }.toSet()
            previous.map { it.id }.filter { it !in importedIds }.forEach { scheduler.cancel(it) }
            // 3) Arm enabled reminders and cancel disabled ones.
            imported.forEach { r ->
                if (r.enabled) {
                    val next = scheduler.schedule(r)
                    dao.update(r.copy(nextTriggerAt = next))
                } else {
                    scheduler.cancel(r.id)
                }
            }
            settingsStore.applyImported(payload.settings)
            pomodoroStore.saveConfig(payload.pomodoroConfig)
            null
        } catch (e: Exception) {
            Log.e("SettingsViewModel", "Backup import failed", e)
            e.message ?: "Falha ao importar backup"
        }
    }
}
