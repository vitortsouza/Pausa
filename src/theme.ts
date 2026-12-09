export type ThemeKey = "violet" | "sky" | "emerald" | "amber" | "rose" | "orange" | "indigo" | "teal";

export const THEME: Record<
  ThemeKey,
  { bg: string; soft: string; text: string; stroke: string; ring: string }
> = {
  violet: { bg: "bg-violet-500", soft: "bg-violet-50", text: "text-violet-600", stroke: "stroke-violet-500", ring: "ring-violet-200" },
  sky: { bg: "bg-sky-500", soft: "bg-sky-50", text: "text-sky-600", stroke: "stroke-sky-500", ring: "ring-sky-200" },
  emerald: { bg: "bg-emerald-500", soft: "bg-emerald-50", text: "text-emerald-600", stroke: "stroke-emerald-500", ring: "ring-emerald-200" },
  amber: { bg: "bg-amber-500", soft: "bg-amber-50", text: "text-amber-600", stroke: "stroke-amber-500", ring: "ring-amber-200" },
  rose: { bg: "bg-rose-500", soft: "bg-rose-50", text: "text-rose-600", stroke: "stroke-rose-500", ring: "ring-rose-200" },
  orange: { bg: "bg-orange-500", soft: "bg-orange-50", text: "text-orange-600", stroke: "stroke-orange-500", ring: "ring-orange-200" },
  indigo: { bg: "bg-indigo-500", soft: "bg-indigo-50", text: "text-indigo-600", stroke: "stroke-indigo-500", ring: "ring-indigo-200" },
  teal: { bg: "bg-teal-500", soft: "bg-teal-50", text: "text-teal-600", stroke: "stroke-teal-500", ring: "ring-teal-200" },
};

export const CUSTOM_COLORS: ThemeKey[] = ["amber", "rose", "orange", "indigo", "teal"];
