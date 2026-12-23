package com.pausa.app.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var syncMessage by remember { mutableStateOf<String?>(null) }
    var syncOk by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var syncUrl by remember(settings.syncWorkerUrl) { mutableStateOf(settings.syncWorkerUrl) }
    var syncEmail by remember { mutableStateOf("") }
    var syncPassword by remember { mutableStateOf("") }
    var quietFrom by remember { mutableFloatStateOf(settings.quietFromHour.toFloat()) }
    var quietUntil by remember { mutableFloatStateOf(settings.quietUntilHour.toFloat()) }
    LaunchedEffect(settings.quietFromHour) { quietFrom = settings.quietFromHour.toFloat() }
    LaunchedEffect(settings.quietUntilHour) { quietUntil = settings.quietUntilHour.toFloat() }

    fun runSync(block: suspend () -> SyncOutcome) {
        if (busy) return
        scope.launch {
            busy = true
            try {
                val outcome = block()
                syncOk = outcome.ok
                syncMessage = outcome.message
            } finally {
                busy = false
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val json = viewModel.exportBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                    ?: error("não foi possível abrir o arquivo")
            }.onSuccess { message = "Backup exportado" }
                .onFailure { message = "Falha ao exportar: ${it.message}" }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("não foi possível ler o arquivo")
            }.getOrElse {
                message = "Falha ao importar: ${it.message}"
                return@launch
            }
            val error = viewModel.importBackupJsonChecked(text)
            message = if (error == null) "Backup importado" else "Falha ao importar: $error"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Ajustes", fontWeight = FontWeight.Bold) })
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingToggleRow(
                title = "Som nas notificações",
                checked = settings.soundEnabled,
                onCheckedChange = viewModel::setSoundEnabled,
            )
            SettingToggleRow(
                title = "Vibração",
                checked = settings.vibrateEnabled,
                onCheckedChange = viewModel::setVibrateEnabled,
            )
            SettingToggleRow(
                title = "Horário silencioso (${settings.quietFromHour}h–${settings.quietUntilHour}h)",
                checked = settings.quietEnabled,
                onCheckedChange = viewModel::setQuietEnabled,
            )

            if (settings.quietEnabled) {
                Text("Início: ${quietFrom.toInt()}h", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = quietFrom,
                    onValueChange = { quietFrom = it },
                    onValueChangeFinished = { viewModel.setQuietHours(quietFrom.toInt(), settings.quietUntilHour) },
                    valueRange = 0f..23f,
                    steps = 22,
                )
                Text("Fim: ${quietUntil.toInt()}h", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = quietUntil,
                    onValueChange = { quietUntil = it },
                    onValueChangeFinished = { viewModel.setQuietHours(settings.quietFromHour, quietUntil.toInt()) },
                    valueRange = 0f..23f,
                    steps = 22,
                )
            }

            Text("Aparência", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text("Cor primária", style = MaterialTheme.typography.bodySmall)
            val colorNames = listOf("Verde", "Azul", "Roxo", "Laranja", "Rosa", "Ciano")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    colorNames.take(3).forEachIndexed { idx, name ->
                        FilterChip(
                            selected = settings.primaryColorIndex == idx,
                            onClick = { viewModel.setPrimaryColorIndex(idx) },
                            label = { Text(name) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    colorNames.drop(3).forEachIndexed { idx, name ->
                        val i = idx + 3
                        FilterChip(
                            selected = settings.primaryColorIndex == i,
                            onClick = { viewModel.setPrimaryColorIndex(i) },
                            label = { Text(name) },
                        )
                    }
                }
            }
            Text("Cor selecionada: ${colorNames.getOrElse(settings.primaryColorIndex) { colorNames[0] }}", style = MaterialTheme.typography.bodySmall)
            HorizontalDivider()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                OutlinedButton(
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                data = Uri.parse("package:${context.packageName}")
                            },
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Permissão de alarme exato")
                }
            }

            OutlinedButton(
                onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        },
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Configurar notificações do sistema")
            }

            Text("Sincronização na nuvem", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = syncUrl,
                onValueChange = { syncUrl = it },
                label = { Text("URL do Worker") },
                singleLine = true,
                enabled = !busy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = syncEmail,
                onValueChange = { syncEmail = it },
                label = { Text("Email") },
                singleLine = true,
                enabled = !busy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = syncPassword,
                onValueChange = { syncPassword = it },
                label = { Text("Senha (mínimo 8 caracteres)") },
                singleLine = true,
                enabled = !busy,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    enabled = !busy,
                    onClick = {
                        runSync {
                            viewModel.setSyncWorkerUrl(syncUrl.trim())
                            viewModel.syncRegister(syncEmail.trim(), syncPassword)
                        }
                    },
                ) { Text("Criar conta") }
                OutlinedButton(
                    enabled = !busy,
                    onClick = {
                        runSync {
                            viewModel.setSyncWorkerUrl(syncUrl.trim())
                            viewModel.syncLogin(syncEmail.trim(), syncPassword)
                        }
                    },
                ) { Text("Entrar") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    enabled = !busy,
                    onClick = { runSync { viewModel.syncUpload() } },
                    modifier = Modifier.weight(1f),
                ) { Text("Enviar") }
                OutlinedButton(
                    enabled = !busy,
                    onClick = { runSync { viewModel.syncDownload() } },
                    modifier = Modifier.weight(1f),
                ) { Text("Baixar") }
                OutlinedButton(
                    enabled = !busy,
                    onClick = {
                        runSync {
                            viewModel.syncLogout()
                            SyncOutcome(true, "Desconectado")
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Sair") }
            }
            if (busy) {
                Text("Aguarde…", style = MaterialTheme.typography.bodySmall)
            }
            syncMessage?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (syncOk) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            }
            Text(
                "Token: ${if (settings.syncToken != null) "conectado" else "desconectado"}",
                style = MaterialTheme.typography.bodySmall,
            )
            if (settings.lastSyncEpochMs > 0L) {
                Text(
                    "Último sync: ${DateFormat.getDateTimeInstance().format(Date(settings.lastSyncEpochMs))}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            OutlinedButton(
                onClick = { exportLauncher.launch("pausa-backup.json") },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Exportar backup (JSON)")
            }
            OutlinedButton(
                onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Importar backup (JSON)")
            }
            message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

            OutlinedButton(
                onClick = viewModel::restoreDefaults,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Restaurar intervalos padrão (20 / 60 / 90 min)")
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
        )
    }
}
