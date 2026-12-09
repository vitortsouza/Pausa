import { cn } from "../utils/cn";

function Section({ n, title, children }: { n: string; title: string; children: React.ReactNode }) {
  return (
    <section className="rounded-3xl bg-white p-6 shadow-sm ring-1 ring-slate-100 sm:p-8">
      <div className="mb-4 flex items-center gap-3">
        <span className="flex h-8 w-8 items-center justify-center rounded-full bg-slate-900 text-sm font-bold text-white">
          {n}
        </span>
        <h3 className="text-xl font-bold text-slate-900">{title}</h3>
      </div>
      <div className="space-y-3 text-[15px] leading-relaxed text-slate-600">{children}</div>
    </section>
  );
}

function Code({ children }: { children: string }) {
  return (
    <pre className="overflow-x-auto rounded-2xl bg-slate-900 p-4 text-[12.5px] leading-relaxed text-slate-100">
      <code>{children}</code>
    </pre>
  );
}

function Pill({ children, tone = "slate" }: { children: React.ReactNode; tone?: "slate" | "green" | "amber" | "red" }) {
  const tones = {
    slate: "bg-slate-100 text-slate-700",
    green: "bg-emerald-100 text-emerald-700",
    amber: "bg-amber-100 text-amber-700",
    red: "bg-rose-100 text-rose-700",
  };
  return <span className={cn("rounded-full px-2.5 py-0.5 text-xs font-semibold", tones[tone])}>{children}</span>;
}

const SCHEDULER = `class ReminderScheduler @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val alarmManager: AlarmManager,
) {
    fun schedule(r: Reminder, from: Long = System.currentTimeMillis()) {
        if (!r.enabled) return cancel(r)
        val triggerAt = from + r.intervalMinutes * 60_000L
        val pi = pendingIntent(r)

        if (Build.VERSION.SDK_INT < 31 || alarmManager.canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(RTC_WAKEUP, triggerAt, pi)
        } else {
            // sem permissão de alarme exato: aceita pequena imprecisão
            alarmManager.setAndAllowWhileIdle(RTC_WAKEUP, triggerAt, pi)
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getStringExtra("id") ?: return
        // goAsync() + coroutine: lê o Room, notifica e agenda o próximo
        CoroutineScope(Dispatchers.Default).launch {
            val r = repo.get(id) ?: return@launch
            if (!quietHours.isQuiet(now())) notifier.show(r)
            scheduler.schedule(r) // encadeia o próximo disparo
        }
    }
}`;

const MODEL = `@Entity
data class Reminder(
    @PrimaryKey val id: String,          // "eyes" | "water" | "stretch" | "c-<uuid>"
    val builtin: Boolean = false,        // padrão não pode ser excluído
    val emoji: String,
    val color: Int,
    val title: String,
    val message: String,
    val intervalMinutes: Int,            // 20 · 60 · 90 por padrão
    val enabled: Boolean = true,
    val activeFrom: LocalTime? = null,   // janela ativa opcional
    val activeUntil: LocalTime? = null,
    val sound: Boolean = true,
    val vibrate: Boolean = true,
)

@Entity
data class PauseLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val reminderId: String,
    val at: Instant,
    val action: Action,                  // DONE · SNOOZED · DISMISSED
)

data class PomodoroConfig(               // DataStore
    val focusMin: Int = 25,
    val shortBreakMin: Int = 5,
    val longBreakMin: Int = 15,
    val cyclesUntilLong: Int = 4,
)

data class PomodoroState(                // DataStore, sobrevive ao reboot
    val phase: Phase,                    // FOCUS · SHORT · LONG
    val running: Boolean,
    val endsAt: Long,                    // epoch ms (se running)
    val leftMs: Long,                    // (se pausado)
    val cycle: Int,
)`;

export default function Plan() {
  return (
    <div className="mx-auto max-w-3xl space-y-5">
      <div className="rounded-3xl bg-gradient-to-br from-slate-900 to-slate-700 p-6 text-white sm:p-8">
        <p className="text-sm font-semibold text-emerald-300">Plano do app Android</p>
        <h2 className="mt-1 text-3xl font-extrabold tracking-tight">Pausa — lembretes de saúde para quem trabalha sentado</h2>
        <p className="mt-3 text-slate-300">
          Um app leve que avisa na hora certa para descansar os olhos, beber água e se alongar, com intervalos
          totalmente configuráveis, além de um timer Pomodoro e lembretes personalizados. O protótipo mostra o
          comportamento esperado.
        </p>
        <div className="mt-5 grid grid-cols-3 gap-3 text-center">
          {[
            ["👀", "Olhos", "20 min"],
            ["💧", "Água", "1 hora"],
            ["🧘", "Alongar", "1h30"],
          ].map(([e, n, t]) => (
            <div key={n} className="rounded-2xl bg-white/10 py-3">
              <div className="text-2xl">{e}</div>
              <div className="text-sm font-semibold">{n}</div>
              <div className="text-xs text-slate-300">padrão: {t}</div>
            </div>
          ))}
        </div>
      </div>

      <Section n="1" title="Funcionalidades">
        <div className="grid gap-4 sm:grid-cols-2">
          <div>
            <p className="mb-2 font-semibold text-slate-900">
              MVP <Pill tone="green">v1.0</Pill>
            </p>
            <ul className="list-disc space-y-1 pl-5">
              <li>3 lembretes: olhos (20 min), água (1h), alongamento (1h30)</li>
              <li>
                <b className="text-slate-900">Lembretes personalizados:</b> nome, ícone e intervalo livres (remédio,
                postura, ligar para alguém…)
              </li>
              <li>
                <b className="text-slate-900">Pomodoro:</b> foco 25 / pausa curta 5 / pausa longa 15 a cada 4 ciclos,
                tudo configurável, com presets
              </li>
              <li>Intervalo editável de 1 min a 8 h, com atalhos rápidos</li>
              <li>Ligar/desligar cada lembrete e pausar tudo</li>
              <li>Pausas do pomodoro contam como descanso e reiniciam os lembretes de olhos/alongar</li>
              <li>Ações na notificação: Feito, Adiar 5 min</li>
              <li>Horário silencioso (ex.: 22h–7h)</li>
              <li>Som e vibração configuráveis</li>
              <li>Retomar automaticamente após reiniciar o celular</li>
              <li>Contador diário de pausas</li>
            </ul>
          </div>
          <div>
            <p className="mb-2 font-semibold text-slate-900">
              Próximas versões <Pill tone="amber">v1.x</Pill>
            </p>
            <ul className="list-disc space-y-1 pl-5">
              <li>Dias da semana e janelas de expediente</li>
              <li>Meta diária de água e histórico semanal</li>
              <li>Widget na tela inicial e Quick Settings tile</li>
              <li>Exercícios guiados de alongamento (2 min)</li>
              <li>Pausar automaticamente em reuniões (Calendar)</li>
              <li>Sincronização e backup semanal (Conta Google Drive ou Worker Cloudflare próprio + D1) e importar/exportar JSON manual</li>
              <li>Wear OS</li>
            </ul>
          </div>
        </div>
      </Section>

      <Section n="2" title="Telas">
        <ul className="space-y-2">
          <li>
            <b className="text-slate-900">Início:</b> cartões dos lembretes com anel de progresso, contagem regressiva,
            interruptor e edição inline do intervalo. Resumo do dia no topo.
          </li>
          <li>
            <b className="text-slate-900">Pomodoro:</b> anel grande com contagem regressiva, fase atual, pontos de
            ciclo, iniciar/pausar/pular/reiniciar e ajuste das durações.
          </li>
          <li>
            <b className="text-slate-900">Novo lembrete:</b> formulário simples com ícone, nome e intervalo.
          </li>
          <li>
            <b className="text-slate-900">Ajustes:</b> som, vibração, horário silencioso, permissões e restaurar
            padrões.
          </li>
          <li>
            <b className="text-slate-900">Onboarding (1ª vez):</b> explica o app e pede as permissões de notificação,
            alarme exato e otimização de bateria, uma por vez, com contexto.
          </li>
          <li>
            <b className="text-slate-900">Histórico (v1.x):</b> gráfico semanal de pausas e água.
          </li>
        </ul>
      </Section>

      <Section n="3" title="Stack recomendada">
        <div className="flex flex-wrap gap-2">
          {[
            "Kotlin",
            "Jetpack Compose + Material 3",
            "MVVM + StateFlow",
            "Room",
            "DataStore",
            "Hilt",
            "AlarmManager",
            "WorkManager (apoio)",
            "NotificationCompat",
            "minSdk 26 · targetSdk 35",
          ].map((s) => (
            <Pill key={s}>{s}</Pill>
          ))}
        </div>
        <p>
          Uma única Activity com Compose e navegação simples. Offline-first, sem backend e sem conta: tudo fica no
          aparelho, o que simplifica a privacidade.
        </p>
      </Section>

      <Section n="4" title="Como agendar as notificações (parte crítica)">
        <p>
          O Android restringe tarefas em segundo plano (Doze e App Standby). Escolher a ferramenta errada faz os avisos
          atrasarem ou nunca chegarem.
        </p>
        <div className="overflow-x-auto">
          <table className="w-full min-w-[480px] text-left text-sm">
            <thead>
              <tr className="border-b border-slate-200 text-slate-900">
                <th className="py-2 pr-3">Opção</th>
                <th className="py-2 pr-3">Precisão</th>
                <th className="py-2">Veredito</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              <tr>
                <td className="py-2 pr-3 font-medium">AlarmManager exato</td>
                <td className="py-2 pr-3">Alta</td>
                <td className="py-2">
                  <Pill tone="green">Principal</Pill>
                </td>
              </tr>
              <tr>
                <td className="py-2 pr-3 font-medium">WorkManager periódico</td>
                <td className="py-2 pr-3">Baixa (mín. 15 min, adiado)</td>
                <td className="py-2">
                  <Pill tone="amber">Só reagendar/fallback</Pill>
                </td>
              </tr>
              <tr>
                <td className="py-2 pr-3 font-medium">Foreground Service</td>
                <td className="py-2 pr-3">Alta</td>
                <td className="py-2">
                  <Pill tone="red">Evitar (notificação fixa, gasta bateria)</Pill>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <p className="font-semibold text-slate-900">Fluxo recomendado</p>
        <ol className="list-decimal space-y-1 pl-5">
          <li>
            Ao ativar um lembrete, agenda <code className="rounded bg-slate-100 px-1">setExactAndAllowWhileIdle</code>{" "}
            para agora + intervalo.
          </li>
          <li>O alarme aciona um BroadcastReceiver, que checa o horário silencioso e mostra a notificação.</li>
          <li>O mesmo receiver agenda o próximo disparo (encadeamento), sem acumular atraso.</li>
          <li>
            Um receiver de <code className="rounded bg-slate-100 px-1">BOOT_COMPLETED</code> e de{" "}
            <code className="rounded bg-slate-100 px-1">ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED</code>{" "}
            reagenda tudo a partir do Room.
          </li>
          <li>Os botões da notificação (Feito / Adiar) chamam receivers que gravam no log e reagendam.</li>
          <li>Um canal de notificação por tipo, para o usuário silenciar cada um nas configurações do sistema.</li>
        </ol>
        <Code>{SCHEDULER}</Code>
        <p className="font-semibold text-slate-900">Pomodoro</p>
        <ul className="list-disc space-y-1 pl-5">
          <li>
            Um único alarme exato por fase, no instante <code className="rounded bg-slate-100 px-1">fim = início + duração</code>.
            Ao disparar, o receiver troca de fase (foco → curta/longa → foco), notifica e agenda o próximo fim.
          </li>
          <li>
            A contagem na barra de notificação usa uma notificação contínua com{" "}
            <code className="rounded bg-slate-100 px-1">setUsesChronometer(true)</code> +{" "}
            <code className="rounded bg-slate-100 px-1">setChronometerCountDown(true)</code>: o sistema desenha o
            relógio, então <b>não precisa de Foreground Service</b>.
          </li>
          <li>Ao pausar, cancela o alarme e guarda o tempo restante; ao continuar, recalcula o fim.</li>
          <li>O estado (fase, ciclo, fim previsto) fica no DataStore, para sobreviver à morte do processo e ao reboot.</li>
          <li>Canal próprio “Pomodoro” com importância alta, e “Foco” em silêncio para a notificação contínua.</li>
        </ul>
        <p className="font-semibold text-slate-900">Lembretes personalizados</p>
        <p>
          Usam exatamente o mesmo mecanismo dos três padrões: cada linha do Room vira um alarme com{" "}
          <code className="rounded bg-slate-100 px-1">requestCode = id.hashCode()</code>. Canal único “Personalizados”,
          para não explodir a lista de canais nas configurações do sistema.
        </p>
      </Section>

      <Section n="5" title="Permissões e manifest">
        <div className="overflow-x-auto">
          <table className="w-full min-w-[480px] text-left text-sm">
            <thead>
              <tr className="border-b border-slate-200 text-slate-900">
                <th className="py-2 pr-3">Permissão</th>
                <th className="py-2">Para quê</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {[
                ["POST_NOTIFICATIONS", "Android 13+: pedir em tempo de execução, no onboarding"],
                ["SCHEDULE_EXACT_ALARM", "Android 12+: alarmes exatos. O usuário concede em Configurações; ofereça atalho"],
                ["RECEIVE_BOOT_COMPLETED", "Reagendar após reiniciar"],
                ["VIBRATE", "Vibração na notificação"],
                ["REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", "Opcional: só sugerir se o fabricante for agressivo"],
              ].map(([p, d]) => (
                <tr key={p}>
                  <td className="py-2 pr-3 font-mono text-xs text-slate-900">{p}</td>
                  <td className="py-2">{d}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <p className="rounded-2xl bg-amber-50 p-3 text-sm text-amber-900">
          ⚠️ <b>Política da Play Store:</b> <code>USE_EXACT_ALARM</code> é restrita a apps de despertador/calendário.
          Use <code>SCHEDULE_EXACT_ALARM</code> e mantenha um fallback inexato caso o usuário negue.
        </p>
      </Section>

      <Section n="6" title="Modelo de dados">
        <Code>{MODEL}</Code>
        <p>
          Os valores padrão (20, 60 e 90 minutos) são inseridos na primeira execução e há o botão “Restaurar padrões”.
          Preferências globais (horário silencioso, tema) ficam no DataStore.
        </p>
      </Section>

      <Section n="7" title="Arquitetura">
        <Code>{`ui/            Compose: HomeScreen, SettingsScreen, Onboarding
  └─ ViewModel  (StateFlow<UiState>)
domain/        UseCases: UpdateInterval, ToggleReminder, SnoozeReminder
data/          Room (Reminder, PauseLog) · DataStore (Settings)
platform/      ReminderScheduler · ReminderReceiver · BootReceiver
               NotificationHelper · NotificationActionReceiver`}</Code>
      </Section>

      <Section n="8" title="Sugestões extras (ordenadas por valor)">
        <div className="space-y-3">
          {[
            ["🖥️", "Extensão/app de desktop", "Quem precisa desses lembretes está diante do computador. Uma extensão de Chrome ou app leve que espelha os mesmos horários (via Firebase ou link por QR code) evita que o aviso fique ignorado no celular sobre a mesa.", "alto"],
            ["📱", "Contar só o tempo de tela ligada", "Intervalos que contam apenas enquanto o usuário usa o aparelho (ACTION_SCREEN_ON/OFF) evitam avisos de olhos durante o almoço ou à noite. Combine com janela de expediente.", "alto"],
            ["🤝", "Pausas que se fundem", "Se água, olhos e alongar caírem no mesmo minuto, mostrar uma notificação só. O pomodoro já faz isso ao reiniciar lembretes durante as pausas.", "alto"],
            ["💧", "Meta de água com registro rápido", "Botões +200 ml / +300 ml na notificação, barra de progresso diária e integração opcional com Health Connect.", "médio"],
            ["🧘", "Micro-exercícios guiados", "Ao tocar em “Alongue-se”, abrir um passo a passo de 60–120 s com cronômetro e ilustração (pescoço, ombros, punhos, olhos). Aumenta muito a adesão.", "médio"],
            ["🗓️", "Perfis e dias da semana", "“Trabalho”, “Estudo”, “Fim de semana”, com intervalos e janelas diferentes, e troca automática por horário.", "médio"],
            ["🔕", "Respeitar Não Perturbe e reuniões", "Ler eventos do Calendar e adiar avisos durante reuniões; usar categoria de notificação adequada para o modo Foco do sistema.", "médio"],
            ["🔥", "Sequências e relatório semanal", "Streak de dias com meta cumprida e um resumo semanal. Gamificação leve, sem culpa.", "baixo"],
            ["⌚", "Widget, Quick Tile e Wear OS", "Iniciar o pomodoro pelo widget ou pelo painel rápido; vibração discreta no relógio.", "baixo"],
            ["🌍", "Acessibilidade e idiomas", "Tema escuro, TalkBack, fonte grande e localização (pt-BR, en, es).", "baixo"],
          ].map(([icon, title, desc, prio]) => (
            <div key={title} className="flex gap-3 rounded-2xl bg-slate-50 p-3">
              <span className="text-2xl">{icon}</span>
              <div>
                <p className="font-semibold text-slate-900">
                  {title}{" "}
                  <Pill tone={prio === "alto" ? "green" : prio === "médio" ? "amber" : "slate"}>valor {prio}</Pill>
                </p>
                <p className="mt-0.5 text-sm">{desc}</p>
              </div>
            </div>
          ))}
        </div>
      </Section>

      <Section n="9" title="Riscos e como mitigar">
        <ul className="list-disc space-y-1 pl-5">
          <li>
            <b className="text-slate-900">Fabricantes agressivos (Xiaomi, Huawei, Samsung):</b> matam apps em segundo
            plano. Mitigação: tela de ajuda com guia por marca e link para dontkillmyapp.com.
          </li>
          <li>
            <b className="text-slate-900">Permissão de alarme exato negada:</b> usar alarme inexato e avisar sobre a
            possível margem de alguns minutos.
          </li>
          <li>
            <b className="text-slate-900">Fadiga de notificações:</b> agrupar lembretes que caem no mesmo minuto em uma
            só notificação e respeitar o horário silencioso.
          </li>
          <li>
            <b className="text-slate-900">Mudança de fuso/horário:</b> reagendar ao receber{" "}
            <code>TIMEZONE_CHANGED</code> e <code>TIME_SET</code>.
          </li>
        </ul>
      </Section>

      <Section n="10" title="Fases de Implementação">
        <div className="space-y-3">
          {[
            ["Fase 1", "Fundação, Dados e Tela Inicial: setup Compose + Hilt, Room (Reminder, PauseLog), DataStore e HomeScreen"],
            ["Fase 2", "Motor de Alarmes e Notificações: AlarmManager, ReminderReceiver, canais e ações Feito / Adiar 5 min"],
            ["Fase 3", "Lembretes Personalizados e Pomodoro: CRUD personalizado, cronômetro regressivo e integração com pausas"],
            ["Fase 4", "Ajustes, Onboarding e Resiliência: horário silencioso, permissões, BootReceiver e TIMEZONE/TIME_SET"],
            ["Fase 5", "Polimento e Beta: testes (Doze, reboot, API 26–35), ícone, acessibilidade e publicação em beta fechado"],
            ["Fase 6", "Backup & Sincronização (v1.x): importar/exportar JSON manual, backup semanal (WorkManager) via Conta Google (appDataFolder) ou Worker Cloudflare próprio + D1"],
          ].map(([w, d]) => (
            <div key={w} className="flex gap-3">
              <span className="w-20 shrink-0 font-semibold text-slate-900">{w}</span>
              <span>{d}</span>
            </div>
          ))}
        </div>
      </Section>

      <Section n="11" title="Testes essenciais">
        <ul className="list-disc space-y-1 pl-5">
          <li>
            Forçar Doze: <code>adb shell dumpsys deviceidle force-idle</code>
          </li>
          <li>Reiniciar o aparelho e confirmar que os alarmes voltam</li>
          <li>Negar permissões de notificação e de alarme exato, verificando o fallback</li>
          <li>Alterar intervalo com o app aberto e em segundo plano</li>
          <li>Testes unitários da lógica de horário silencioso e do cálculo do próximo disparo</li>
          <li>Pomodoro: pausar/continuar, pular fase, matar o app no meio do foco e reiniciar o aparelho</li>
          <li>Excluir um lembrete personalizado e confirmar que o alarme foi cancelado</li>
        </ul>
      </Section>
    </div>
  );
}
