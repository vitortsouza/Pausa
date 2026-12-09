package com.pausa.app.ui.settings

import android.os.Build
import android.provider.Settings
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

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
    var syncUrl by remember { mutableStateOf(settings.syncWorkerUrl) }
    var syncEmail by remember { mutableStateOf("") }
    var syncPassword by remember { mutableStateOf("") }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val json = viewModel.exportBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
            }.onSuccess { message = "Backup exportado" }
                .onFailure { message = "Falha ao exportar: ${it.message}" }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                val ok = viewModel.importBackupJson(text)
                if (!ok) error("import failed")
            }.onSuccess { message = "Backup importado" }
                .onFailure { message = "Falha ao importar: ${it.message}" }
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
                Text("Início: ${settings.quietFromHour}h", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = settings.quietFromHour.toFloat(),
                    onValueChange = { viewModel.setQuietHours(it.toInt(), settings.quietUntilHour) },
                    valueRange = 0f..23f,
                    steps = 22,
                )
                Text("Fim: ${settings.quietUntilHour}h", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = settings.quietUntilHour.toFloat(),
                    onValueChange = { viewModel.setQuietHours(settings.quietFromHour, it.toInt()) },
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
            Text("Ícone do app", style = MaterialTheme.typography.bodySmall)
            val iconLabels = (1..6).map { "Opção $it" }
            Text("Ícone selecionado: Opção ${settings.appIconIndex + 1}", style = MaterialTheme.typography.bodySmall)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    iconLabels.take(3).forEachIndexed { idx, label ->
                        FilterChip(
                            selected = settings.appIconIndex == idx,
                            onClick = { viewModel.setAppIconIndex(idx); applyAppIcon(context, idx) },
                            label = { Text(label) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    iconLabels.drop(3).forEachIndexed { idx, label ->
                        val i = idx + 3
                        FilterChip(
                            selected = settings.appIconIndex == i,
                            onClick = { viewModel.setAppIconIndex(i); applyAppIcon(context, i) },
                            label = { Text(label) },
                        )
                    }
                }
            }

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
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = syncEmail,
                onValueChange = { syncEmail = it },
                label = { Text("Email") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = syncPassword,
                onValueChange = { syncPassword = it },
                label = { Text("Senha") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    scope.launch {
                        viewModel.setSyncWorkerUrl(syncUrl.trim())
                        syncMessage = viewModel.syncRegister(syncEmail.trim(), syncPassword)
                    }
                }) { Text("Criar conta") }
                OutlinedButton(onClick = {
                    scope.launch {
                        viewModel.setSyncWorkerUrl(syncUrl.trim())
                        syncMessage = viewModel.syncLogin(syncEmail.trim(), syncPassword)
                    }
                }) { Text("Entrar") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { scope.launch { syncMessage = viewModel.syncUpload() } }, modifier = Modifier.weight(1f)) { Text("Enviar") }
                OutlinedButton(onClick = { scope.launch { syncMessage = viewModel.syncDownload() } }, modifier = Modifier.weight(1f)) { Text("Baixar") }
                OutlinedButton(onClick = { scope.launch { viewModel.syncLogout(); syncMessage = "Desconectado" } }, modifier = Modifier.weight(1f)) { Text("Sair") }
            }
            syncMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            Text("Token: ${if (settings.syncToken != null) "conectado" else "desconectado"}", style = MaterialTheme.typography.bodySmall)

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
            colors = androidx.compose.material3.SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.primary,
                checkedTrackColor = MaterialTheme.colorScheme.primaryContainer,
            ),
        )
    }
}

fun applyAppIcon(context: android.content.Context, index: Int) {
    val pm = context.packageManager
    val pkg = context.packageName
    for (i in 0..5) {
        val cn = ComponentName(pkg, "$pkg.Launcher$i")
        val state = if (i == index) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        pm.setComponentEnabledSetting(cn, state, PackageManager.DONT_KILL_APP)
    }
}
