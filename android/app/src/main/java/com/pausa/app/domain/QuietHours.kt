package com.pausa.app.domain

import java.time.Instant
import java.time.ZoneId

/** Single source of truth for quiet-hours logic (used by receivers and tests). */
object QuietHours {

    fun isWithin(hour: Int, from: Int, until: Int): Boolean =
        if (from < until) {
            hour in from until until
        } else {
            hour >= from || hour < until
        }

    fun isQuiet(
        epochMs: Long,
        enabled: Boolean,
        fromHour: Int,
        untilHour: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Boolean {
        if (!enabled) return false
        val hour = Instant.ofEpochMilli(epochMs).atZone(zone).hour
        return isWithin(hour, fromHour, untilHour)
    }
}
