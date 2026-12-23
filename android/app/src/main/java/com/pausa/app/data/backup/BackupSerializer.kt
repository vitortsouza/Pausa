package com.pausa.app.data.backup

import com.pausa.app.data.AppSettings
import com.pausa.app.data.PauseAction
import com.pausa.app.data.PauseLog
import com.pausa.app.data.PomodoroConfig
import com.pausa.app.data.Reminder
import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
    val schemaVersion: Int = BackupSerializer.SCHEMA_VERSION,
    val updatedAtUtcMs: Long = System.currentTimeMillis(),
    val reminders: List<Reminder>,
    val settings: AppSettings,
    val pomodoroConfig: PomodoroConfig,
    val logs: List<PauseLog> = emptyList(),
)

object BackupSerializer {

    /** v2 adds pause history (logs). v1 backups remain readable. */
    const val SCHEMA_VERSION = 2
    private const val MIN_SCHEMA_VERSION = 1
    private val BUILTIN_IDS = setOf("eyes", "water", "stretch")
    private val ID_REGEX = Regex("^[A-Za-z0-9_-]{1,64}$")
    private const val MAX_LOGS = 5000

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
            put(
                "logs",
                JSONArray().apply {
                    payload.logs.forEach { l ->
                        put(
                            JSONObject().apply {
                                put("reminderId", l.reminderId)
                                put("atEpochMs", l.atEpochMs)
                                put("action", l.action.name)
                            },
                        )
                    }
                },
            )
        }
        return root.toString(2)
    }

    /** Parses and validates a backup. Throws [IllegalArgumentException] with a readable message. */
    fun fromJson(json: String): BackupPayload {
        if (json.isBlank()) throw IllegalArgumentException("Backup vazio")
        val root = try {
            JSONObject(json)
        } catch (e: Exception) {
            throw IllegalArgumentException("Backup inválido: JSON malformado")
        }
        val version = root.optInt("schemaVersion", -1)
        if (version < MIN_SCHEMA_VERSION || version > SCHEMA_VERSION) {
            throw IllegalArgumentException("Versão de backup não suportada: $version")
        }
        val remindersArr = root.optJSONArray("reminders")
            ?: throw IllegalArgumentException("Backup inválido: lista de lembretes ausente")
        val reminders = buildList {
            for (i in 0 until remindersArr.length()) {
                val o = remindersArr.optJSONObject(i) ?: continue
                val id = o.optString("id").takeIf { ID_REGEX.matches(it) }
                    ?: throw IllegalArgumentException("Backup inválido: lembrete com id inválido")
                val title = o.optString("title").trim().take(80)
                if (title.isBlank()) throw IllegalArgumentException("Backup inválido: lembrete sem nome")
                add(
                    Reminder(
                        id = id,
                        // Never let an imported file turn a built-in reminder into a deletable one.
                        builtin = id in BUILTIN_IDS || o.optBoolean("builtin", false),
                        emoji = o.optString("emoji", "⏰").take(8),
                        color = o.optInt("color", 0xFF8B5CF6.toInt()),
                        title = title,
                        message = o.optString("message", "").take(200),
                        intervalMinutes = o.optInt("intervalMinutes", 20).coerceIn(1, 480),
                        enabled = o.optBoolean("enabled", true),
                        sound = o.optBoolean("sound", true),
                        vibrate = o.optBoolean("vibrate", true),
                        nextTriggerAt = 0L,
                    ),
                )
            }
        }
        if (reminders.isEmpty()) throw IllegalArgumentException("Backup inválido: nenhum lembrete")

        val logsArr = root.optJSONArray("logs")
        val logs = buildList {
            if (logsArr != null) {
                for (i in 0 until minOf(logsArr.length(), MAX_LOGS)) {
                    val o = logsArr.optJSONObject(i) ?: continue
                    val reminderId = o.optString("reminderId").takeIf { ID_REGEX.matches(it) } ?: continue
                    val at = o.optLong("atEpochMs", 0L)
                    if (at <= 0L) continue
                    val action = runCatching { PauseAction.valueOf(o.optString("action")) }
                        .getOrDefault(PauseAction.DONE)
                    add(PauseLog(id = 0L, reminderId = reminderId, atEpochMs = at, action = action))
                }
            }
        }

        val s = root.optJSONObject("settings") ?: JSONObject()
        val p = root.optJSONObject("pomodoroConfig") ?: JSONObject()
        return BackupPayload(
            schemaVersion = version,
            updatedAtUtcMs = root.optLong("updatedAtUtcMs", 0L),
            reminders = reminders,
            settings = AppSettings(
                allPaused = s.optBoolean("allPaused", false),
                quietEnabled = s.optBoolean("quietEnabled", true),
                quietFromHour = s.optInt("quietFromHour", 22).coerceIn(0, 23),
                quietUntilHour = s.optInt("quietUntilHour", 7).coerceIn(0, 23),
                soundEnabled = s.optBoolean("soundEnabled", true),
                vibrateEnabled = s.optBoolean("vibrateEnabled", true),
                primaryColorIndex = s.optInt("primaryColorIndex", 0).coerceIn(0, 5),
                appIconIndex = s.optInt("appIconIndex", 0).coerceIn(0, 5),
                onboardingDone = true,
            ),
            pomodoroConfig = PomodoroConfig(
                focusMin = p.optInt("focusMin", 25).coerceIn(1, 120),
                shortBreakMin = p.optInt("shortBreakMin", 5).coerceIn(1, 60),
                longBreakMin = p.optInt("longBreakMin", 15).coerceIn(1, 90),
                cyclesUntilLong = p.optInt("cyclesUntilLong", 4).coerceIn(2, 8),
            ),
            logs = logs,
        )
    }
}
