import { Link } from "react-router";
import { motion, useReducedMotion, type Variants } from "framer-motion";
import { Flame, Users } from "lucide-react";
import { CoverStatusPill, PlaceCover } from "@/components/PlaceCover";
import { EVENT_TYPE_LABEL } from "@/features/events/api";
import { EVENT_ICON } from "@/features/events/eventIcons";
import { formatEventDay, formatTime } from "@/lib/format";
import {
  CATEGORY_LABEL,
  priceLabel,
  type EstablishmentSummary,
} from "@/features/establishments/types";
import { movementOf } from "@/features/establishments/movement";

export const pointPath = (establishmentId: string) => `/estabelecimentos/${establishmentId}`;
export const chatPath = (establishmentId: string) => `/estabelecimentos/${establishmentId}/chat`;

/** Entrada em cascata: o pai (lista) orquestra o stagger de 0.05s; cada card sobe com spring natural. */
export const LIST_VARIANTS: Variants = {
  hidden: {},
  show: { transition: { staggerChildren: 0.05 } },
};
const ITEM_VARIANTS: Variants = {
  hidden: { opacity: 0, y: 16 },
  show: { opacity: 1, y: 0, transition: { type: "spring", stiffness: 260, damping: 24 } },
};
const STATIC_VARIANTS: Variants = { hidden: { opacity: 1 }, show: { opacity: 1 } };

export function EstablishmentCard({
  place,
  trending,
}: {
  place: EstablishmentSummary;
  /** O point mais movimentado da noite (movimento alto): único com o selo "Bombando". */
  trending: boolean;
}) {
  const reduceMotion = useReducedMotion();
  const movement = movementOf(place);
  const open = place.status.open;
  const where = [CATEGORY_LABEL[place.category], place.neighborhood ?? place.city].join(" · ");

  return (
    <motion.li
      layout={reduceMotion ? false : "position"}
      variants={reduceMotion ? STATIC_VARIANTS : ITEM_VARIANTS}
      transition={{ layout: { type: "spring", stiffness: 260, damping: 28 } }}
      whileTap={reduceMotion ? undefined : { scale: 0.985 }}
      className="group min-w-0"
    >
      {/* O card inteiro é o link: check-in e chat ficam na página do point. */}
      <Link to={pointPath(place.id)} className="block rounded-2xl">
        <PlaceCover
          category={place.category}
          slug={place.slug}
          showLabel={false}
          vignette={false}
          className="aspect-[4/3] rounded-2xl"
        >
          <CoverStatusPill status={place.status} timeZone={place.timezone} className="absolute top-3 left-3" />
          {trending && open && (
            <span className="absolute top-3 right-3 inline-flex items-center gap-1 rounded-full bg-white/95 px-2.5 py-1 text-xs font-bold text-hot shadow-soft">
              <Flame size={14} strokeWidth={2} aria-hidden />
              Bombando
            </span>
          )}
        </PlaceCover>

        <div className="space-y-1 px-1 pt-3">
          <div className="flex items-baseline justify-between gap-3">
            <h2 className="min-w-0 truncate text-base font-bold tracking-tight text-ink">{place.name}</h2>
            <span className="shrink-0 text-sm text-muted">
              <span className="sr-only">Faixa de preço </span>
              {priceLabel(place.priceTier)}
            </span>
          </div>
          <p className="truncate text-sm text-muted">{where}</p>

          {open && (
            <p className="flex items-center gap-1.5 text-sm font-medium text-ink tabular-nums">
              <Users size={15} strokeWidth={1.8} aria-hidden className={movement.level === "high" ? "text-brand" : "text-muted"} />
              <span className="truncate">
                {movement.label}
                {place.checkinCount > 0 && ` · ${place.checkinCount} aqui`}
                {place.checkedIn && <span className="text-ok"> · Você está aqui</span>}
              </span>
            </p>
          )}

          {place.featuredEvent && <FeaturedEventLine event={place.featuredEvent} timeZone={place.timezone} />}
          <span className="sr-only">Abrir página de {place.name}</span>
        </div>
      </Link>
    </motion.li>
  );
}

/** Uma linha só, e apenas para o que está rolando agora ou começa hoje (no fuso do local). */
function FeaturedEventLine({ event, timeZone }: { event: NonNullable<EstablishmentSummary["featuredEvent"]>; timeZone: string }) {
  const ongoing = new Date(event.startsAt).getTime() <= Date.now();
  if (!ongoing && formatEventDay(event.startsAt, timeZone) !== "Hoje") return null;
  const when = ongoing ? "Rolando agora" : `Hoje ${formatTime(event.startsAt, timeZone)}`;
  const Icon = EVENT_ICON[event.type];
  return (
    <p className="flex items-center gap-1.5 text-sm text-muted">
      <Icon size={15} strokeWidth={1.8} aria-hidden className="shrink-0 text-brand" />
      <span className="sr-only">{EVENT_TYPE_LABEL[event.type]}: </span>
      <span className="shrink-0 font-semibold text-hot tabular-nums">{when}</span>
      <span aria-hidden>·</span>
      <span className="truncate">{event.title}</span>
    </p>
  );
}

/** Espelha o card real: capa e três linhas de texto. */
export function EstablishmentCardSkeleton() {
  return (
    <li aria-hidden className="min-w-0">
      <div className="skeleton aspect-[4/3] rounded-2xl" />
      <div className="space-y-2 px-1 pt-3">
        <div className="flex justify-between gap-6">
          <div className="skeleton h-5 w-2/3 rounded-lg" />
          <div className="skeleton h-5 w-8 rounded-lg" />
        </div>
        <div className="skeleton h-4 w-1/2 rounded-lg" />
        <div className="skeleton h-4 w-2/5 rounded-lg" />
      </div>
    </li>
  );
}
