import { motion, useReducedMotion } from "framer-motion";
import { formatTime, formatUpcoming } from "@/lib/format";
import type { OperatingStatus } from "@/features/establishments/types";

export function statusLabel(status: OperatingStatus, timeZone: string): string {
  if (status.open && status.closesAt) return `Aberto até ${formatTime(status.closesAt, timeZone)}`;
  if (status.nextOpensAt) return `Fechado · abre ${formatUpcoming(status.nextOpensAt, timeZone)}`;
  return "Fechado";
}

/** Selo de status do chat. O status vem do backend; os horários são exibidos no fuso IANA do local. */
export function ChatStatusBadge({ status, timeZone }: { status: OperatingStatus; timeZone: string }) {
  const reduceMotion = useReducedMotion();

  return (
    <span
      className={`inline-flex items-center gap-2 rounded-full px-3 py-1 text-xs font-semibold tabular-nums ${
        status.open ? "bg-ok-bg text-ok" : "bg-peach text-muted"
      }`}
    >
      <span className="relative flex size-2" aria-hidden>
        {status.open && !reduceMotion && (
          <motion.span
            className="absolute inline-flex size-full rounded-full bg-ok"
            animate={{ scale: [1, 2.2], opacity: [0.6, 0] }}
            transition={{ duration: 1.4, repeat: Infinity, ease: "easeOut" }}
          />
        )}
        <span className={`relative inline-flex size-2 rounded-full ${status.open ? "bg-ok" : "bg-muted/50"}`} />
      </span>
      <span>{statusLabel(status, timeZone)}</span>
      {status.reason && <span className="text-hot">· {status.reason}</span>}
    </span>
  );
}
