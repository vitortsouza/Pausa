package com.pausa.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class PauseAction {
    DONE,
    SNOOZED,
    DISMISSED
}

@Entity(tableName = "reminders")
data class Reminder(
    @PrimaryKey val id: String,
    val builtin: Boolean = false,
    val emoji: String,
    val color: Int,
    val title: String,
    val message: String,
    val intervalMinutes: Int,
    val enabled: Boolean = true,
    val nextTriggerAt: Long = 0L,
    val sound: Boolean = true,
    val vibrate: Boolean = true,
)

@Entity(
    tableName = "pause_logs",
    indices = [Index("reminderId"), Index("atEpochMs")],
)
data class PauseLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val reminderId: String,
    val atEpochMs: Long,
    val action: PauseAction,
)
