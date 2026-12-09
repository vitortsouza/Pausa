package com.pausa.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pausa.app.data.Reminder
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showNewDialog by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(Icons.Default.Add, contentDescription = "Novo lembrete")
            }
        },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Pausa", fontWeight = FontWeight.Bold)
                        Text(
                            text = "${state.todayDoneCount} pausas concluídas hoje",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    TextButton(onClick = viewModel::toggleAllPaused) {
                        Text(if (state.allPaused) "Retomar tudo" else "Pausar tudo")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(state.reminders, key = { it.id }) { reminder ->
                ReminderCard(
                    reminder = reminder,
                    nowMs = state.nowMs,
                    allPaused = state.allPaused,
                    onToggle = { enabled -> viewModel.toggleReminder(reminder, enabled) },
                    onIntervalChange = { mins -> viewModel.updateInterval(reminder, mins) },
                    onDelete = if (!reminder.builtin) {
                        { viewModel.deleteCustomReminder(reminder.id) }
                    } else null,
                )
            }
        }
    }

    if (showNewDialog) {
        NewReminderDialog(
            onDismiss = { showNewDialog = false },
            onCreate = { emoji, title, message, interval ->
                viewModel.addCustomReminder(emoji, title, message, interval)
                showNewDialog = false
            },
        )
    }
}

@Composable
private fun ReminderCard(
    reminder: Reminder,
    nowMs: Long,
    allPaused: Boolean,
    onToggle: (Boolean) -> Unit,
    onIntervalChange: (Int) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var editing by remember { mutableStateOf(false) }

    val totalMs = reminder.intervalMinutes * 60_000L
    val remainingMs = if (reminder.enabled && !allPaused && reminder.nextTriggerAt > nowMs) {
        reminder.nextTriggerAt - nowMs
    } else {
        0L
    }
    val progress = if (totalMs > 0 && reminder.enabled && !allPaused) {
        (1f - remainingMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Card(
        onClick = { editing = !editing },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(48.dp)) {
                    CircularProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxSize(),
                        color = Color(reminder.color),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeWidth = 4.dp,
                    )
                    Text(reminder.emoji, fontSize = 20.sp)
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(reminder.title, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = when {
                            allPaused -> "Tudo pausado"
                            !reminder.enabled -> "Desativado · a cada ${formatMinutes(reminder.intervalMinutes)}"
                            else -> "Em ${formatCountdown(remainingMs)} · a cada ${formatMinutes(reminder.intervalMinutes)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Excluir")
                    }
                }
                Switch(
                    checked = reminder.enabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.primary,
                        checkedTrackColor = MaterialTheme.colorScheme.primaryContainer,
                        uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                )
            }

            if (editing) {
                Spacer(modifier = Modifier.height(12.dp))
                Slider(
                    value = reminder.intervalMinutes.toFloat(),
                    onValueChange = { onIntervalChange(it.roundToInt()) },
                    valueRange = 1f..480f,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(20, 45, 60, 90).forEach { preset ->
                        FilterChip(
                            selected = reminder.intervalMinutes == preset,
                            onClick = { onIntervalChange(preset) },
                            label = { Text(formatMinutes(preset)) },
                        )
                    }
                }
            }
        }
    }
}

private fun formatMinutes(minutes: Int): String = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60}h"
    else -> "${minutes / 60}h${minutes % 60}"
}

private fun formatCountdown(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60
    val sec = totalSec % 60
    return "%02d:%02d".format(min, sec)
}
