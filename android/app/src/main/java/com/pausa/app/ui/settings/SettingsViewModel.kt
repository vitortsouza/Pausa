package com.pausa.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pausa.app.data.AppSettings
import com.pausa.app.data.PausaDatabase
import com.pausa.app.data.ReminderDao
import com.pausa.app.data.SettingsDataStore
import com.pausa.app.platform.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsStore: SettingsDataStore,
    private val dao: ReminderDao,
    private val scheduler: ReminderScheduler,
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
}
