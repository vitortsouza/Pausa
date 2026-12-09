import { useState } from "react";
import { cn } from "../utils/cn";
import { THEME, type ThemeKey } from "../theme";
import {
  formatInterval,
  formatRemaining,
  type PomoPhase,
  type Reminder,
  useReminders,
} from "../hooks/useReminders";

type Ctl = ReturnType<typeof useReminders>;

const PRESETS = [10, 15, 20, 30, 45, 60, 90, 120];
const EMOJIS = ["📚", "💊", "🧍", "🚶", "🍎", "🙏", "📞", "☕", "🫁", "🧴", "🪥", "🎧"];

function ProgressRing({
  frac,
  color,
  size,
  stroke = 5,
  children,
}: {
  frac: number;
  color: ThemeKey;
  size: number;
  stroke?: number;
  children: React.ReactNode;
}) {
  const R = size / 2 - stroke;
  const C = 2 * Math.PI * R;
  return (
    <div className="relative shrink-0" style={{ width: size, height: size }}>
      <svg width={size} height={size} className="-rotate-90">
        <circle cx={size / 2} cy={size / 2} r={R} className="fill-none stroke-slate-200" strokeWidth={stroke} />
        <circle
          cx={size / 2}
          cy={size / 2}
          r={R}
          className={cn("fill-none transition-[stroke-dashoffset] duration-1000 ease-linear", THEME[color].stroke)}
          strokeWidth={stroke}
          strokeLinecap="round"
          strokeDasharray={C}
          strokeDashoffset={C * (1 - Math.min(1, Math.max(0, frac)))}
        />
      </svg>
      <div className="absolute inset-0 flex flex-col items-center justify-center">{children}</div>
    </div>
  );
}

function Toggle({ on, onChange, label }: { on: boolean; onChange: (v: boolean) => void; label: string }) {
  return (
    <button
      role="switch"
      aria-checked={on}
      aria-label={label}
      onClick={(e) => {
        e.stopPropagation();
        onChange(!on);
      }}
      className={cn("relative h-7 w-12 shrink-0 rounded-full transition-colors", on ? "bg-slate-900" : "bg-slate-300")}
    >
      <span
        className={cn(
          "absolute top-0.5 h-6 w-6 rounded-full bg-white shadow transition-all",
          on ? "left-[22px]" : "left-0.5",
        )}
      />
    </button>
  );
}

function Stepper({
  value,
  onChange,
  step = 1,
  min,
  max,
  unit,
}: {
  value: number;
  onChange: (v: number) => void;
  step?: number;
  min: number;
  max: number;
  unit: string;
}) {
  return (
    <div className="flex items-center gap-2">
      <button
        onClick={() => onChange(Math.max(min, value - step))}
        className="h-8 w-8 rounded-full bg-slate-100 text-lg font-semibold text-slate-700 active:scale-95"
        aria-label="Diminuir"
      >
        −
      </button>
      <span className="w-14 text-center text-sm font-bold tabular-nums">
        {value} {unit}
      </span>
      <button
        onClick={() => onChange(Math.min(max, value + step))}
        className="h-8 w-8 rounded-full bg-slate-100 text-lg font-semibold text-slate-700 active:scale-95"
        aria-label="Aumentar"
      >
        +
      </button>
    </div>
  );
}

/* ---------------------------- Reminders ---------------------------- */

function ReminderCard({ r, ctl }: { r: Reminder; ctl: Ctl }) {
  const [open, setOpen] = useState(false);
  const t = THEME[r.color];
  const active = r.enabled && ctl.running;
  const frac = active ? (r.nextAt - ctl.now) / ctl.msFor(r.intervalMin) : 0;
  return (
    <div className={cn("rounded-3xl bg-white p-3.5 shadow-sm ring-1 transition", open ? t.ring : "ring-slate-100")}>
      <div className="flex items-center gap-3">
        <button onClick={() => setOpen(!open)} className="flex flex-1 items-center gap-3 text-left" aria-expanded={open}>
          <ProgressRing frac={frac} color={r.color} size={64}>
            <span className="text-2xl">{r.emoji}</span>
          </ProgressRing>
          <div className="min-w-0 flex-1">
            <p className="truncate text-[15px] font-semibold text-slate-900">
              {r.title}
              {!r.builtin && (
                <span className="ml-1.5 rounded-full bg-slate-100 px-1.5 py-0.5 align-middle text-[9px] font-bold uppercase text-slate-500">
                  seu
                </span>
              )}
            </p>
            <p className="text-xs text-slate-500">a cada {formatInterval(r.intervalMin)}</p>
            <p className={cn("mt-0.5 font-mono text-sm font-semibold tabular-nums", active ? t.text : "text-slate-400")}>
              {active ? `em ${formatRemaining(r.nextAt - ctl.now)}` : r.enabled ? "pausado" : "desligado"}
            </p>
          </div>
        </button>
        <Toggle on={r.enabled} onChange={(v) => ctl.update(r.id, { enabled: v })} label={`Ativar ${r.title}`} />
      </div>

      {open && (
        <div className={cn("mt-3 rounded-2xl p-3", t.soft)}>
          <p className="mb-2 text-xs font-medium text-slate-600">Intervalo entre lembretes</p>
          <div className="flex items-center justify-between gap-2">
            <button
              onClick={() => ctl.update(r.id, { intervalMin: r.intervalMin - 5 })}
              className="h-10 w-10 rounded-full bg-white text-xl font-semibold text-slate-700 shadow-sm active:scale-95"
              aria-label="Diminuir 5 minutos"
            >
              −
            </button>
            <div className="flex items-baseline gap-1">
              <input
                type="number"
                min={1}
                max={480}
                value={r.intervalMin}
                onChange={(e) => ctl.update(r.id, { intervalMin: Number(e.target.value) || 1 })}
                className="w-16 rounded-lg bg-white py-1 text-center text-xl font-bold text-slate-900 outline-none ring-1 ring-slate-200 focus:ring-2"
              />
              <span className="text-sm text-slate-500">min</span>
            </div>
            <button
              onClick={() => ctl.update(r.id, { intervalMin: r.intervalMin + 5 })}
              className="h-10 w-10 rounded-full bg-white text-xl font-semibold text-slate-700 shadow-sm active:scale-95"
              aria-label="Aumentar 5 minutos"
            >
              +
            </button>
          </div>
          <p className="mt-1 text-center text-xs text-slate-500">= {formatInterval(r.intervalMin)}</p>
          <div className="mt-3 flex flex-wrap gap-1.5">
            {PRESETS.map((p) => (
              <button
                key={p}
                onClick={() => ctl.update(r.id, { intervalMin: p })}
                className={cn(
                  "rounded-full px-2.5 py-1 text-xs font-medium transition",
                  r.intervalMin === p ? cn(t.bg, "text-white") : "bg-white text-slate-600 ring-1 ring-slate-200",
                )}
              >
                {formatInterval(p)}
              </button>
            ))}
          </div>
          <div className="mt-3 flex gap-2">
            <button
              onClick={() => ctl.triggerNow(r.id)}
              className="flex-1 rounded-xl bg-white py-2 text-xs font-semibold text-slate-700 ring-1 ring-slate-200 active:scale-[0.98]"
            >
              🔔 Testar agora
            </button>
            {!r.builtin && (
              <button
                onClick={() => ctl.remove(r.id)}
                className="rounded-xl bg-white px-3 py-2 text-xs font-semibold text-rose-600 ring-1 ring-rose-200 active:scale-[0.98]"
              >
                🗑 Excluir
              </button>
            )}
          </div>
        </div>
      )}
    </div>
  );
}

function NewReminderForm({ ctl, onClose }: { ctl: Ctl; onClose: () => void }) {
  const [emoji, setEmoji] = useState(EMOJIS[0]);
  const [title, setTitle] = useState("");
  const [min, setMin] = useState(45);
  return (
    <div className="rounded-3xl bg-white p-4 shadow-sm ring-2 ring-slate-900/10">
      <p className="text-sm font-bold text-slate-900">Novo lembrete personalizado</p>
      <div className="mt-3 flex flex-wrap gap-1.5">
        {EMOJIS.map((e) => (
          <button
            key={e}
            onClick={() => setEmoji(e)}
            className={cn(
              "h-9 w-9 rounded-xl text-lg transition",
              emoji === e ? "bg-slate-900 shadow" : "bg-slate-100",
            )}
            aria-label={`Ícone ${e}`}
          >
            {e}
          </button>
        ))}
      </div>
      <input
        value={title}
        onChange={(e) => setTitle(e.target.value)}
        placeholder="Ex.: Tomar remédio, corrigir postura…"
        maxLength={40}
        className="mt-3 w-full rounded-xl bg-slate-100 px-3 py-2.5 text-sm outline-none focus:ring-2 focus:ring-slate-900/20"
      />
      <div className="mt-3 flex items-center justify-between">
        <span className="text-xs font-medium text-slate-600">A cada</span>
        <Stepper value={min} onChange={setMin} step={5} min={5} max={480} unit="min" />
      </div>
      <div className="mt-4 flex gap-2">
        <button onClick={onClose} className="flex-1 rounded-xl bg-slate-100 py-2.5 text-sm font-semibold text-slate-600">
          Cancelar
        </button>
        <button
          onClick={() => {
            ctl.addCustom({ title, emoji, intervalMin: min });
            onClose();
          }}
          className="flex-1 rounded-xl bg-slate-900 py-2.5 text-sm font-semibold text-white active:scale-[0.98]"
        >
          Adicionar
        </button>
      </div>
    </div>
  );
}

function HomeScreen({ ctl }: { ctl: Ctl }) {
  const [adding, setAdding] = useState(false);
  const total = ctl.reminders.reduce((n, r) => n + (ctl.stats.counts[r.id] ?? 0), 0);
  return (
    <div className="space-y-3 px-4 pb-4">
      <div className="rounded-3xl bg-slate-900 p-4 text-white">
        <div className="flex items-center justify-between">
          <div>
            <p className="text-xs text-slate-400">Hoje</p>
            <p className="text-2xl font-bold">{total} pausas feitas</p>
          </div>
          <button
            onClick={ctl.toggleRunning}
            className={cn(
              "rounded-full px-4 py-2 text-xs font-semibold transition active:scale-95",
              ctl.running ? "bg-white/15 text-white" : "bg-emerald-400 text-slate-900",
            )}
          >
            {ctl.running ? "⏸ Pausar tudo" : "▶ Retomar"}
          </button>
        </div>
        <div className="mt-3 flex flex-wrap gap-2 text-center text-xs">
          {ctl.reminders.map((r) => (
            <div key={r.id} className="min-w-[52px] flex-1 rounded-2xl bg-white/10 py-2">
              <div className="text-lg">{r.emoji}</div>
              <div className="font-semibold">{ctl.stats.counts[r.id] ?? 0}x</div>
            </div>
          ))}
          <div className="min-w-[52px] flex-1 rounded-2xl bg-rose-500/30 py-2">
            <div className="text-lg">🍅</div>
            <div className="font-semibold">{ctl.stats.pomodoros}x</div>
          </div>
        </div>
      </div>

      <p className="px-1 pt-1 text-xs font-semibold uppercase tracking-wide text-slate-400">Lembretes</p>
      {ctl.reminders.map((r) => (
        <ReminderCard key={r.id} r={r} ctl={ctl} />
      ))}

      {adding ? (
        <NewReminderForm ctl={ctl} onClose={() => setAdding(false)} />
      ) : (
        <button
          onClick={() => setAdding(true)}
          className="w-full rounded-3xl border-2 border-dashed border-slate-300 py-4 text-sm font-semibold text-slate-500 transition hover:border-slate-400 hover:text-slate-700 active:scale-[0.99]"
        >
          ＋ Novo lembrete personalizado
        </button>
      )}
      <p className="px-2 pt-1 text-center text-[11px] text-slate-400">Toque em um cartão para editar o intervalo.</p>
    </div>
  );
}

/* ---------------------------- Pomodoro ---------------------------- */

const PHASES: Record<PomoPhase, { label: string; emoji: string; color: ThemeKey }> = {
  focus: { label: "Foco", emoji: "🍅", color: "rose" },
  short: { label: "Pausa curta", emoji: "☕", color: "emerald" },
  long: { label: "Pausa longa", emoji: "🌴", color: "sky" },
};

function PomodoroScreen({ ctl }: { ctl: Ctl }) {
  const { pomo, pomoCfg: cfg } = ctl;
  const ph = PHASES[pomo.phase];
  const left = pomo.running ? Math.max(0, pomo.endsAt - ctl.now) : pomo.leftMs;
  const total = ctl.msFor(cfg[pomo.phase]);
  const doneInSet = pomo.phase === "long" ? cfg.every : pomo.cycle;
  return (
    <div className="space-y-3 px-4 pb-4">
      <div className={cn("flex flex-col items-center rounded-3xl p-5", THEME[ph.color].soft)}>
        <span className={cn("rounded-full px-3 py-1 text-xs font-bold text-white", THEME[ph.color].bg)}>
          {ph.emoji} {ph.label}
        </span>
        <div className="my-4">
          <ProgressRing frac={left / total} color={ph.color} size={190} stroke={9}>
            <span className="font-mono text-5xl font-bold tabular-nums text-slate-900">{formatRemaining(left)}</span>
            <span className="mt-1 text-xs text-slate-500">
              {pomo.running ? "em andamento" : left < total ? "pausado" : "pronto"}
            </span>
          </ProgressRing>
        </div>
        <div className="flex gap-1.5" aria-label="Ciclos">
          {Array.from({ length: cfg.every }).map((_, i) => (
            <span
              key={i}
              className={cn(
                "h-2.5 w-2.5 rounded-full",
                i < doneInSet ? THEME.rose.bg : "bg-slate-300",
              )}
            />
          ))}
        </div>
        <p className="mt-1 text-[11px] text-slate-500">
          Ciclo {Math.min(pomo.phase === "focus" ? pomo.cycle + 1 : pomo.cycle, cfg.every)} de {cfg.every} · pausa longa
          após o {cfg.every}º foco
        </p>
        <div className="mt-4 flex items-center gap-3">
          <button
            onClick={ctl.pomoReset}
            className="h-11 w-11 rounded-full bg-white text-lg shadow-sm ring-1 ring-slate-200 active:scale-95"
            aria-label="Reiniciar"
          >
            ↺
          </button>
          <button
            onClick={ctl.pomoToggle}
            className={cn(
              "rounded-full px-8 py-3 text-sm font-bold text-white shadow active:scale-95",
              THEME[ph.color].bg,
            )}
          >
            {pomo.running ? "⏸ Pausar" : left < total ? "▶ Continuar" : "▶ Iniciar"}
          </button>
          <button
            onClick={ctl.pomoSkip}
            className="h-11 w-11 rounded-full bg-white text-lg shadow-sm ring-1 ring-slate-200 active:scale-95"
            aria-label="Pular fase"
          >
            ⏭
          </button>
        </div>
      </div>

      <div className="rounded-3xl bg-white p-4 shadow-sm ring-1 ring-slate-100">
        <p className="mb-2 text-sm font-bold text-slate-900">Duração das fases</p>
        <div className="divide-y divide-slate-100">
          {(
            [
              ["Foco", "focus", 5, 1, 120, "min"],
              ["Pausa curta", "short", 1, 1, 60, "min"],
              ["Pausa longa", "long", 5, 1, 90, "min"],
              ["Ciclos até a longa", "every", 1, 2, 8, "x"],
            ] as const
          ).map(([label, key, step, min, max, unit]) => (
            <div key={key} className="flex items-center justify-between py-2">
              <span className="text-sm text-slate-700">{label}</span>
              <Stepper
                value={cfg[key]}
                onChange={(v) => ctl.updatePomoCfg({ [key]: v })}
                step={step}
                min={min}
                max={max}
                unit={unit}
              />
            </div>
          ))}
        </div>
        <div className="mt-2 flex flex-wrap gap-1.5">
          {[
            ["Clássico 25/5", { focus: 25, short: 5, long: 15, every: 4 }],
            ["Longo 50/10", { focus: 50, short: 10, long: 30, every: 3 }],
            ["Curto 15/3", { focus: 15, short: 3, long: 10, every: 4 }],
          ].map(([label, v]) => (
            <button
              key={label as string}
              onClick={() => ctl.updatePomoCfg(v as never)}
              className="rounded-full bg-slate-100 px-3 py-1 text-xs font-medium text-slate-600"
            >
              {label as string}
            </button>
          ))}
        </div>
      </div>
      <p className="px-2 text-center text-[11px] text-slate-400">
        🍅 {ctl.stats.pomodoros} pomodoro{ctl.stats.pomodoros === 1 ? "" : "s"} concluído
        {ctl.stats.pomodoros === 1 ? "" : "s"} hoje
      </p>
    </div>
  );
}

/* ---------------------------- Settings ---------------------------- */

function Row({ title, sub, children }: { title: string; sub?: string; children: React.ReactNode }) {
  return (
    <div className="flex items-center justify-between gap-3 py-3">
      <div>
        <p className="text-sm font-medium text-slate-900">{title}</p>
        {sub && <p className="text-xs text-slate-500">{sub}</p>}
      </div>
      {children}
    </div>
  );
}

function SettingsScreen({ ctl }: { ctl: Ctl }) {
  const s = ctl.settings;
  return (
    <div className="space-y-3 px-4 pb-4">
      <div className="divide-y divide-slate-100 rounded-3xl bg-white px-4 shadow-sm ring-1 ring-slate-100">
        <Row title="Som" sub="Toca um aviso sonoro">
          <Toggle on={s.sound} onChange={(v) => ctl.updateSettings({ sound: v })} label="Som" />
        </Row>
        <Row title="Vibração" sub="Vibra no celular">
          <Toggle on={s.vibrate} onChange={(v) => ctl.updateSettings({ vibrate: v })} label="Vibração" />
        </Row>
        <Row title="Pausas contam como descanso" sub="Pausa do pomodoro reinicia os lembretes de olhos (e alongar/água na longa)">
          <Toggle on={s.breakResets} onChange={(v) => ctl.updateSettings({ breakResets: v })} label="Pausas contam como descanso" />
        </Row>
        <Row title="Horário silencioso" sub="Não notificar neste período">
          <Toggle on={s.quietEnabled} onChange={(v) => ctl.updateSettings({ quietEnabled: v })} label="Horário silencioso" />
        </Row>
        {s.quietEnabled && (
          <div className="flex items-center gap-2 py-3 text-sm">
            <input
              type="time"
              value={s.quietStart}
              onChange={(e) => ctl.updateSettings({ quietStart: e.target.value })}
              className="flex-1 rounded-xl bg-slate-100 px-3 py-2"
            />
            <span className="text-slate-400">até</span>
            <input
              type="time"
              value={s.quietEnd}
              onChange={(e) => ctl.updateSettings({ quietEnd: e.target.value })}
              className="flex-1 rounded-xl bg-slate-100 px-3 py-2"
            />
          </div>
        )}
      </div>

      <div className="divide-y divide-slate-100 rounded-3xl bg-white px-4 shadow-sm ring-1 ring-slate-100">
        <Row title="Modo demonstração" sub="Minutos viram segundos (60x mais rápido)">
          <Toggle on={s.speed === 60} onChange={(v) => ctl.updateSettings({ speed: v ? 60 : 1 })} label="Modo demonstração" />
        </Row>
        <Row
          title="Notificações do sistema"
          sub={
            ctl.permission === "granted"
              ? "Permitidas ✓"
              : ctl.permission === "denied"
                ? "Bloqueadas no navegador"
                : ctl.permission === "unsupported"
                  ? "Não suportado aqui"
                  : "Permissão necessária"
          }
        >
          {ctl.permission === "default" && (
            <button
              onClick={ctl.requestPermission}
              className="rounded-full bg-slate-900 px-3 py-1.5 text-xs font-semibold text-white"
            >
              Permitir
            </button>
          )}
        </Row>
      </div>

      <button
        onClick={ctl.restoreDefaults}
        className="w-full rounded-2xl bg-white py-3 text-sm font-semibold text-slate-700 shadow-sm ring-1 ring-slate-100 active:scale-[0.98]"
      >
        Restaurar padrões (20 min · 1h · 1h30 · 25/5)
      </button>
    </div>
  );
}

/* ---------------------------- Heads-up ---------------------------- */

function HeadsUp({ ctl }: { ctl: Ctl }) {
  const list = ctl.alerts.slice(-2);
  return (
    <div className="pointer-events-none absolute inset-x-0 top-8 z-20 space-y-2 px-2.5">
      {list.map((a) => (
        <div
          key={a.key}
          className="pointer-events-auto animate-[slide_.35s_ease-out] rounded-3xl bg-slate-900/95 p-3.5 text-white shadow-2xl backdrop-blur"
        >
          <div className="flex items-start gap-3">
            <div className={cn("flex h-9 w-9 shrink-0 items-center justify-center rounded-full text-lg", THEME[a.color].bg)}>
              {a.emoji}
            </div>
            <div className="min-w-0 flex-1">
              <div className="text-[10px] uppercase tracking-wide text-slate-400">
                {a.kind === "pomodoro" ? "Pomodoro" : "Pausa"} · agora
              </div>
              <p className="text-sm font-semibold">{a.title}</p>
              <p className="text-xs leading-snug text-slate-300">{a.body}</p>
            </div>
          </div>
          <div className="mt-2.5 flex gap-2 pl-12 text-xs font-semibold">
            {a.kind === "reminder" ? (
              <>
                <button onClick={() => ctl.complete(a.key)} className="rounded-full bg-white px-3 py-1.5 text-slate-900">
                  ✓ Feito
                </button>
                <button onClick={() => ctl.snooze(a.key, 5)} className="rounded-full bg-white/15 px-3 py-1.5">
                  Adiar 5 min
                </button>
                <button onClick={() => ctl.dismiss(a.key)} className="rounded-full px-2 py-1.5 text-slate-400">
                  Dispensar
                </button>
              </>
            ) : (
              <button onClick={() => ctl.dismiss(a.key)} className="rounded-full bg-white px-4 py-1.5 text-slate-900">
                Ok
              </button>
            )}
          </div>
        </div>
      ))}
    </div>
  );
}

/* ---------------------------- Phone ---------------------------- */

type Tab = "home" | "pomo" | "settings";

export default function Phone({ ctl }: { ctl: Ctl }) {
  const [tab, setTab] = useState<Tab>("home");
  const clock = new Date(ctl.now).toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" });
  const titles: Record<Tab, [string, string]> = {
    home: ["Pausa", "Cuide de você enquanto trabalha"],
    pomo: ["Pomodoro", "Foco em blocos, descanso garantido"],
    settings: ["Ajustes", "Personalize seus lembretes"],
  };
  return (
    <div className="relative mx-auto h-[720px] w-[360px] max-w-full shrink-0 rounded-[2.8rem] bg-slate-900 p-2.5 shadow-2xl shadow-slate-900/30">
      <div className="relative flex h-full flex-col overflow-hidden rounded-[2.2rem] bg-slate-50">
        <div className="flex items-center justify-between px-6 pb-1 pt-2.5 text-[11px] font-semibold text-slate-700">
          <span>{clock}</span>
          <div className="absolute left-1/2 top-2 h-4 w-4 -translate-x-1/2 rounded-full bg-slate-900" />
          <span>📶 🔋</span>
        </div>

        <HeadsUp ctl={ctl} />

        <header className="px-5 pb-3 pt-3">
          <h2 className="text-2xl font-bold tracking-tight text-slate-900">{titles[tab][0]}</h2>
          <p className="text-xs text-slate-500">{titles[tab][1]}</p>
        </header>

        <main className="flex-1 overflow-y-auto">
          {tab === "home" && <HomeScreen ctl={ctl} />}
          {tab === "pomo" && <PomodoroScreen ctl={ctl} />}
          {tab === "settings" && <SettingsScreen ctl={ctl} />}
        </main>

        <nav className="flex border-t border-slate-200 bg-white pb-3 pt-1.5">
          {(
            [
              ["home", "⏰", "Lembretes"],
              ["pomo", "🍅", ctl.pomo.running ? "Pomodoro •" : "Pomodoro"],
              ["settings", "⚙️", "Ajustes"],
            ] as const
          ).map(([k, icon, label]) => (
            <button
              key={k}
              onClick={() => setTab(k)}
              className={cn(
                "flex flex-1 flex-col items-center gap-0.5 py-1 text-[11px] font-medium",
                tab === k ? "text-slate-900" : "text-slate-400",
              )}
            >
              <span className={cn("rounded-full px-5 py-0.5 text-lg", tab === k && "bg-slate-100")}>{icon}</span>
              {label}
            </button>
          ))}
        </nav>
        <div className="mx-auto mb-1.5 h-1 w-28 rounded-full bg-slate-300" />
      </div>
    </div>
  );
}
