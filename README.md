# Pausaí

App Android de lembretes de saúde (olhos, água, alongamento e lembretes personalizados), Pomodoro e sincronização opcional na nuvem. O repositório também contém a demonstração web e o Worker de sincronização.

## Demo online

https://vitortsouza.github.io/Pausa/

A demo é um único arquivo autocontido (`index.html`) com persistência local (`localStorage`), data local para o contador diário e atualização do DOM sem recriar a tela a cada segundo.

## Estrutura do repositório

- `android/` — app Android (Kotlin + Jetpack Compose, Hilt, Room, DataStore, WorkManager).
- `cloudflare-worker/` — Worker de sincronização (Cloudflare Workers + D1) e `schema.sql`.
- `index.html` — demonstração web autocontida (fonte única da demo).
- `.github/workflows/android.yml` — CI: testes unitários, APK debug e artifact.
- `.github/dependabot.yml` — atualizações semanais de dependências (Gradle e Actions).

## Funcionalidades

- Lembretes padrão (olhos 20 min, água 60 min, alongar 90 min) e personalizados.
- Pomodoro com fases, presets e contagem sobrevivendo ao fechamento do app (alarme exato por fase).
- Horário silencioso, som e vibração (canais de notificação separados por combinação).
- Widget na tela inicial com o próximo lembrete e atalho de Configurações Rápidas (pausar/retomar).
- Histórico dos últimos 7 dias (a partir de `pause_logs`) na tela inicial.
- Backup/restauração manual em JSON (via SAF) incluindo lembretes, ajustes, Pomodoro e histórico.
- Backup semanal automático quando há sessão conectada (payload criptografado AES-GCM no cliente).
- Sincronização na nuvem opcional via Worker próprio ou o Worker de referência.

### Requisitos de build (Android)

- JDK 17.
- Android SDK em `/home/vitor/android-sdk` (ou defina `ANDROID_HOME`).
- Gradle 8.9 via wrapper oficial (`android/gradlew` + `gradle/wrapper/gradle-wrapper.jar`).

Build:
```
cd android
export ANDROID_HOME=/home/vitor/android-sdk
bash ./gradlew compileDebugKotlin
```

Testes unitários:
```
bash ./gradlew testDebugUnitTest
```

APK debug:
```
bash ./gradlew assembleDebug
# saída: android/app/build/outputs/apk/debug/app-debug.apk
```

### Build de release

`android/app/build.gradle.kts` ativa R8 e redução de recursos no release. A assinatura é opcional e lida de variáveis de ambiente:

```
PAUSA_KEYSTORE=/caminho/keystore.jks
PAUSA_KEYSTORE_PASSWORD=...
PAUSA_KEY_ALIAS=...
PAUSA_KEY_PASSWORD=...
```

Sem essas variáveis o APK de release é gerado sem assinatura. Keystores e `.env` estão no `.gitignore`.

### Sincronização na nuvem

- Worker de referência publicado: `https://pausa-sync.sky-rel-9ae.workers.dev` (D1 `pausa-sync`).
- Endpoints: `GET /health`, `POST /register`, `POST /login`, `GET/PUT /backup`, `GET /backup/meta`, `POST /logout`.
- O app permite configurar a URL do Worker, criar conta, entrar, enviar e baixar backup.
- Backups enviados pelo app são criptografados no cliente (AES-GCM; chave derivada do token de sessão, que o servidor guarda apenas como hash).
- O Worker retorna 409 quando a nuvem tem um backup mais novo que o arquivo enviado (evita sobrescrita silenciosa).
- O cliente faz 3 tentativas com backoff para falhas transitórias (rede, 429, 5xx) e limpa o token em 401.

Veja detalhes de deploy em `cloudflare-worker/README.md`.

### Continuidade e recuperação

- Alarme exato com fallback para alarme inexato quando a permissão não está concedida.
- `BootReceiver` reagenda em boot, mudança de fuso/hora, atualização do app (`MY_PACKAGE_REPLACED`) e mudança de permissão de alarme exato.
- `ReminderReconcileWorker` (WorkManager, 15 min) rearma alarmes perdidos.
- `WeeklyBackupWorker` envia backup semanal quando conectado e atualiza o horário do último sync.
- Migrações Room explícitas (`data/Migrations.kt`); a migração destrutiva foi removida.

### Segurança

- Senha do sync mascarada na tela e com teclado adequado.
- Worker: CORS restrito por origem opcional, rate limit com limpeza de memória, e-mails normalizados, tokens de sessão em hash, limpeza diária de sessões expiradas (cron), PBKDF2 com 210k iterações, erros sempre em JSON.
- Limitações conhecidas: o token de sessão fica em DataStore Preferences comum (não criptografado pelo Android Keystore); o backup manual exportado em JSON não é criptografado.

### CI

`.github/workflows/android.yml` roda em push/PR: testes unitários, build do APK debug e upload do artifact.

### Processo de release

1. Atualize `versionCode` e `versionName` em `android/app/build.gradle.kts`.
2. Rode `bash ./gradlew assembleDebug` (ou `assembleRelease` com assinatura).
3. Copie o APK para uma pasta estável.
4. Commit e push para `master`.
5. Crie a release com `gh release create vX.Y.Z <apk> --title ... --notes ...`.

### Dispositivo de teste

- Samsung SM-S916B (RQCW905T8LY).

### Licença

Projeto de demonstração. Sem licença definida.
