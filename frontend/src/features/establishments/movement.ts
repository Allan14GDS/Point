import type { EstablishmentSummary } from "./types";

/** Nível de movimento derivado do status e dos check-ins da noite. */
export type MovementLevel = "closed" | "none" | "calm" | "moderate" | "high";

/** Limiares simples (pessoas com check-in na noite). Ajustáveis quando houver mais dados. */
const MODERATE_FROM = 3;
const HIGH_FROM = 8;

export interface Movement {
  level: MovementLevel;
  label: string;
  /** Barras do termômetro (0 a 3) e a cor delas. */
  bars: 0 | 1 | 2 | 3;
  barClass: string;
  /** Classes de cor do badge (fundo + texto). */
  tone: string;
}

const TONE = {
  neutral: "bg-peach text-muted",
  calm: "bg-ok-bg text-ok",
  hot: "bg-hot-bg text-hot",
};

export function movementOf(p: Pick<EstablishmentSummary, "checkinCount" | "status">): Movement {
  if (!p.status.open) return { level: "closed", label: "Fechado agora", bars: 0, barClass: "bg-muted/40", tone: TONE.neutral };
  if (p.checkinCount <= 0) return { level: "none", label: "Sem dados ainda", bars: 0, barClass: "bg-muted/40", tone: TONE.neutral };
  if (p.checkinCount < MODERATE_FROM) return { level: "calm", label: "Tranquilo agora", bars: 1, barClass: "bg-emerald-500", tone: TONE.calm };
  if (p.checkinCount < HIGH_FROM) return { level: "moderate", label: "Movimento moderado", bars: 2, barClass: "bg-amber-500", tone: TONE.hot };
  return { level: "high", label: "Movimento alto", bars: 3, barClass: "bg-brand", tone: TONE.hot };
}

/** Filtro rápido de clima na Home (client-side). */
export type VibeFilter = "all" | "calm" | "moderate" | "high";
export const VIBE_FILTERS: { id: VibeFilter; label: string }[] = [
  { id: "all", label: "Todos" },
  { id: "calm", label: "Tranquilo" },
  { id: "moderate", label: "Moderado" },
  { id: "high", label: "Agitado" },
];
