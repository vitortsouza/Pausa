# Pausaí — Lembretes de saúde para Android

App leve de lembretes de saúde (olhos, água, alongamento, personalizados e Pomodoro) com arquitetura offline-first em **Kotlin + Jetpack Compose + Material 3 + Hilt + Room + DataStore + AlarmManager**.

## Estrutura
- `android/` — app Android.
- `cloudflare-worker/` — Worker + D1 para sincronização opcional.
- `src/` — protótipo web (React + Vite).

## Build (Android)
Veja `android/README.md`. Resumo:
```bash
cd android
export ANDROID_HOME=/home/vitor/android-sdk
bash ./gradlew compileDebugKotlin
```

## Licença
Projeto privado.