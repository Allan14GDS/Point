import { Link } from "react-router";
import { type Ref } from "react";
import { motion, type Variants } from "framer-motion";
import { Users } from "lucide-react";
import { CoverStatusPill, PlaceCover } from "@/components/PlaceCover";
import { EVENT_TYPE_LABEL } from "@/features/events/api";
import { EVENT_ICON } from "@/features/events/eventIcons";
import { formatEventDay, formatTime, formatUpcoming } from "@/lib/format";
import {
  CATEGORY_LABEL,
  priceLabel,
  type EstablishmentSummary,
} from "@/features/establishments/types";
import { movementOf } from "@/features/establishments/movement";

export const pointPath = (establishmentId: string) => `/estabelecimentos/${establishmentId}`;

/** Entrada em cascata curta (28ms por card, com teto para páginas seguintes). */
const ITEM_VARIANTS: Variants = {
  hidden: { opacity: 0, y: 14 },
  show: (index: number) => ({
    opacity: 1,
    y: 0,
    transition: { type: "spring", stiffness: 260, damping: 26, delay: Math.min(index, 8) * 0.028 },
  }),
  exit: { opacity: 0, scale: 0.97, transition: { duration: 0.15 } },
};

/** Ponto pulsante: exclusivo dos sinais de tempo real ("Bombando" e "Rolando agora"). */
function LiveDot() {
  return <span aria-hidden className="radar relative size-1.5 shrink-0 rounded-full bg-brand text-brand" />;
}

export function EstablishmentCard({
  place,
  trending,
  index,
  ref,
}: {
  place: EstablishmentSummary;
  /** O point mais movimentado da noite (movimento alto): único com o selo "Bombando". */
  trending: boolean;
  index: number;
  /** Usado pelo AnimatePresence (popLayout) para medir o card que sai. */
  ref?: Ref<HTMLLIElement>;
}) {
  const movement = movementOf(place);
  const open = place.status.open;
  const where = [CATEGORY_LABEL[place.category], place.neighborhood ?? place.city].join(" · ");

  return (
    <motion.li
      ref={ref}
      layout="position"
      custom={index}
      variants={ITEM_VARIANTS}
      initial="hidden"
      animate="show"
      exit="exit"
      transition={{ layout: { type: "spring", stiffness: 260, damping: 28 } }}
      whileTap={{ scale: 0.97 }}
      className="group min-w-0"
    >
      {/* O card inteiro é o link: check-in e chat ficam na página do point. */}
      <Link to={pointPath(place.id)} className="block rounded-2xl">
        <PlaceCover
          category={place.category}
          slug={place.slug}
          showLabel={false}
          vignette={false}
          className="aspect-[4/3] rounded-2xl transition-shadow duration-300 group-hover:shadow-[0_0_28px_rgba(255,106,0,0.18)] light:group-hover:shadow-none max-sm:aspect-[16/10]"
        >
          <span aria-hidden className="absolute inset-0 rounded-2xl ring-1 ring-white/[0.08] ring-inset transition group-hover:ring-white/20 light:ring-black/[0.06] light:group-hover:ring-black/[0.06]" />
          <CoverStatusPill compact status={place.status} timeZone={place.timezone} className="absolute top-3 left-3" />
          {trending && open && (
            <span className="absolute top-3 right-3 inline-flex items-center gap-2 rounded-full border border-brand/40 bg-black/60 px-2.5 py-1 text-xs font-semibold text-white shadow-glow light:border-white/15 light:bg-black/45 light:shadow-none backdrop-blur-md">
              <LiveDot />
              Bombando
            </span>
          )}
        </PlaceCover>

        <div className="space-y-1 px-1 pt-3">
          <div className="flex items-baseline justify-between gap-3">
            <h2 className="min-w-0 truncate text-base font-bold text-ink">{place.name}</h2>
            <span className="shrink-0 text-sm text-muted tabular-nums">
              <span className="sr-only">Faixa de preço </span>
              {priceLabel(place.priceTier)}
            </span>
          </div>
          <p className="truncate text-sm text-muted">{where}</p>

          {open ? (
            <p className="flex items-center gap-1.5 text-sm text-muted tabular-nums">
              <Users size={15} strokeWidth={1.8} aria-hidden className="shrink-0" />
              <span className="truncate">
                {movement.label}
                {place.checkinCount > 0 && ` · ${place.checkinCount} aqui`}
                {place.checkedIn && <span className="font-semibold text-ok"> · Você está aqui</span>}
              </span>
            </p>
          ) : (
            place.status.nextOpensAt && (
              <p className="truncate text-sm text-muted tabular-nums">
                Abre {formatUpcoming(place.status.nextOpensAt, place.timezone)}
              </p>
            )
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
  const Icon = EVENT_ICON[event.type];
  return (
    <p className="flex items-center gap-1.5 text-sm text-ink">
      {ongoing ? (
        <span className="grid w-[15px] shrink-0 place-items-center">
          <LiveDot />
        </span>
      ) : (
        <Icon size={15} strokeWidth={1.8} aria-hidden className="shrink-0 text-muted" />
      )}
      <span className="sr-only">{EVENT_TYPE_LABEL[event.type]}: </span>
      <span className={`shrink-0 font-semibold tabular-nums ${ongoing ? "text-brand light:text-hot" : ""}`}>
        {ongoing ? "Rolando agora" : `Hoje ${formatTime(event.startsAt, timeZone)}`}
      </span>
      <span aria-hidden>·</span>
      <span className="truncate font-medium">{event.title}</span>
    </p>
  );
}

/** Espelha o card real: capa e três linhas de texto. */
export function EstablishmentCardSkeleton() {
  return (
    <li aria-hidden className="min-w-0">
      <div className="skeleton aspect-[4/3] rounded-2xl max-sm:aspect-[16/10]" />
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
