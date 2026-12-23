# Pausaí — App Android

App leve de lembretes de saúde (olhos, água, alongamento, personalizados e Pomodoro) com arquitetura offline-first em **Kotlin + Jetpack Compose + Material 3 + Hilt + Room + DataStore + WorkManager + AlarmManager**.

## Estrutura do Projeto

`android/app/src/main/java/com/pausa/app/`:

- `data/`: `PausaDatabase` (v2), `Migrations` (migração 1→2 explícita), `ReminderDao`, `ReminderEntity` (`Reminder`, `PauseLog` com índices), `SettingsDataStore`, `PomodoroDataStore`.
- `data/backup/`: `BackupSerializer` (JSON `schemaVersion: 2`, inclui histórico), `BackupCipher` (AES-GCM no cliente), `CloudflareSyncClient` (retry/backoff, 401, 409), `WeeklyBackupWorker` (backup semanal automático).
- `domain/`: `QuietHours` (regra única de horário silencioso), `PomodoroRules` (transições e durações puras).
- `di/`: `AppModule` (Hilt).
- `platform/`: `ReminderScheduler` (AlarmManager), `ReminderReceiver`, `NotificationActionReceiver`, `BootReceiver`, `NotificationHelper` (canais por tipo de som/vibração), `PausaTileService`, `PausaWidgetProvider` + `PausaWidgetUpdater` (widget dinâmico), `PomodoroAlarm`, `PomodoroPhaseAdvance` (serializado por `Mutex`), `ReminderReconcileWorker` (watchdog de 15 min).
- `ui/`: `home/` (`HomeScreen`, `HomeViewModel`, `NewReminderDialog`), `pomodoro/` (`PomodoroScreen`, `PomodoroViewModel`), `settings/` (`SettingsScreen`, `SettingsViewModel`), `onboarding/` (`OnboardingScreen`).
- `res/values/strings.xml`: textos principais (navegação e onboarding) — o restante ainda está em português no código.
- `res/values/themes.xml` + `res/values-night/themes.xml`: tema de splash claro/escuro.

## Como Rodar

1. Abra a pasta `android/` no **Android Studio** (JDK 17, `minSdk 26`, `targetSdk 35`).
2. Sincronize o Gradle e execute em um emulador ou aparelho físico.
3. Testes unitários: `./gradlew testDebugUnitTest`.

### Build via WSL (sem Android Studio)

```bash
cd android
export ANDROID_HOME=/home/vitor/android-sdk
bash ./gradlew compileDebugKotlin      # compila
bash ./gradlew assembleDebug           # gera APK em app/build/outputs/apk/debug/
bash ./gradlew testDebugUnitTest       # testes
```

O wrapper oficial (`gradlew` + `gradle/wrapper/gradle-wrapper.jar`) usa Gradle 8.9.

## Sync (opcional)

Worker de referência: `https://pausa-sync.sky-rel-9ae.workers.dev`.
Health check: `GET /health`. Endpoints: `/register`, `/login`, `/backup` (GET/PUT), `/backup/meta` (GET), `/logout`.
Backups enviados pelo app são criptografados com AES-GCM; a chave deriva do token de sessão. O Worker guarda apenas o hash SHA-256 do token.

> Sessões criadas até a v1.2.0 usavam token em texto claro no D1. Após esta versão, é necessário entrar novamente.

## Status atual (v1.3.0)

- Build reproduzível via WSL e CI com testes + artifact.
- Pomodoro avança de forma atômica (sem avanço duplo entre alarme e app).
- Som/vibração respeitados no Android 8+ (canais separados) e no Pomodoro (horário silencioso incluso).
- Migração Room explícita; import de backup transacional e validado.
- Watchdog de alarmes (15 min), reagendamento em boot/atualização do app.
- Histórico de 7 dias na tela inicial e exportado no backup.
- Backup semanal automático quando conectado; widget mostra o próximo lembrete.
- Release com R8/redução de recursos e assinatura opcional via variáveis de ambiente.

## Pendências Conhecidas / Próximos Passos

- Validar em aparelho físico: Doze, reboot, fabricantes agressivos (Xiaomi/Samsung/Huawei).
- Fluxo OAuth do **Google Drive (`appDataFolder`)** (requer Client ID no Google Cloud Console).
- Mover demais textos para `strings.xml` (i18n completa).
- Token de sessão em armazenamento criptografado (Keystore).
- Política da Play para `SCHEDULE_EXACT_ALARM` em apps de lembrete.
- Wear OS.
