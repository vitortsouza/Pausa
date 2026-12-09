package com.pausa.app.ui.pomodoro

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pausa.app.data.PomodoroConfig
import com.pausa.app.data.PomodoroDataStore
import com.pausa.app.data.PomodoroPhase
import com.pausa.app.data.PomodoroState
import com.pausa.app.data.ReminderDao
import com.pausa.app.platform.NotificationHelper
import com.pausa.app.platform.ReminderScheduler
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
                    advancePhase(notify = true)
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
            } else {
                val endsAt = now + st.leftMs.coerceAtLeast(1_000L)
                store.saveState(st.copy(running = true, endsAtMs = endsAt))
                notifier.showPomodoroOngoing("Pomodoro · ${st.phase.label}", endsAt)
            }
        }
    }

    fun skipPhase() {
        viewModelScope.launch { advancePhase(notify = false) }
    }

    fun reset() {
        viewModelScope.launch {
            val cfg = store.config.first()
            notifier.cancelPomodoroOngoing()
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

    private suspend fun advancePhase(notify: Boolean) {
        val cfg = store.config.first()
        val st = store.state.first()

        val (nextPhase, nextCycle) = when (st.phase) {
            PomodoroPhase.FOCUS -> {
                if (st.cycle >= cfg.cyclesUntilLong) PomodoroPhase.LONG to st.cycle
                else PomodoroPhase.SHORT to st.cycle
            }
            PomodoroPhase.SHORT -> PomodoroPhase.FOCUS to (st.cycle + 1)
            PomodoroPhase.LONG -> PomodoroPhase.FOCUS to 1
        }

        val nextLeft = durationFor(nextPhase, cfg)
        val now = System.currentTimeMillis()
        val nextEndsAt = if (st.running) now + nextLeft else 0L

        store.saveState(
            PomodoroState(
                phase = nextPhase,
                running = st.running,
                endsAtMs = nextEndsAt,
                leftMs = nextLeft,
                cycle = nextCycle,
            ),
        )

        if (st.running) {
            notifier.showPomodoroOngoing("Pomodoro · ${nextPhase.label}", nextEndsAt)
        } else {
            notifier.cancelPomodoroOngoing()
        }

        if (notify) {
            notifier.showPomodoroPhaseAlert(
                title = "Pomodoro: ${nextPhase.label}",
                message = if (nextPhase == PomodoroPhase.FOCUS) "Hora de focar!" else "Hora de descansar!",
            )
        }

        // Pausas do Pomodoro contam como descanso e reiniciam olhos e alongamento
        if (nextPhase == PomodoroPhase.SHORT || nextPhase == PomodoroPhase.LONG) {
            resetHealthRemindersOnBreak()
        }
    }

    private suspend fun resetHealthRemindersOnBreak() {
        listOf("eyes", "stretch").forEach { id ->
            val r = dao.getById(id) ?: return@forEach
            if (r.enabled) {
                val nextAt = scheduler.schedule(r)
                dao.update(r.copy(nextTriggerAt = nextAt))
            }
        }
    }

    private fun durationFor(phase: PomodoroPhase, cfg: PomodoroConfig): Long = when (phase) {
        PomodoroPhase.FOCUS -> cfg.focusMin * 60_000L
        PomodoroPhase.SHORT -> cfg.shortBreakMin * 60_000L
        PomodoroPhase.LONG -> cfg.longBreakMin * 60_000L
    }
}
