# Pausa — App Android

App leve de lembretes de saúde (olhos, água, alongamento, personalizados e Pomodoro) com arquitetura offline-first em **Kotlin + Jetpack Compose + Material 3 + Hilt + Room + DataStore + AlarmManager**.

## Estrutura do Projeto

- `android/app/src/main/java/com/pausa/app/`
  - `data/`: `PausaDatabase`, `ReminderDao`, `ReminderEntity` (`Reminder`, `PauseLog`), `SettingsDataStore`, `PomodoroDataStore`
  - `data/backup/`: `BackupSerializer` (JSON `schemaVersion: 1`), `CloudflareSyncClient`, `WeeklyBackupWorker` (`WorkManager`)
  - `di/`: `AppModule` (Hilt)
  - `platform/`: `ReminderScheduler` (`AlarmManager`), `ReminderReceiver`, `NotificationActionReceiver`, `BootReceiver`, `NotificationHelper`, `PausaTileService` (Quick Settings), `PausaWidgetProvider` (Widget)
  - `ui/`: `home/` (`HomeScreen`, `HomeViewModel`, `NewReminderDialog`), `pomodoro/` (`PomodoroScreen`, `PomodoroViewModel`), `settings/` (`SettingsScreen`, `SettingsViewModel`), `onboarding/` (`OnboardingScreen`)
- `cloudflare-worker/`: `worker.js` e `schema.sql` (D1) para o modo de sincronização com Worker próprio.

## Como Rodar
1. Abra a pasta `android/` no **Android Studio** (JDK 17, `minSdk 26`, `targetSdk 35`).
2. Sincronize o Gradle e execute em um emulador ou aparelho físico.
3. Para rodar os testes unitários: `./gradlew testDebugUnitTest`.

## Deploy do Worker Cloudflare + D1 (Opcional)
1. Crie um banco D1 na Cloudflare e execute `cloudflare-worker/schema.sql`.
2. Faça deploy de `cloudflare-worker/worker.js` vinculando o binding `DB` ao banco D1.
3. Use a URL `https://...` do Worker nas configurações de sincronização do app.

## Pendências Conhecidas / Próximos Passos
- **Compilação e testes em aparelho:** Validar build no Android Studio, testar Doze (`adb shell dumpsys deviceidle force-idle`), reboot e fabricantes agressivos (Xiaomi/Samsung/Huawei).
- **UI de Backup & Sync na `SettingsScreen`:** Conectar os botões de Exportar/Importar JSON (`CreateDocument`/`OpenDocument`), formulário de Worker URL/email/senha e fluxo OAuth do **Google Drive (`appDataFolder`)** (requer Client ID no Google Cloud Console).
- **WeeklyBackupWorker:** Implementar a leitura do token/modo salvo para disparar o upload semanal automático.
