import { Moon } from "lucide-react";
import type { RegularHours, TonightOverride } from "@/features/establishments/types";

/** Segunda a domingo (o backend manda 0 = domingo ... 6 = sábado). */
const ORDER = [1, 2, 3, 4, 5, 6, 0];
const DAY_NAME = ["Domingo", "Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado"];

export const hhmm = (t: string | null) => (t ? t.slice(0, 5) : "");

/** "18:00 – 02:00", "24 horas" ou "Fechado". Os horários são o relógio de parede do local (sem conversão de fuso). */
export function hoursLabel(h: { closed: boolean; openTime: string | null; closeTime: string | null; closesNextDay: boolean }) {
  if (h.closed) return "Fechado";
  const open = hhmm(h.openTime);
  const close = hhmm(h.closeTime);
  if (open === close) return "24 horas";
  return `${open} – ${close}${h.closesNextDay ? " (dia seguinte)" : ""}`;
}

/** Dia da semana (0-6) de uma data operacional "YYYY-MM-DD", sem passar pelo fuso do aparelho. */
const dayOfWeekOf = (isoDate: string) => new Date(`${isoDate}T12:00:00Z`).getUTCDay();

export function HoursGrid({
  hours,
  operationalDate,
  override,
}: {
  hours: RegularHours[];
  /** Noite operacional atual: a linha dela fica em destaque (madrugada conta como a noite anterior). */
  operationalDate: string;
  override: TonightOverride | null;
}) {
  const byDay = new Map(hours.map((h) => [h.dayOfWeek, h]));
  const tonight = dayOfWeekOf(operationalDate);

  return (
    <section aria-labelledby="hours-title" className="rounded-2xl border border-line bg-card p-5 shadow-soft">
      <h2 id="hours-title" className="mb-2 text-base font-bold tracking-tight text-ink">
        Horários da semana
      </h2>
      <ul className="divide-y divide-hair">
        {ORDER.map((dow) => {
          const row = byDay.get(dow);
          const isTonight = dow === tonight;
          const effective = isTonight && override ? override : row;
          return (
            <li
              key={dow}
              aria-current={isTonight ? "date" : undefined}
              className={`flex items-center justify-between gap-3 py-2.5 text-sm ${
                isTonight ? "-mx-2 rounded-xl border-y-0 bg-peach px-2 font-semibold light:bg-[#FFF7F0] text-ink" : "text-muted"
              }`}
            >
              <span className="flex items-center gap-2">
                <span aria-hidden className={`size-1.5 rounded-full ${isTonight ? "bg-brand" : "bg-transparent"}`} />
                {DAY_NAME[dow]}
                {isTonight && <span className="rounded-full bg-brand px-2 py-0.5 text-[11px] font-bold text-on-brand">Hoje</span>}
              </span>
              <span className="text-right tabular-nums">
                {effective ? hoursLabel(effective) : "Fechado"}
                {isTonight && override && (
                  <span className="block text-[11px] font-medium text-hot">exceção{override.reason ? ` · ${override.reason}` : ""}</span>
                )}
              </span>
            </li>
          );
        })}
      </ul>
      <p className="mt-3 flex items-start gap-1.5 text-xs text-muted">
        <Moon size={14} strokeWidth={1.8} aria-hidden className="mt-px shrink-0" />
        Madrugada até as 06:00 faz parte da noite anterior. Horários no fuso do local.
      </p>
    </section>
  );
}
