/** Fuso do aparelho, usado só quando o local não informa o seu. */
const formatter = (timeZone: string | undefined, options: Intl.DateTimeFormatOptions) =>
  new Intl.DateTimeFormat("pt-BR", { ...options, timeZone });

/** "23:30" no fuso IANA informado (o do estabelecimento); sem fuso, o do aparelho. */
export const formatTime = (iso: string, timeZone?: string) =>
  formatter(timeZone, { hour: "2-digit", minute: "2-digit" }).format(new Date(iso));

/** Dia do calendário (aaaa-mm-dd) do instante no fuso informado, como número de dias para comparar. */
function dayIndex(date: Date, timeZone?: string): number {
  const parts = formatter(timeZone, { year: "numeric", month: "numeric", day: "numeric" }).formatToParts(date);
  const get = (type: string) => Number(parts.find((p) => p.type === type)?.value);
  return Math.floor(Date.UTC(get("year"), get("month") - 1, get("day")) / 86_400_000);
}

/**
 * "às 22:00" hoje, "amanhã às 22:00", "sex. às 22:00" nos próximos dias — tudo no fuso do local,
 * inclusive a decisão de "hoje/amanhã" (a virada do dia é a do estabelecimento, não a do aparelho).
 */
export function formatUpcoming(iso: string, timeZone?: string, now = new Date()): string {
  const date = new Date(iso);
  const diff = dayIndex(date, timeZone) - dayIndex(now, timeZone);
  const time = formatTime(iso, timeZone);
  if (diff <= 0) return `às ${time}`;
  if (diff === 1) return `amanhã às ${time}`;
  return `${formatter(timeZone, { weekday: "short" }).format(date)} às ${time}`;
}

/**
 * Dia do evento no fuso do local: "Hoje", "Amanhã" ou "sex., 18/12". Usa o calendário do estabelecimento
 * (um evento às 01:00 de sábado em Recife é "sábado", mesmo que no aparelho ainda seja sexta).
 */
export function formatEventDay(iso: string, timeZone?: string, now = new Date()): string {
  const date = new Date(iso);
  const diff = dayIndex(date, timeZone) - dayIndex(now, timeZone);
  if (diff === 0) return "Hoje";
  if (diff === 1) return "Amanhã";
  const weekday = formatter(timeZone, { weekday: "short" }).format(date);
  return `${weekday}, ${formatter(timeZone, { day: "2-digit", month: "2-digit" }).format(date)}`;
}

/** "22:00 – 05:00" (ou só "22:00" sem término), tudo no fuso do local. */
export function formatEventRange(startIso: string, endIso: string | null, timeZone?: string): string {
  const start = formatTime(startIso, timeZone);
  return endIso ? `${start} – ${formatTime(endIso, timeZone)}` : start;
}

/** Data pura ("2026-12-18") como "sex., 18/12", sem passar pelo fuso do aparelho. */
export function formatDateOnly(isoDate: string): string {
  const d = new Date(`${isoDate}T12:00:00Z`);
  const weekday = new Intl.DateTimeFormat("pt-BR", { weekday: "short", timeZone: "UTC" }).format(d);
  const day = new Intl.DateTimeFormat("pt-BR", { day: "2-digit", month: "2-digit", timeZone: "UTC" }).format(d);
  return `${weekday}, ${day}`;
}

/** Hoje (aaaa-mm-dd) no fuso informado: a data mínima das exceções, que usam o calendário do local. */
export function todayIn(timeZone: string, now = new Date()): string {
  return new Intl.DateTimeFormat("en-CA", { timeZone, year: "numeric", month: "2-digit", day: "2-digit" }).format(now);
}
