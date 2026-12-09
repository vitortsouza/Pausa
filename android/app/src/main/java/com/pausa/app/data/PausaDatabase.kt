package com.pausa.app.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [Reminder::class, PauseLog::class],
    version = 1,
    exportSchema = false,
)
abstract class PausaDatabase : RoomDatabase() {
    abstract fun reminderDao(): ReminderDao

    companion object {
        fun defaultReminders(nowMs: Long = System.currentTimeMillis()): List<Reminder> = listOf(
            Reminder(
                id = "eyes",
                builtin = true,
                emoji = "👀",
                color = 0xFF0EA5E9.toInt(),
                title = "Descansar os olhos",
                message = "Olhe para algo a 6 metros por 20 segundos.",
                intervalMinutes = 20,
                nextTriggerAt = nowMs + 20 * 60_000L,
            ),
            Reminder(
                id = "water",
                builtin = true,
                emoji = "💧",
                color = 0xFF3B82F6.toInt(),
                title = "Beber água",
                message = "Hora de tomar um copo de água.",
                intervalMinutes = 60,
                nextTriggerAt = nowMs + 60 * 60_000L,
            ),
            Reminder(
                id = "stretch",
                builtin = true,
                emoji = "🧘",
                color = 0xFF10B981.toInt(),
                title = "Alongar",
                message = "Levante-se, estique braços, pescoço e costas.",
                intervalMinutes = 90,
                nextTriggerAt = nowMs + 90 * 60_000L,
            ),
        )
    }
}
