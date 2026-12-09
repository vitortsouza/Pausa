package com.pausa.app.data.backup

import com.pausa.app.data.AppSettings
import com.pausa.app.data.PomodoroConfig
import com.pausa.app.data.Reminder
import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
    val schemaVersion: Int = 1,
    val updatedAtUtcMs: Long = System.currentTimeMillis(),
    val reminders: List<Reminder>,
    val settings: AppSettings,
    val pomodoroConfig: PomodoroConfig,
)

object BackupSerializer {

    fun toJson(payload: BackupPayload): String {
        val root = JSONObject().apply {
            put("schemaVersion", payload.schemaVersion)
            put("updatedAtUtcMs", payload.updatedAtUtcMs)
            put(
                "reminders",
                JSONArray().apply {
                    payload.reminders.forEach { r ->
                        put(
                            JSONObject().apply {
                                put("id", r.id)
                                put("builtin", r.builtin)
                                put("emoji", r.emoji)
                                put("color", r.color)
                                put("title", r.title)
                                put("message", r.message)
                                put("intervalMinutes", r.intervalMinutes)
                                put("enabled", r.enabled)
                                put("sound", r.sound)
                                put("vibrate", r.vibrate)
                            },
                        )
                    }
                },
            )
            put(
                "settings",
                JSONObject().apply {
                    put("allPaused", payload.settings.allPaused)
                    put("quietEnabled", payload.settings.quietEnabled)
                    put("quietFromHour", payload.settings.quietFromHour)
                    put("quietUntilHour", payload.settings.quietUntilHour)
                    put("soundEnabled", payload.settings.soundEnabled)
                    put("vibrateEnabled", payload.settings.vibrateEnabled)
                    put("primaryColorIndex", payload.settings.primaryColorIndex)
                    put("appIconIndex", payload.settings.appIconIndex)
                },
            )
            put(
                "pomodoroConfig",
                JSONObject().apply {
                    put("focusMin", payload.pomodoroConfig.focusMin)
                    put("shortBreakMin", payload.pomodoroConfig.shortBreakMin)
                    put("longBreakMin", payload.pomodoroConfig.longBreakMin)
                    put("cyclesUntilLong", payload.pomodoroConfig.cyclesUntilLong)
                },
            )
        }
        return root.toString(2)
    }

    fun fromJson(json: String): BackupPayload {
        val root = JSONObject(json)
        val remindersArr = root.getJSONArray("reminders")
        val reminders = buildList {
            for (i in 0 until remindersArr.length()) {
                val o = remindersArr.getJSONObject(i)
                add(
                    Reminder(
                        id = o.getString("id"),
                        builtin = o.optBoolean("builtin", false),
                        emoji = o.optString("emoji", "⏰"),
                        color = o.optInt("color", 0xFF8B5CF6.toInt()),
                        title = o.getString("title"),
                        message = o.optString("message", ""),
                        intervalMinutes = o.getInt("intervalMinutes").coerceIn(1, 480),
                        enabled = o.optBoolean("enabled", true),
                        sound = o.optBoolean("sound", true),
                        vibrate = o.optBoolean("vibrate", true),
                    ),
                )
            }
        }
        val s = root.getJSONObject("settings")
        val p = root.getJSONObject("pomodoroConfig")
        return BackupPayload(
            schemaVersion = root.optInt("schemaVersion", 1),
            updatedAtUtcMs = root.optLong("updatedAtUtcMs", System.currentTimeMillis()),
            reminders = reminders,
            settings = AppSettings(
                allPaused = s.optBoolean("allPaused", false),
                quietEnabled = s.optBoolean("quietEnabled", true),
                quietFromHour = s.optInt("quietFromHour", 22),
                quietUntilHour = s.optInt("quietUntilHour", 7),
                soundEnabled = s.optBoolean("soundEnabled", true),
                vibrateEnabled = s.optBoolean("vibrateEnabled", true),
                primaryColorIndex = s.optInt("primaryColorIndex", 0),
                appIconIndex = s.optInt("appIconIndex", 0),
                onboardingDone = true,
            ),
            pomodoroConfig = PomodoroConfig(
                focusMin = p.optInt("focusMin", 25),
                shortBreakMin = p.optInt("shortBreakMin", 5),
                longBreakMin = p.optInt("longBreakMin", 15),
                cyclesUntilLong = p.optInt("cyclesUntilLong", 4),
            ),
        )
    }
}
