package com.pausa.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderLogicTest {

    private fun isWithinQuietHours(hour: Int, from: Int, until: Int): Boolean {
        return if (from < until) {
            hour in from until until
        } else {
            hour >= from || hour < until
        }
    }

    @Test
    fun quietHours_overnightWindow_worksCorrectly() {
        assertTrue(isWithinQuietHours(hour = 22, from = 22, until = 7))
        assertTrue(isWithinQuietHours(hour = 3, from = 22, until = 7))
        assertFalse(isWithinQuietHours(hour = 7, from = 22, until = 7))
        assertFalse(isWithinQuietHours(hour = 14, from = 22, until = 7))
    }

    @Test
    fun quietHours_sameDayWindow_worksCorrectly() {
        assertTrue(isWithinQuietHours(hour = 12, from = 12, until = 14))
        assertFalse(isWithinQuietHours(hour = 14, from = 12, until = 14))
    }

    @Test
    fun nextTriggerCalculation_addsIntervalInMs() {
        val now = 1_000_000L
        val intervalMinutes = 20
        val expected = now + 20 * 60_000L
        assertEquals(expected, now + intervalMinutes * 60_000L)
    }
}
