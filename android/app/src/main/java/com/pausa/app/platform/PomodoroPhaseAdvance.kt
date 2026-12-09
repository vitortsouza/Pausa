package com.pausa.app.platform

import android.content.Context
import com.pausa.app.data.PomodoroConfig
import com.pausa.app.data.PomodoroDataStore
import com.pausa.app.data.PomodoroPhase
import com.pausa.app.data.PomodoroState
import com.pausa.app.data.ReminderDao
import com.pausa.app.platform.ReminderScheduler
import com.pausa.app.platform.NotificationHelper
import kotlinx.coroutines.flow.first

private fun durationFor(phase: PomodoroPhase, cfg: PomodoroConfig): Long = when (phase) {
    PomodoroPhase.FOCUS -> cfg.focusMin * 60_000L
    PomodoroPhase.SHORT -> cfg.shortBreakMin * 60_000L
    PomodoroPhase.LONG -> cfg.longBreakMin * 60_000L
}

suspend fun performPhaseAdvance(
    context: Context,
    store: PomodoroDataStore,
    notifier: NotificationHelper,
    notify: Boolean,
    dao: ReminderDao? = null,
    scheduler: ReminderScheduler? = null,
): PomodoroState {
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

    val newState = PomodoroState(
        phase = nextPhase,
        running = st.running,
        endsAtMs = nextEndsAt,
        leftMs = nextLeft,
        cycle = nextCycle,
    )
    store.saveState(newState)

    if (st.running) {
        notifier.showPomodoroOngoing("Pomodoro · ${nextPhase.label}", nextEndsAt)
        PomodoroAlarm.schedule(context, nextEndsAt)
    } else {
        notifier.cancelPomodoroOngoing()
        PomodoroAlarm.cancel(context)
    }

    if (notify) {
        notifier.showPomodoroPhaseAlert(
            title = "Pomodoro: ${nextPhase.label}",
            message = if (nextPhase == PomodoroPhase.FOCUS) "Hora de focar!" else "Hora de descansar!",
        )
    }

    if ((nextPhase == PomodoroPhase.SHORT || nextPhase == PomodoroPhase.LONG) && dao != null && scheduler != null) {
        listOf("eyes", "stretch").forEach { id ->
            val r = dao.getById(id) ?: return@forEach
            if (r.enabled) {
                val nextAt = scheduler.schedule(r)
                dao.update(r.copy(nextTriggerAt = nextAt))
            }
        }
        if (nextPhase == PomodoroPhase.LONG) {
            val r = dao.getById("water")
            if (r != null && r.enabled) {
                val nextAt = scheduler.schedule(r)
                dao.update(r.copy(nextTriggerAt = nextAt))
            }
        }
    }

    return newState
}