# Pausaí — App Android

App leve de lembretes de saúde (olhos, água, alongamento, personalizados e Pomodoro) com arquitetura offline-first em **Kotlin + Jetpack Compose + Material 3 + Hilt + Room + DataStore + AlarmManager**.

## Estrutura do Projeto

- `android/app/src/main/java/com/pausa/app/`
  - `data/`: `PausaDatabase`, `ReminderDao`, `ReminderEntity` (`Reminder`, `PauseLog`), `SettingsDataStore`, `PomodoroDataStore`
  - `data/backup/`: `BackupSerializer` (JSON `schemaVersion: 1`), `CloudflareSyncClient`, `WeeklyBackupWorker` (`WorkManager`)
  - `di/`: `AppModule` (Hilt)
  - `platform/`: `ReminderScheduler` (`AlarmManager`), `ReminderReceiver`, `NotificationActionReceiver`, `BootReceiver`, `NotificationHelper`, `PausaTileService` (Quick Settings), `PausaWidgetProvider` (Widget)
  - `ui/`: `home/` (`HomeScreen`, `HomeViewModel`, `NewReminderDialog`), `pomodoro/` (`PomodoroScreen`, `PomodoroViewModel`), `settings/` (`SettingsScreen`, `SettingsViewModel`), `onboarding/` (`OnboardingScreen`)
- `cloudflare-worker/`: `worker.js` e `schema.sql` (D1) para o modo de sincronização com Worker próprio.

## Sync (opcional)
Worker de referência já publicado: `https://pausa-sync.sky-rel-9ae.workers.dev` (D1 `pausa-sync`).
Health check: `GET /health`. Endpoints: `/register`, `/login`, `/backup` (GET/PUT), `/logout`.

## Como Rodar
1. Abra a pasta `android/` no **Android Studio** (JDK 17, `minSdk 26`, `targetSdk 35`).
2. Sincronize o Gradle e execute em um emulador ou aparelho físico.
3. Para rodar os testes unitários: `./gradlew testDebugUnitTest`.

### Build via WSL (sem Android Studio)
```bash
cd android
export ANDROID_HOME=/home/vitor/android-sdk
bash ./gradlew compileDebugKotlin      # compila
bash ./gradlew assembleDebug          # gera APK em app/build/outputs/apk/debug/
bash ./gradlew testDebugUnitTest      # testes
```
O wrapper delega ao Gradle 8.9 cacheado em `~/.gradle` (offline).

## Deploy do Worker Cloudflare + D1 (Opcional)
1. Crie um banco D1 na Cloudflare e execute `cloudflare-worker/schema.sql`.
2. Faça deploy de `cloudflare-worker/worker.js` vinculando o binding `DB` ao banco D1.
3. Use a URL `https://...` do Worker nas configurações de sincronização do app.

## Status (atualizado)
- Build reproduzível via WSL (`bash ./gradlew compileDebugKotlin`).
- Pomodoro usa alarme exato por fase (sobrevive ao fechamento do app).
- Som/vibração respeitam as configurações.
- Contador diário reinicia à meia-noite.
- Backup/restore JSON via SAF disponível em Ajustes.
- Horário silencioso editável em Ajustes.

## Pendências Conhecidas / Próximos Passos
- Validar em aparelho físico: Doze, reboot, fabricantes agressivos (Xiaomi/Samsung/Huawei).
- Conectar formulário de Worker URL/email/senha e fluxo OAuth do **Google Drive (`appDataFolder`)** (requer Client ID no Google Cloud Console).
- Implementar leitura do token/modo salvo no `WeeklyBackupWorker` para upload semanal automático.
- Histórico semanal e metas diárias.
- Wear OS.
