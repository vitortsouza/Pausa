package com.pausa.app.platform

import android.content.Context
import com.pausa.app.data.PomodoroDataStore
import com.pausa.app.data.PomodoroPhase
import com.pausa.app.data.PomodoroState
import com.pausa.app.data.ReminderDao
import com.pausa.app.data.SettingsDataStore
import com.pausa.app.domain.PomodoroRules
import com.pausa.app.domain.QuietHours
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Serializes phase advances triggered by both the alarm receiver and the in-app ticker.
 * Without this lock both callers could read the same state and advance two phases at once.
 */
private val advanceMutex = Mutex()

suspend fun performPhaseAdvance(
    context: Context,
    store: PomodoroDataStore,
    notifier: NotificationHelper,
    notify: Boolean,
    settingsStore: SettingsDataStore,
    dao: ReminderDao? = null,
    scheduler: ReminderScheduler? = null,
    force: Boolean = false,
): PomodoroState = advanceMutex.withLock {
    val cfg = store.config.first()
    val st = store.state.first()
    val now = System.currentTimeMillis()

    // Another caller already advanced this phase (or the timer is not due yet).
    if (!force && st.running && st.endsAtMs > now) return@withLock st

    val (nextPhase, nextCycle) = PomodoroRules.next(st, cfg)
    val nextLeft = PomodoroRules.durationMs(nextPhase, cfg)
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

    val settings = settingsStore.settings.first()
    val quiet = QuietHours.isQuiet(
        epochMs = now,
        enabled = settings.quietEnabled,
        fromHour = settings.quietFromHour,
        untilHour = settings.quietUntilHour,
    )

    if (notify && !quiet) {
        notifier.showPomodoroPhaseAlert(
            title = "Pomodoro: ${nextPhase.label}",
            message = if (nextPhase == PomodoroPhase.FOCUS) "Hora de focar!" else "Hora de descansar!",
            soundEnabled = settings.soundEnabled,
            vibrateEnabled = settings.vibrateEnabled,
        )
    }

    val isBreak = nextPhase == PomodoroPhase.SHORT || nextPhase == PomodoroPhase.LONG
    if (isBreak && !settings.allPaused && dao != null && scheduler != null) {
        (if (nextPhase == PomodoroPhase.LONG) listOf("eyes", "stretch", "water") else listOf("eyes", "stretch"))
            .forEach { id ->
                val r = dao.getById(id) ?: return@forEach
                if (r.enabled) {
                    val nextAt = scheduler.schedule(r)
                    dao.update(r.copy(nextTriggerAt = nextAt))
                }
            }
    }

    newState
}
