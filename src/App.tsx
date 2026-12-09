import { useState } from "react";
import Phone from "./components/Phone";
import Plan from "./components/Plan";
import { useReminders } from "./hooks/useReminders";
import { cn } from "./utils/cn";

export default function App() {
  const ctl = useReminders();
  const [tab, setTab] = useState<"proto" | "plan">("proto");

  return (
    <div className="min-h-screen bg-gradient-to-b from-slate-100 to-slate-200 text-slate-900">
      <header className="sticky top-0 z-30 border-b border-slate-200 bg-white/80 backdrop-blur">
        <div className="mx-auto flex max-w-5xl items-center justify-between gap-3 px-4 py-3">
          <div className="flex items-center gap-2">
            <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-slate-900 text-lg">🌿</span>
            <div className="leading-tight">
              <p className="font-bold">Pausaí</p>
              <p className="hidden text-xs text-slate-500 sm:block">Lembretes de saúde para Android</p>
            </div>
          </div>
          <div className="flex rounded-full bg-slate-100 p-1 text-sm font-semibold">
            {(
              [
                ["proto", "📱 Protótipo"],
                ["plan", "📋 Plano"],
              ] as const
            ).map(([k, label]) => (
              <button
                key={k}
                onClick={() => setTab(k)}
                className={cn(
                  "rounded-full px-4 py-1.5 transition",
                  tab === k ? "bg-slate-900 text-white shadow" : "text-slate-600",
                )}
              >
                {label}
              </button>
            ))}
          </div>
        </div>
      </header>

      <main className="mx-auto max-w-5xl px-4 py-8">
        {tab === "proto" ? (
          <div className="flex flex-col items-center gap-10 lg:flex-row lg:items-start lg:justify-center">
            <Phone ctl={ctl} />
            <aside className="w-full max-w-md space-y-4">
              <h1 className="text-3xl font-extrabold tracking-tight">Teste o comportamento do app</h1>
              <p className="text-slate-600">
                Este protótipo funciona de verdade: os temporizadores rodam e disparam notificações nos intervalos que
                você configurar.
              </p>
              <ol className="space-y-3 rounded-3xl bg-white p-5 text-sm text-slate-600 shadow-sm ring-1 ring-slate-100">
                <li>
                  <b className="text-slate-900">1.</b> Em <b>Ajustes</b>, ative o <b>Modo demonstração</b> para que
                  minutos virem segundos e você veja os avisos rapidamente.
                </li>
                <li>
                  <b className="text-slate-900">2.</b> Toque em um cartão para mudar o intervalo (20 min, 1h e 1h30 são
                  os padrões).
                </li>
                <li>
                  <b className="text-slate-900">3.</b> Use “Testar agora” para ver a notificação com os botões{" "}
                  <i>Feito</i> e <i>Adiar</i>. Crie lembretes próprios em “＋ Novo lembrete personalizado”.
                </li>
                <li>
                  <b className="text-slate-900">3b.</b> Na aba <b>Pomodoro</b>, inicie o foco, ajuste as durações ou
                  use ⏭ para pular de fase e ver os avisos de pausa.
                </li>
                <li>
                  <b className="text-slate-900">4.</b> Permita notificações do navegador para vê-las também fora desta
                  janela.
                </li>
              </ol>
              {ctl.permission === "default" && (
                <button
                  onClick={ctl.requestPermission}
                  className="w-full rounded-2xl bg-slate-900 py-3 font-semibold text-white active:scale-[0.99]"
                >
                  🔔 Permitir notificações do navegador
                </button>
              )}
              <button
                onClick={() => setTab("plan")}
                className="w-full rounded-2xl bg-white py-3 font-semibold text-slate-800 ring-1 ring-slate-200 active:scale-[0.99]"
              >
                Ver o plano técnico do app Android →
              </button>
              <p className="text-xs text-slate-500">
                Obs.: no app Android real, os avisos são agendados com AlarmManager e continuam chegando com o app
                fechado. Aqui, os timers só rodam enquanto esta página está aberta.
              </p>
            </aside>
          </div>
        ) : (
          <Plan />
        )}
      </main>
    </div>
  );
}
