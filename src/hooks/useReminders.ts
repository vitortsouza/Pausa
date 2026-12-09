import { useCallback, useEffect, useRef, useState } from "react";
import { CUSTOM_COLORS, type ThemeKey } from "../theme";

export type Reminder = {
  id: string;
  title: string;
  body: string;
  emoji: string;
  intervalMin: number;
  defaultMin: number;
  enabled: boolean;
  builtin: boolean;
  color: ThemeKey;
  nextAt: number;
};

export type Settings = {
  speed: 1 | 60;
  sound: boolean;
  vibrate: boolean;
  quietEnabled: boolean;
  quietStart: string;
  quietEnd: string;
  breakResets: boolean;
};

export type Alert = {
  key: string;
  kind: "reminder" | "pomodoro";
  reminderId?: string;
  title: string;
  body: string;
  emoji: string;
  color: ThemeKey;
  at: number;
};

export type Stats = { date: string; counts: Record<string, number>; pomodoros: number };

export type PomoPhase = "focus" | "short" | "long";
export type PomoCfg = { focus: number; short: number; long: number; every: number };
export type PomoState = { phase: PomoPhase; running: boolean; endsAt: number; leftMs: number; cycle: number };

const STORAGE_KEY = "pausa.v2";

const DEFAULTS: Omit<Reminder, "nextAt">[] = [
  {
    id: "eyes",
    title: "Descanse os olhos",
    body: "Regra 20-20-20: olhe para algo a 6 metros por 20 segundos.",
    emoji: "👀",
    intervalMin: 20,
    defaultMin: 20,
    enabled: true,
    builtin: true,
    color: "violet",
  },
  {
    id: "water",
    title: "Beba água",
    body: "Hora de hidratar! Um copo de água faz bem.",
    emoji: "💧",
    intervalMin: 60,
    defaultMin: 60,
    enabled: true,
    builtin: true,
    color: "sky",
  },
  {
    id: "stretch",
    title: "Alongue-se",
    body: "Levante, estique pescoço, ombros e costas por 2 minutos.",
    emoji: "🧘",
    intervalMin: 90,
    defaultMin: 90,
    enabled: true,
    builtin: true,
    color: "emerald",
  },
];

const DEFAULT_SETTINGS: Settings = {
  speed: 1,
  sound: true,
  vibrate: true,
  quietEnabled: false,
  quietStart: "22:00",
  quietEnd: "07:00",
  breakResets: true,
};

const DEFAULT_POMO: PomoCfg = { focus: 25, short: 5, long: 15, every: 4 };

const today = () => new Date().toISOString().slice(0, 10);
const emptyStats = (): Stats => ({ date: today(), counts: {}, pomodoros: 0 });

type Saved = {
  reminders: Omit<Reminder, "nextAt" | "defaultMin">[];
  settings: Settings;
  stats: Stats;
  pomoCfg: PomoCfg;
};

function load(): Saved | null {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    return raw ? (JSON.parse(raw) as Saved) : null;
  } catch {
    return null;
  }
}

export function formatInterval(min: number) {
  if (min < 60) return `${min} min`;
  const h = Math.floor(min / 60);
  const m = min % 60;
  return m === 0 ? `${h}h` : `${h}h${String(m).padStart(2, "0")}`;
}

export function formatRemaining(ms: number) {
  const total = Math.max(0, Math.ceil(ms / 1000));
  const h = Math.floor(total / 3600);
  const m = Math.floor((total % 3600) / 60);
  const s = total % 60;
  const mm = String(m).padStart(2, "0");
  const ss = String(s).padStart(2, "0");
  return h > 0 ? `${h}:${mm}:${ss}` : `${mm}:${ss}`;
}

const toMinutes = (hhmm: string) => {
  const [h, m] = hhmm.split(":").map(Number);
  return h * 60 + m;
};

function isQuiet(ts: number, s: Settings) {
  if (!s.quietEnabled) return false;
  const d = new Date(ts);
  const cur = d.getHours() * 60 + d.getMinutes();
  const a = toMinutes(s.quietStart);
  const b = toMinutes(s.quietEnd);
  return a <= b ? cur >= a && cur < b : cur >= a || cur < b;
}

function beep() {
  try {
    const Ctx = window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
    const ctx = new Ctx();
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.type = "sine";
    osc.frequency.value = 880;
    gain.gain.setValueAtTime(0.0001, ctx.currentTime);
    gain.gain.exponentialRampToValueAtTime(0.25, ctx.currentTime + 0.02);
    gain.gain.exponentialRampToValueAtTime(0.0001, ctx.currentTime + 0.6);
    osc.connect(gain).connect(ctx.destination);
    osc.start();
    osc.stop(ctx.currentTime + 0.65);
    setTimeout(() => ctx.close(), 900);
  } catch {
    /* ignore */
  }
}

function nextPhase(p: Pick<PomoState, "phase" | "cycle">, cfg: PomoCfg) {
  if (p.phase === "focus") {
    const cycle = p.cycle + 1;
    return { phase: (cycle % cfg.every === 0 ? "long" : "short") as PomoPhase, cycle };
  }
  return { phase: "focus" as PomoPhase, cycle: p.phase === "long" ? 0 : p.cycle };
}

export function useReminders() {
  const saved = useRef(load()).current;
  const startNow = Date.now();
  const startSpeed = saved?.settings?.speed ?? 1;

  const [settings, setSettings] = useState<Settings>({ ...DEFAULT_SETTINGS, ...saved?.settings });
  const [pomoCfg, setPomoCfg] = useState<PomoCfg>(saved?.pomoCfg ?? DEFAULT_POMO);
  const [reminders, setReminders] = useState<Reminder[]>(() => {
    const list: Omit<Reminder, "nextAt">[] = DEFAULTS.map((d) => {
      const s = saved?.reminders?.find((x) => x.id === d.id);
      return { ...d, intervalMin: s?.intervalMin ?? d.intervalMin, enabled: s?.enabled ?? d.enabled };
    });
    saved?.reminders
      ?.filter((x) => !x.builtin)
      .forEach((c) => list.push({ ...c, defaultMin: c.intervalMin }));
    return list.map((r) => ({ ...r, nextAt: startNow + (r.intervalMin * 60000) / startSpeed }));
  });
  const [stats, setStats] = useState<Stats>(() =>
    saved?.stats && saved.stats.date === today() ? saved.stats : emptyStats(),
  );
  const [pomo, setPomo] = useState<PomoState>(() => ({
    phase: "focus",
    running: false,
    endsAt: 0,
    leftMs: ((saved?.pomoCfg?.focus ?? DEFAULT_POMO.focus) * 60000) / startSpeed,
    cycle: 0,
  }));
  const [running, setRunning] = useState(true);
  const [now, setNow] = useState(startNow);
  const [alerts, setAlerts] = useState<Alert[]>([]);
  const [permission, setPermission] = useState<NotificationPermission | "unsupported">(
    typeof Notification === "undefined" ? "unsupported" : Notification.permission,
  );

  const settingsRef = useRef(settings);
  settingsRef.current = settings;
  const pomoCfgRef = useRef(pomoCfg);
  pomoCfgRef.current = pomoCfg;

  // persist
  useEffect(() => {
    const data: Saved = {
      reminders: reminders.map(({ nextAt: _n, defaultMin: _d, ...r }) => r),
      settings,
      stats,
      pomoCfg,
    };
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(data));
    } catch {
      /* ignore */
    }
  }, [reminders, settings, stats, pomoCfg]);

  // clock
  useEffect(() => {
    const t = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(t);
  }, []);

  const msFor = useCallback((min: number, speed = settingsRef.current.speed) => (min * 60000) / speed, []);

  const raise = useCallback((a: Omit<Alert, "key" | "at">, tag: string) => {
    const s = settingsRef.current;
    setAlerts((list) => [...list, { ...a, key: `${tag}-${Date.now()}`, at: Date.now() }]);
    if (s.sound) beep();
    if (s.vibrate && "vibrate" in navigator) navigator.vibrate?.([200, 100, 200]);
    if (typeof Notification !== "undefined" && Notification.permission === "granted") {
      try {
        new Notification(`${a.emoji} ${a.title}`, { body: a.body, tag });
      } catch {
        /* some contexts block the constructor */
      }
    }
  }, []);

  const fire = useCallback(
    (r: Reminder) =>
      raise(
        { kind: "reminder", reminderId: r.id, title: r.title, body: r.body, emoji: r.emoji, color: r.color },
        r.id,
      ),
    [raise],
  );

  // main tick logic
  useEffect(() => {
    const quiet = isQuiet(now, settingsRef.current);
    let resetIds: string[] = [];

    // pomodoro phase end
    if (pomo.running && now >= pomo.endsAt) {
      const cfg = pomoCfgRef.current;
      const nx = nextPhase(pomo, cfg);
      const dur = msFor(cfg[nx.phase]);
      setPomo({ phase: nx.phase, cycle: nx.cycle, running: true, endsAt: now + dur, leftMs: dur });
      if (pomo.phase === "focus") {
        setStats((s) => {
          const base = s.date === today() ? s : emptyStats();
          return { ...base, pomodoros: base.pomodoros + 1 };
        });
      }
      if (nx.phase !== "focus" && settingsRef.current.breakResets) {
        resetIds = nx.phase === "long" ? ["eyes", "stretch", "water"] : ["eyes"];
      }
      if (!quiet) {
        if (nx.phase === "focus") {
          raise(
            { kind: "pomodoro", title: "Volte ao foco", body: `Novo bloco de foco de ${formatInterval(cfg.focus)}.`, emoji: "🍅", color: "rose" },
            "pomo",
          );
        } else {
          raise(
            {
              kind: "pomodoro",
              title: nx.phase === "long" ? "Pausa longa!" : "Pausa curta",
              body: `Levante, respire e descanse ${formatInterval(cfg[nx.phase])}.`,
              emoji: nx.phase === "long" ? "🌴" : "☕",
              color: nx.phase === "long" ? "sky" : "emerald",
            },
            "pomo",
          );
        }
      }
    }

    // reminders
    if (running) {
      const due = reminders.filter((r) => r.enabled && now >= r.nextAt);
      if (due.length || resetIds.length) {
        setReminders((rs) =>
          rs.map((r) => {
            if (due.some((d) => d.id === r.id)) return { ...r, nextAt: now + msFor(r.intervalMin) };
            if (resetIds.includes(r.id)) return { ...r, nextAt: now + msFor(r.intervalMin) };
            return r;
          }),
        );
        if (!quiet) due.filter((d) => !resetIds.includes(d.id)).forEach(fire);
      }
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [now]);

  const update = (id: string, patch: Partial<Pick<Reminder, "intervalMin" | "enabled">>) =>
    setReminders((rs) =>
      rs.map((r) => {
        if (r.id !== id) return r;
        const next = { ...r, ...patch };
        next.intervalMin = Math.min(480, Math.max(1, Math.round(next.intervalMin)));
        next.nextAt = Date.now() + msFor(next.intervalMin);
        return next;
      }),
    );

  const addCustom = (input: { title: string; emoji: string; intervalMin: number; body?: string }) =>
    setReminders((rs) => {
      const customs = rs.filter((r) => !r.builtin).length;
      const min = Math.min(480, Math.max(1, Math.round(input.intervalMin)));
      return [
        ...rs,
        {
          id: `c-${Date.now()}`,
          title: input.title.trim() || "Meu lembrete",
          body: input.body?.trim() || `Hora de: ${input.title.trim() || "seu lembrete"}`,
          emoji: input.emoji,
          intervalMin: min,
          defaultMin: min,
          enabled: true,
          builtin: false,
          color: CUSTOM_COLORS[customs % CUSTOM_COLORS.length],
          nextAt: Date.now() + msFor(min),
        },
      ];
    });

  const remove = (id: string) => setReminders((rs) => rs.filter((r) => r.id !== id || r.builtin));

  const resetAll = (speed = settingsRef.current.speed) =>
    setReminders((rs) => rs.map((r) => ({ ...r, nextAt: Date.now() + msFor(r.intervalMin, speed) })));

  const pomoReset = (cfg = pomoCfgRef.current, speed = settingsRef.current.speed) =>
    setPomo({ phase: "focus", running: false, endsAt: 0, leftMs: msFor(cfg.focus, speed), cycle: 0 });

  const updateSettings = (patch: Partial<Settings>) => {
    setSettings((s) => ({ ...s, ...patch }));
    if (patch.speed) {
      resetAll(patch.speed);
      pomoReset(pomoCfgRef.current, patch.speed);
    }
  };

  const updatePomoCfg = (patch: Partial<PomoCfg>) => {
    const next = { ...pomoCfgRef.current, ...patch };
    next.focus = Math.min(120, Math.max(1, next.focus));
    next.short = Math.min(60, Math.max(1, next.short));
    next.long = Math.min(90, Math.max(1, next.long));
    next.every = Math.min(8, Math.max(2, next.every));
    setPomoCfg(next);
    pomoReset(next);
  };

  const pomoToggle = () =>
    setPomo((p) =>
      p.running
        ? { ...p, running: false, leftMs: Math.max(0, p.endsAt - Date.now()) }
        : { ...p, running: true, endsAt: Date.now() + p.leftMs },
    );

  const pomoSkip = () => {
    const cfg = pomoCfgRef.current;
    setPomo((p) => {
      const nx = nextPhase(p, cfg);
      const dur = msFor(cfg[nx.phase]);
      return { phase: nx.phase, cycle: nx.cycle, running: p.running, endsAt: Date.now() + dur, leftMs: dur };
    });
  };

  const toggleRunning = () => {
    setRunning((v) => {
      if (!v) resetAll();
      return !v;
    });
  };

  const restoreDefaults = () => {
    setReminders((rs) =>
      rs.map((r) =>
        r.builtin ? { ...r, intervalMin: r.defaultMin, enabled: true, nextAt: Date.now() + msFor(r.defaultMin) } : r,
      ),
    );
    setPomoCfg(DEFAULT_POMO);
    pomoReset(DEFAULT_POMO);
  };

  const dismiss = (key: string) => setAlerts((a) => a.filter((x) => x.key !== key));

  const complete = (key: string) => {
    const al = alerts.find((a) => a.key === key);
    if (al?.reminderId) {
      const id = al.reminderId;
      setStats((s) => {
        const base = s.date === today() ? s : emptyStats();
        return { ...base, counts: { ...base.counts, [id]: (base.counts[id] ?? 0) + 1 } };
      });
    }
    dismiss(key);
  };

  const snooze = (key: string, minutes = 5) => {
    const al = alerts.find((a) => a.key === key);
    if (al?.reminderId) {
      setReminders((rs) =>
        rs.map((r) => (r.id === al.reminderId ? { ...r, nextAt: Date.now() + msFor(minutes) } : r)),
      );
    }
    dismiss(key);
  };

  const triggerNow = (id: string) => {
    const r = reminders.find((x) => x.id === id);
    if (r) fire(r);
  };

  const requestPermission = async () => {
    if (typeof Notification === "undefined") return;
    try {
      setPermission(await Notification.requestPermission());
    } catch {
      /* ignore */
    }
  };

  return {
    reminders,
    settings,
    stats,
    running,
    now,
    alerts,
    permission,
    pomo,
    pomoCfg,
    update,
    addCustom,
    remove,
    updateSettings,
    updatePomoCfg,
    pomoToggle,
    pomoSkip,
    pomoReset: () => pomoReset(),
    toggleRunning,
    restoreDefaults,
    complete,
    snooze,
    dismiss,
    triggerNow,
    requestPermission,
    msFor,
  };
}
