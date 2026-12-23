package com.pausa.app

import com.pausa.app.data.PomodoroConfig
import com.pausa.app.data.PomodoroPhase
import com.pausa.app.domain.PomodoroRules
import com.pausa.app.domain.QuietHours
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderLogicTest {

    @Test
    fun quietHours_overnightWindow_worksCorrectly() {
        assertTrue(QuietHours.isWithin(hour = 22, from = 22, until = 7))
        assertTrue(QuietHours.isWithin(hour = 3, from = 22, until = 7))
        assertFalse(QuietHours.isWithin(hour = 7, from = 22, until = 7))
        assertFalse(QuietHours.isWithin(hour = 14, from = 22, until = 7))
    }

    @Test
    fun quietHours_sameDayWindow_worksCorrectly() {
        assertTrue(QuietHours.isWithin(hour = 12, from = 12, until = 14))
        assertFalse(QuietHours.isWithin(hour = 14, from = 12, until = 14))
    }

    @Test
    fun quietHours_disabled_neverQuiet() {
        assertFalse(QuietHours.isQuiet(0L, enabled = false, fromHour = 0, untilHour = 23))
    }

    @Test
    fun pomodoro_focusCycle_switchesToShortThenLong() {
        val cfg = PomodoroConfig(focusMin = 25, shortBreakMin = 5, longBreakMin = 15, cyclesUntilLong = 4)

        assertEquals(PomodoroPhase.SHORT to 1, PomodoroRules.next(PomodoroPhase.FOCUS, 1, cfg))
        assertEquals(PomodoroPhase.SHORT to 3, PomodoroRules.next(PomodoroPhase.FOCUS, 3, cfg))
        assertEquals(PomodoroPhase.LONG to 4, PomodoroRules.next(PomodoroPhase.FOCUS, 4, cfg))
        assertEquals(PomodoroPhase.FOCUS to 2, PomodoroRules.next(PomodoroPhase.SHORT, 1, cfg))
        assertEquals(PomodoroPhase.FOCUS to 1, PomodoroRules.next(PomodoroPhase.LONG, 4, cfg))
    }

    @Test
    fun pomodoro_durations_matchConfig() {
        val cfg = PomodoroConfig(focusMin = 50, shortBreakMin = 10, longBreakMin = 20)
        assertEquals(50 * 60_000L, PomodoroRules.durationMs(PomodoroPhase.FOCUS, cfg))
        assertEquals(10 * 60_000L, PomodoroRules.durationMs(PomodoroPhase.SHORT, cfg))
        assertEquals(20 * 60_000L, PomodoroRules.durationMs(PomodoroPhase.LONG, cfg))
    }
}
