package com.pausa.app.domain

import com.pausa.app.data.PomodoroConfig
import com.pausa.app.data.PomodoroPhase
import com.pausa.app.data.PomodoroState

/** Pure Pomodoro rules shared by the ViewModel, the alarm receiver and unit tests. */
object PomodoroRules {

    fun durationMs(phase: PomodoroPhase, cfg: PomodoroConfig): Long = when (phase) {
        PomodoroPhase.FOCUS -> cfg.focusMin * 60_000L
        PomodoroPhase.SHORT -> cfg.shortBreakMin * 60_000L
        PomodoroPhase.LONG -> cfg.longBreakMin * 60_000L
    }

    /** Returns the next phase and the cycle number to store for it. */
    fun next(phase: PomodoroPhase, cycle: Int, cfg: PomodoroConfig): Pair<PomodoroPhase, Int> =
        when (phase) {
            PomodoroPhase.FOCUS ->
                if (cycle >= cfg.cyclesUntilLong) PomodoroPhase.LONG to cycle
                else PomodoroPhase.SHORT to cycle

            PomodoroPhase.SHORT -> PomodoroPhase.FOCUS to (cycle + 1)
            PomodoroPhase.LONG -> PomodoroPhase.FOCUS to 1
        }

    fun next(state: PomodoroState, cfg: PomodoroConfig): Pair<PomodoroPhase, Int> =
        next(state.phase, state.cycle, cfg)
}
