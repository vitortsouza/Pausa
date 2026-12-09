package com.pausa.app.platform

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.pausa.app.data.SettingsDataStore
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class PausaTileService : TileService() {

    @Inject lateinit var settingsStore: SettingsDataStore

    override fun onStartListening() {
        CoroutineScope(Dispatchers.IO).launch {
            val paused = settingsStore.settings.first().allPaused
            qsTile?.apply {
                state = if (paused) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
                label = if (paused) "Pausa (Pausado)" else "Pausa (Ativo)"
                updateTile()
            }
        }
    }

    override fun onClick() {
        CoroutineScope(Dispatchers.IO).launch {
            val paused = settingsStore.settings.first().allPaused
            settingsStore.setAllPaused(!paused)
            qsTile?.apply {
                state = if (!paused) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
                label = if (!paused) "Pausa (Pausado)" else "Pausa (Ativo)"
                updateTile()
            }
        }
    }
}
