package com.pausa.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.pomodoroStore by preferencesDataStore(name = "pausa_pomodoro")

enum class PomodoroPhase(val label: String) {
    FOCUS("Foco"),
    SHORT("Pausa curta"),
    LONG("Pausa longa"),
}

data class PomodoroConfig(
    val focusMin: Int = 25,
    val shortBreakMin: Int = 5,
    val longBreakMin: Int = 15,
    val cyclesUntilLong: Int = 4,
)

data class PomodoroState(
    val phase: PomodoroPhase = PomodoroPhase.FOCUS,
    val running: Boolean = false,
    val endsAtMs: Long = 0L,
    val leftMs: Long = 25 * 60_000L,
    val cycle: Int = 1,
)

@Singleton
class PomodoroDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val FOCUS_MIN = intPreferencesKey("focus_min")
        val SHORT_MIN = intPreferencesKey("short_min")
        val LONG_MIN = intPreferencesKey("long_min")
        val CYCLES = intPreferencesKey("cycles")

        val PHASE = stringPreferencesKey("phase")
        val RUNNING = booleanPreferencesKey("running")
        val ENDS_AT = longPreferencesKey("ends_at")
        val LEFT_MS = longPreferencesKey("left_ms")
        val CYCLE = intPreferencesKey("cycle")
    }

    val config: Flow<PomodoroConfig> = context.pomodoroStore.data.map { p ->
        PomodoroConfig(
            focusMin = p[Keys.FOCUS_MIN] ?: 25,
            shortBreakMin = p[Keys.SHORT_MIN] ?: 5,
            longBreakMin = p[Keys.LONG_MIN] ?: 15,
            cyclesUntilLong = p[Keys.CYCLES] ?: 4,
        )
    }

    val state: Flow<PomodoroState> = context.pomodoroStore.data.map { p ->
        val focusMin = p[Keys.FOCUS_MIN] ?: 25
        val phase = runCatching {
            PomodoroPhase.valueOf(p[Keys.PHASE] ?: PomodoroPhase.FOCUS.name)
        }.getOrDefault(PomodoroPhase.FOCUS)

        PomodoroState(
            phase = phase,
            running = p[Keys.RUNNING] ?: false,
            endsAtMs = p[Keys.ENDS_AT] ?: 0L,
            leftMs = p[Keys.LEFT_MS] ?: (focusMin * 60_000L),
            cycle = p[Keys.CYCLE] ?: 1,
        )
    }

    suspend fun saveConfig(config: PomodoroConfig) {
        context.pomodoroStore.edit { p ->
            p[Keys.FOCUS_MIN] = config.focusMin
            p[Keys.SHORT_MIN] = config.shortBreakMin
            p[Keys.LONG_MIN] = config.longBreakMin
            p[Keys.CYCLES] = config.cyclesUntilLong
        }
    }

    suspend fun saveState(state: PomodoroState) {
        context.pomodoroStore.edit { p ->
            p[Keys.PHASE] = state.phase.name
            p[Keys.RUNNING] = state.running
            p[Keys.ENDS_AT] = state.endsAtMs
            p[Keys.LEFT_MS] = state.leftMs
            p[Keys.CYCLE] = state.cycle
        }
    }
}
