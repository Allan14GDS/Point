import { Link } from "react-router";
import { motion } from "framer-motion";
import { MessageCircle } from "lucide-react";
import { PlaceCover } from "@/components/PlaceCover";
import { EVENT_ICON } from "@/features/events/eventIcons";
import { formatEventDay, formatTime } from "@/lib/format";
import { CATEGORY_LABEL, type EstablishmentSummary } from "@/features/establishments/types";
import { movementOf } from "@/features/establishments/movement";
import { chatPath, pointPath } from "./EstablishmentCard";

/** "Em alta agora": o point aberto mais movimentado da noite, em destaque editorial. */
export function SpotlightBanner({ place }: { place: EstablishmentSummary }) {
  const movement = movementOf(place);
  const event = place.featuredEvent;
  const EventIcon = event ? EVENT_ICON[event.type] : null;
  const ongoing = event ? new Date(event.startsAt).getTime() <= Date.now() : false;
  const when = event
    ? ongoing
      ? "Rolando agora"
      : `${formatEventDay(event.startsAt, place.timezone)} às ${formatTime(event.startsAt, place.timezone)}`
    : "";

  return (
    <motion.section
      aria-labelledby="spotlight-title"
      initial={{ opacity: 0, height: 0 }}
      animate={{ opacity: 1, height: "auto" }}
      exit={{ opacity: 0, height: 0 }}
      transition={{ duration: 0.4, ease: [0.22, 1, 0.36, 1] }}
      className="overflow-hidden"
    >
      <div className="group relative mb-6 overflow-hidden rounded-3xl shadow-card">
        <PlaceCover category={place.category} slug={place.slug} showLabel={false} className="min-h-[300px] sm:min-h-[280px]">
          <div aria-hidden className="absolute inset-0 bg-gradient-to-r from-stone-950/90 via-stone-950/60 to-stone-950/10 max-sm:bg-gradient-to-t max-sm:from-stone-950/90 max-sm:via-stone-950/55 max-sm:to-stone-950/10" />
          <div className="absolute inset-0 flex flex-col justify-end gap-4 p-5 sm:max-w-[62%] sm:justify-center sm:p-9">
            <span className="inline-flex w-fit items-center gap-2 rounded-full bg-white/15 px-3 py-1.5 text-xs font-bold text-white backdrop-blur-md">
              <span aria-hidden className="radar relative size-2 rounded-full bg-emerald-400 text-emerald-400" />
              Ao vivo em {place.city}
            </span>
            <div>
              <p className="text-xs font-semibold tracking-wide text-white/75 uppercase">
                Em alta agora · {CATEGORY_LABEL[place.category]}
                {place.neighborhood ? ` · ${place.neighborhood}` : ""}
              </p>
              <h2 id="spotlight-title" className="mt-1 text-3xl leading-tight font-extrabold tracking-tight text-white sm:text-4xl">
                {place.name}
              </h2>
            </div>
            <div className="flex flex-wrap items-center gap-x-4 gap-y-2 text-sm font-semibold text-white">
              <span className="flex items-center gap-2">
                <span aria-hidden className="flex h-4 items-end gap-0.5">
                  {[1, 2, 3].map((n) => (
                    <span key={n} className={`w-1 rounded-full ${n <= movement.bars ? "bg-amber-400" : "bg-white/30"}`} style={{ height: 6 + n * 4 }} />
                  ))}
                </span>
                {movement.label} · {place.checkinCount} aqui
              </span>
              {event && EventIcon && (
                <span className="flex min-w-0 items-center gap-1.5 text-white/90">
                  <EventIcon size={15} strokeWidth={1.8} aria-hidden className="shrink-0 text-amber-300" />
                  <span className="truncate">{event.title}</span>
                  <span className="shrink-0 text-white/70 tabular-nums">· {when}</span>
                </span>
              )}
            </div>
            <div className="flex flex-wrap gap-2.5">
              <Link
                to={pointPath(place.id)}
                className="inline-flex min-h-11 items-center rounded-full bg-white px-5 text-sm font-bold text-ink shadow-soft transition-transform hover:scale-[1.03] active:scale-95"
              >
                Explorar point
                <span className="sr-only"> {place.name}</span>
              </Link>
              <Link
                to={chatPath(place.id)}
                className="inline-flex min-h-11 items-center gap-1.5 rounded-full border border-white/30 bg-white/15 px-5 text-sm font-bold text-white backdrop-blur-md transition-colors hover:bg-white/25"
              >
                <MessageCircle size={16} strokeWidth={1.8} aria-hidden />
                Abrir chat
                <span className="sr-only"> de {place.name}</span>
              </Link>
            </div>
          </div>
        </PlaceCover>
      </div>
    </motion.section>
  );
}
