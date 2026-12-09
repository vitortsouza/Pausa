package com.pausa.app.ui.pomodoro

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pausa.app.data.PomodoroConfig
import com.pausa.app.data.PomodoroDataStore
import com.pausa.app.data.PomodoroPhase
import android.content.Context
import com.pausa.app.data.PomodoroState
import com.pausa.app.data.ReminderDao
import com.pausa.app.platform.NotificationHelper
import com.pausa.app.platform.PomodoroAlarm
import com.pausa.app.platform.ReminderScheduler
import com.pausa.app.platform.performPhaseAdvance
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PomodoroUiState(
    val config: PomodoroConfig = PomodoroConfig(),
    val state: PomodoroState = PomodoroState(),
    val nowMs: Long = System.currentTimeMillis(),
)

@HiltViewModel
class PomodoroViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: PomodoroDataStore,
    private val dao: ReminderDao,
    private val scheduler: ReminderScheduler,
    private val notifier: NotificationHelper,
) : ViewModel() {

    private val tickerMs = MutableStateFlow(System.currentTimeMillis())

    init {
        viewModelScope.launch {
            while (true) {
                delay(1_000L)
                val now = System.currentTimeMillis()
                tickerMs.value = now
                val current = store.state.first()
                if (current.running && current.endsAtMs in 1..now) {
                    performPhaseAdvance(context, store, notifier, true, dao, scheduler)
                }
            }
        }
    }

    val uiState: StateFlow<PomodoroUiState> = combine(
        store.config,
        store.state,
        tickerMs,
    ) { config, state, now ->
        PomodoroUiState(config = config, state = state, nowMs = now)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PomodoroUiState(),
    )

    fun toggleStartPause() {
        viewModelScope.launch {
            val st = store.state.first()
            val now = System.currentTimeMillis()
            if (st.running) {
                val left = (st.endsAtMs - now).coerceAtLeast(0L)
                store.saveState(st.copy(running = false, endsAtMs = 0L, leftMs = left))
                notifier.cancelPomodoroOngoing()
                PomodoroAlarm.cancel(context)
            } else {
                val endsAt = now + st.leftMs.coerceAtLeast(1_000L)
                store.saveState(st.copy(running = true, endsAtMs = endsAt))
                notifier.showPomodoroOngoing("Pomodoro · ${st.phase.label}", endsAt)
                PomodoroAlarm.schedule(context, endsAt)
            }
        }
    }

    fun skipPhase() {
        viewModelScope.launch {
            performPhaseAdvance(context, store, notifier, false, dao, scheduler)
        }
    }

    fun reset() {
        viewModelScope.launch {
            val cfg = store.config.first()
            notifier.cancelPomodoroOngoing()
            PomodoroAlarm.cancel(context)
            store.saveState(
                PomodoroState(
                    phase = PomodoroPhase.FOCUS,
                    running = false,
                    endsAtMs = 0L,
                    leftMs = cfg.focusMin * 60_000L,
                    cycle = 1,
                ),
            )
        }
    }

    fun applyPreset(focusMin: Int, shortMin: Int, longMin: Int) {
        viewModelScope.launch {
            val cfg = PomodoroConfig(focusMin = focusMin, shortBreakMin = shortMin, longBreakMin = longMin)
            store.saveConfig(cfg)
            val st = store.state.first()
            if (!st.running) {
                val durMs = durationFor(st.phase, cfg)
                store.saveState(st.copy(leftMs = durMs))
            }
        }
    }

    private fun durationFor(phase: PomodoroPhase, cfg: PomodoroConfig): Long = when (phase) {
        PomodoroPhase.FOCUS -> cfg.focusMin * 60_000L
        PomodoroPhase.SHORT -> cfg.shortBreakMin * 60_000L
        PomodoroPhase.LONG -> cfg.longBreakMin * 60_000L
    }
}

