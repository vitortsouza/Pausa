package com.pausa.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pausa.app.data.Reminder
import com.pausa.app.data.ReminderDao
import com.pausa.app.data.SettingsDataStore
import com.pausa.app.platform.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class HomeUiState(
    val reminders: List<Reminder> = emptyList(),
    val todayDoneCount: Int = 0,
    val allPaused: Boolean = false,
    val nowMs: Long = System.currentTimeMillis(),
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val dao: ReminderDao,
    private val settingsStore: SettingsDataStore,
    private val scheduler: ReminderScheduler,
) : ViewModel() {

    private val tickerMs = MutableStateFlow(System.currentTimeMillis())

    init {
        viewModelScope.launch {
            while (true) {
                delay(1_000L)
                tickerMs.value = System.currentTimeMillis()
            }
        }
    }

    private val dayStartMs: Flow<Long> = kotlinx.coroutines.flow.flow {
        while (true) {
            emit(
                LocalDate.now()
                    .atStartOfDay(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli(),
            )
            kotlinx.coroutines.delay(60_000L)
        }
    }

    val uiState: StateFlow<HomeUiState> = dayStartMs.flatMapLatest<Long, HomeUiState> { start ->
        combine(
            dao.observeAll(),
            dao.observeTodayDoneCount(start),
            settingsStore.settings,
            tickerMs,
        ) { reminders, doneCount, settings, now ->
            HomeUiState(
                reminders = reminders,
                todayDoneCount = doneCount,
                allPaused = settings.allPaused,
                nowMs = now,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    fun toggleReminder(reminder: Reminder, enabled: Boolean) {
        viewModelScope.launch {
            val updated = reminder.copy(enabled = enabled)
            val next = scheduler.schedule(updated)
            dao.update(updated.copy(nextTriggerAt = next))
        }
    }

    fun updateInterval(reminder: Reminder, minutes: Int) {
        val clamped = minutes.coerceIn(1, 480)
        viewModelScope.launch {
            val updated = reminder.copy(intervalMinutes = clamped)
            val next = if (updated.enabled) scheduler.schedule(updated) else updated.nextTriggerAt
            dao.update(updated.copy(nextTriggerAt = next))
        }
    }

    fun addCustomReminder(emoji: String, title: String, message: String, intervalMinutes: Int) {
        val clamped = intervalMinutes.coerceIn(1, 480)
        viewModelScope.launch {
            val reminder = Reminder(
                id = "c-${UUID.randomUUID()}",
                builtin = false,
                emoji = emoji.ifBlank { "⏰" },
                color = 0xFF8B5CF6.toInt(),
                title = title.trim(),
                message = message.trim().ifBlank { "Hora da sua pausa!" },
                intervalMinutes = clamped,
                enabled = true,
            )
            // Persist first so an alarm never fires for a reminder that is not stored yet.
            dao.upsert(reminder)
            val next = scheduler.schedule(reminder)
            dao.update(reminder.copy(nextTriggerAt = next))
        }
    }

    fun deleteCustomReminder(id: String) {
        viewModelScope.launch {
            scheduler.cancel(id)
            dao.deleteLogsFor(id)
            dao.deleteCustom(id)
        }
    }

    fun toggleAllPaused() {
        viewModelScope.launch {
            settingsStore.setAllPaused(!uiState.value.allPaused)
        }
    }
}
