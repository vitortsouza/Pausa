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

private val Context.dataStore by preferencesDataStore(name = "pausa_settings")

data class AppSettings(
    val allPaused: Boolean = false,
    val quietEnabled: Boolean = true,
    val quietFromHour: Int = 22,
    val quietUntilHour: Int = 7,
    val soundEnabled: Boolean = true,
    val vibrateEnabled: Boolean = true,
    val onboardingDone: Boolean = false,
    val syncWorkerUrl: String = "https://pausa-sync.sky-rel-9ae.workers.dev",
    val syncToken: String? = null,
    val lastSyncEpochMs: Long = 0L,
    val primaryColorIndex: Int = 0,
    val appIconIndex: Int = 0,
)

@Singleton
class SettingsDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val ALL_PAUSED = booleanPreferencesKey("all_paused")
        val QUIET_ENABLED = booleanPreferencesKey("quiet_enabled")
        val QUIET_FROM_HOUR = intPreferencesKey("quiet_from_hour")
        val QUIET_UNTIL_HOUR = intPreferencesKey("quiet_until_hour")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val VIBRATE_ENABLED = booleanPreferencesKey("vibrate_enabled")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val SYNC_WORKER_URL = stringPreferencesKey("sync_worker_url")
        val SYNC_TOKEN = stringPreferencesKey("sync_token")
        val LAST_SYNC = longPreferencesKey("last_sync_epoch_ms")
        val PRIMARY_COLOR_INDEX = intPreferencesKey("primary_color_index")
        val APP_ICON_INDEX = intPreferencesKey("app_icon_index")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            allPaused = prefs[Keys.ALL_PAUSED] ?: false,
            quietEnabled = prefs[Keys.QUIET_ENABLED] ?: true,
            quietFromHour = prefs[Keys.QUIET_FROM_HOUR] ?: 22,
            quietUntilHour = prefs[Keys.QUIET_UNTIL_HOUR] ?: 7,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            vibrateEnabled = prefs[Keys.VIBRATE_ENABLED] ?: true,
            onboardingDone = prefs[Keys.ONBOARDING_DONE] ?: false,
            syncWorkerUrl = prefs[Keys.SYNC_WORKER_URL] ?: "https://pausa-sync.sky-rel-9ae.workers.dev",
            syncToken = prefs[Keys.SYNC_TOKEN],
            lastSyncEpochMs = prefs[Keys.LAST_SYNC] ?: 0L,
            primaryColorIndex = prefs[Keys.PRIMARY_COLOR_INDEX] ?: 0,
            appIconIndex = prefs[Keys.APP_ICON_INDEX] ?: 0,
        )
    }

    /** Single atomic write for backup import; sync URL/token are never overwritten by backups. */
    suspend fun applyImported(s: AppSettings) {
        context.dataStore.edit { p ->
            p[Keys.ALL_PAUSED] = s.allPaused
            p[Keys.QUIET_ENABLED] = s.quietEnabled
            p[Keys.QUIET_FROM_HOUR] = s.quietFromHour.coerceIn(0, 23)
            p[Keys.QUIET_UNTIL_HOUR] = s.quietUntilHour.coerceIn(0, 23)
            p[Keys.SOUND_ENABLED] = s.soundEnabled
            p[Keys.VIBRATE_ENABLED] = s.vibrateEnabled
            p[Keys.PRIMARY_COLOR_INDEX] = s.primaryColorIndex.coerceIn(0, 5)
            p[Keys.APP_ICON_INDEX] = s.appIconIndex.coerceIn(0, 5)
        }
    }

    suspend fun setAllPaused(paused: Boolean) {
        context.dataStore.edit { it[Keys.ALL_PAUSED] = paused }
    }

    suspend fun setQuietEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.QUIET_ENABLED] = enabled }
    }

    suspend fun setQuietHours(fromHour: Int, untilHour: Int) {
        context.dataStore.edit {
            it[Keys.QUIET_FROM_HOUR] = fromHour.coerceIn(0, 23)
            it[Keys.QUIET_UNTIL_HOUR] = untilHour.coerceIn(0, 23)
        }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setVibrateEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VIBRATE_ENABLED] = enabled }
    }

    suspend fun setOnboardingDone() {
        context.dataStore.edit { it[Keys.ONBOARDING_DONE] = true }
    }

    suspend fun setSyncWorkerUrl(url: String) {
        context.dataStore.edit { it[Keys.SYNC_WORKER_URL] = url }
    }

    suspend fun setSyncToken(token: String?) {
        context.dataStore.edit {
            if (token == null) it.remove(Keys.SYNC_TOKEN) else it[Keys.SYNC_TOKEN] = token
        }
    }

    suspend fun setLastSyncAt(epochMs: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNC] = epochMs }
    }

    suspend fun setPrimaryColorIndex(index: Int) {
        context.dataStore.edit { it[Keys.PRIMARY_COLOR_INDEX] = index.coerceIn(0, 5) }
    }

    suspend fun setAppIconIndex(index: Int) {
        context.dataStore.edit { it[Keys.APP_ICON_INDEX] = index.coerceIn(0, 5) }
    }
}
