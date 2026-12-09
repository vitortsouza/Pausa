# Pausaí

Demonstração web do app Android Pausaí (lembretes de saúde: olhos, água, alongamento, Pomodoro e sincronização na nuvem).

Abra `index.html` no navegador ou publique no GitHub Pages.

## Demo online
https://vitortsouza.github.io/Pausa/

## Funcionalidades demonstradas
- Lembretes com contagem regressiva
- Pomodoro (foco/pausa)
- Ajustes: tema claro/escuro/sistema, ícone do app, horário silencioso
- Sincronização na nuvem (Cloudflare Worker + D1)
- Histórico dos últimos 7 dias

---

## Sobre o projeto

Pausaí é um app Android de lembretes de saúde (descanso dos olhos, hidratação, alongamento e Pomodoro) com notificações, widget, bloco de atalhos rápidos e sincronização na nuvem.

### Estrutura do repositório

- `android/` — app Android (Kotlin + Jetpack Compose, Hilt, Room, DataStore).
- `cloudflare-worker/` — Worker de sincronização (Cloudflare Workers + D1).
- `src/` + `index.html` — demonstração web (Vite/React e versão autocontida).
- `.github/workflows/` — CI (build Android).

### Requisitos de build (Android)

- JDK 17.
- Android SDK em `/home/vitor/android-sdk` (ou defina `ANDROID_HOME`).
- Gradle 8.9 (cacheado pelo wrapper shim `android/gradlew`).

Build:
```
cd android
export ANDROID_HOME=/home/vitor/android-sdk
bash ./gradlew compileDebugKotlin
```

### Sincronização na nuvem

- Worker de referência publicado: `https://pausa-sync.sky-rel-9ae.workers.dev` (D1 `pausa-sync`).
- O app permite configurar a URL do Worker, criar conta, entrar, enviar e baixar backup.

### Versão do app

- versionCode: 2
- versionName: 1.1.0

### Dispositivo de teste

- Samsung SM-S916B (RQCW905T8LY).

### Licença

Projeto de demonstração. Sem licença definida.