import type { ReactNode } from "react";
import { Link } from "react-router";
import { AnimatePresence, motion } from "framer-motion";
import { Check, Star, Users } from "lucide-react";
import { EVENT_TYPE_LABEL, type EventItem, type RsvpStatus } from "@/features/events/api";
import { EVENT_ICON } from "@/features/events/eventIcons";
import { formatEventDay, formatEventRange, formatTime } from "@/lib/format";

const people = (n: number) => (n === 1 ? "1 pessoa" : `${n} pessoas`);

/** Cartão-ingresso de um evento: canhoto com dia/horário (fuso do local), contadores e RSVP tátil. */
const RSVP_BUTTONS = [
  { status: "INTERESTED", label: "Tenho interesse", activeLabel: "Interessado", Icon: Star },
  { status: "CONFIRMED", label: "Eu vou", activeLabel: "Eu vou", Icon: Check },
] as const satisfies readonly { status: RsvpStatus; label: string; activeLabel: string; Icon: typeof Star }[];

export function EventTicket({
  event,
  timeZone,
  busy,
  error,
  authenticated,
  from,
  venue,
  onToggle,
}: {
  event: EventItem;
  timeZone: string;
  busy: boolean;
  error: string | null;
  authenticated: boolean;
  from: string;
  /** Linha do local (agenda da cidade): nome e bairro clicáveis. */
  venue?: ReactNode;
  onToggle: (status: RsvpStatus) => void;
}) {
  const ongoing = new Date(event.startsAt).getTime() <= Date.now();
  const TypeIcon = EVENT_ICON[event.type];
  const counts = [
    event.confirmedCount > 0 && `${people(event.confirmedCount)} ${event.confirmedCount === 1 ? "vai" : "vão"}`,
    event.interestedCount > 0 && `${people(event.interestedCount)} ${event.interestedCount === 1 ? "interessada" : "interessadas"}`,
  ].filter(Boolean);

  return (
    <motion.li
      initial={{ opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      className="overflow-hidden rounded-2xl border border-line bg-canvas"
    >
      <div className="flex">
        {/* Canhoto do ingresso: dia e horário de início no fuso do local. */}
        <div className="flex w-24 shrink-0 flex-col items-center justify-center gap-0.5 border-r border-dashed border-line bg-hot-bg px-2 py-4 text-center">
          <span className="text-xs font-bold tracking-wide text-hot uppercase">{formatEventDay(event.startsAt, timeZone)}</span>
          <span className="text-xl font-extrabold tracking-tight text-ink tabular-nums">{formatTime(event.startsAt, timeZone)}</span>
        </div>
        <div className="min-w-0 flex-1 p-4">
          {venue}
          <p className="flex flex-wrap items-center gap-2 text-xs font-semibold tracking-wide text-muted uppercase">
            <TypeIcon size={14} strokeWidth={1.8} aria-hidden className="text-brand" />
            {EVENT_TYPE_LABEL[event.type]}
            {ongoing && <span className="rounded-full bg-brand px-2 py-0.5 text-[11px] font-bold text-on-brand normal-case">Rolando agora</span>}
          </p>
          <h3 className="mt-1 text-base font-bold tracking-tight break-words text-ink">{event.title}</h3>
          <p className="text-sm text-muted tabular-nums">{formatEventRange(event.startsAt, event.endsAt, timeZone)}</p>
          {event.description && <p className="mt-1.5 text-sm break-words text-muted">{event.description}</p>}
          <p className="mt-2.5 flex items-center gap-1.5 text-xs font-medium text-muted tabular-nums" aria-live="polite">
            <Users size={14} strokeWidth={1.8} aria-hidden />
            {counts.length > 0 ? counts.join(" · ") : "Seja a primeira pessoa a marcar presença."}
          </p>
        </div>
      </div>

      <div className="grid grid-cols-2 gap-2 border-t border-hair p-3">
        {RSVP_BUTTONS.map((b) => {
          const active = event.myRsvpStatus === b.status;
          const cls = `flex min-h-11 items-center justify-center gap-1.5 rounded-full px-3 text-sm font-bold whitespace-nowrap transition-colors ${
            active ? "bg-brand text-on-brand shadow-soft" : "border border-line bg-raised text-hot hover:bg-peach"
          }`;
          const content = (
            <>
              <AnimatePresence mode="popLayout" initial={false}>
                <motion.span
                  key={active ? "on" : "off"}
                  initial={{ scale: 0.4, rotate: -30, opacity: 0 }}
                  animate={{ scale: 1, rotate: 0, opacity: 1 }}
                  exit={{ scale: 0.4, opacity: 0 }}
                  transition={{ type: "spring", stiffness: 500, damping: 24 }}
                  className="flex"
                >
                  <b.Icon size={16} strokeWidth={1.8} aria-hidden fill={active && b.status === "INTERESTED" ? "currentColor" : "none"} />
                </motion.span>
              </AnimatePresence>
              {active ? b.activeLabel : b.label}
            </>
          );
          // Deslogado: o botão vira link para /entrar e o login volta a esta página.
          return authenticated ? (
            <motion.button
              key={b.status}
              type="button"
              aria-pressed={active}
              disabled={busy}
              whileTap={busy ? undefined : { scale: 0.95 }}
              onClick={() => onToggle(b.status)}
              className={`${cls} disabled:opacity-60`}
            >
              {content}
            </motion.button>
          ) : (
            <Link key={b.status} to="/entrar" state={{ from }} className={cls}>
              {content}
              <span className="sr-only"> (entre para marcar)</span>
            </Link>
          );
        })}
      </div>

      {error && (
        <p role="alert" className="px-4 pb-3 text-xs text-danger">
          {error}
        </p>
      )}
    </motion.li>
  );
}
