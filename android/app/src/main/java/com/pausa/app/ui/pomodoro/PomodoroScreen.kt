package com.pausa.app.ui.pomodoro

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pausa.app.data.PomodoroPhase

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PomodoroScreen(
    viewModel: PomodoroViewModel = hiltViewModel(),
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val st = ui.state
    val cfg = ui.config

    val totalMs = when (st.phase) {
        PomodoroPhase.FOCUS -> cfg.focusMin * 60_000L
        PomodoroPhase.SHORT -> cfg.shortBreakMin * 60_000L
        PomodoroPhase.LONG -> cfg.longBreakMin * 60_000L
    }.coerceAtLeast(1L)

    val remainingMs = if (st.running) (st.endsAtMs - ui.nowMs).coerceAtLeast(0L) else st.leftMs
    val progress = (1f - remainingMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Pomodoro", fontWeight = FontWeight.Bold) })
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = st.phase.label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "Ciclo ${st.cycle} de ${cfg.cyclesUntilLong}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(24.dp))

            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(220.dp)) {
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxSize(),
                    strokeWidth = 10.dp,
                )
                Text(
                    text = formatMmSs(remainingMs),
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = viewModel::toggleStartPause) {
                    Text(if (st.running) "Pausar" else "Iniciar")
                }
                OutlinedButton(onClick = viewModel::skipPhase) {
                    Text("Pular")
                }
                OutlinedButton(onClick = viewModel::reset) {
                    Text("Reiniciar")
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = cfg.focusMin == 25 && cfg.shortBreakMin == 5,
                    onClick = { viewModel.applyPreset(25, 5, 15) },
                    label = { Text("25 / 5") },
                )
                FilterChip(
                    selected = cfg.focusMin == 50 && cfg.shortBreakMin == 10,
                    onClick = { viewModel.applyPreset(50, 10, 20) },
                    label = { Text("50 / 10") },
                )
            }
        }
    }
}

private fun formatMmSs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) {
        java.lang.String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        java.lang.String.format(java.util.Locale.US, "%02d:%02d", m, s)
    }
}
