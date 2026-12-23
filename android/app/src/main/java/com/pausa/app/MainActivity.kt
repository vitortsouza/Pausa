package com.pausa.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pausa.app.ui.home.HomeScreen
import com.pausa.app.ui.onboarding.OnboardingScreen
import com.pausa.app.ui.pomodoro.PomodoroScreen
import com.pausa.app.ui.settings.SettingsScreen
import com.pausa.app.ui.settings.SettingsViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settingsVm: SettingsViewModel = hiltViewModel()
            val settings by settingsVm.settings.collectAsStateWithLifecycle()
            val dark = isSystemInDarkTheme()
            val primaryColors = listOf(
                Color(0xFF10B981), Color(0xFF0EA5E9), Color(0xFF8B5CF6),
                Color(0xFFF59E0B), Color(0xFFEC4899), Color(0xFF06B6D4),
            )
            val primary = primaryColors.getOrElse(settings.primaryColorIndex) { primaryColors[0] }
            val colorScheme = if (dark) darkColorScheme(primary = primary) else lightColorScheme(primary = primary)
            MaterialTheme(colorScheme = colorScheme) {
                if (!settings.onboardingDone) {
                    OnboardingScreen(onFinish = settingsVm::completeOnboarding)
                } else {
                    var tab by remember { mutableIntStateOf(0) }
                    Scaffold(
                        bottomBar = {
                            NavigationBar {
                                NavigationBarItem(
                                    selected = tab == 0,
                                    onClick = { tab = 0 },
                                    icon = { Icon(Icons.Default.Home, contentDescription = null) },
                                    label = { Text(stringResource(R.string.nav_home)) },
                                )
                                NavigationBarItem(
                                    selected = tab == 1,
                                    onClick = { tab = 1 },
                                    icon = { Icon(Icons.Default.Timer, contentDescription = null) },
                                    label = { Text(stringResource(R.string.nav_pomodoro)) },
                                )
                                NavigationBarItem(
                                    selected = tab == 2,
                                    onClick = { tab = 2 },
                                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                    label = { Text(stringResource(R.string.nav_settings)) },
                                )
                            }
                        },
                    ) { padding ->
                        Box(modifier = Modifier.padding(padding)) {
                            when (tab) {
                                0 -> HomeScreen()
                                1 -> PomodoroScreen()
                                else -> SettingsScreen()
                            }
                        }
                    }
                }
            }
        }
    }
}
