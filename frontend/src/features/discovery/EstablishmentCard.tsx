import { Link } from "react-router";
import { type Ref } from "react";
import { motion, type Variants } from "framer-motion";
import { Clock, MapPin } from "lucide-react";
import { CoverStatusPill, PlaceCover } from "@/components/PlaceCover";
import { EVENT_TYPE_LABEL } from "@/features/events/api";
import { EVENT_ICON } from "@/features/events/eventIcons";
import { formatEventDay, formatTime, formatUpcoming } from "@/lib/format";
import {
  CATEGORY_LABEL,
  priceLabel,
  type EstablishmentSummary,
} from "@/features/establishments/types";
import { movementOf, type Movement, type MovementLevel } from "@/features/establishments/movement";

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

/** Superfície do card (e do skeleton): grafite elevado no escuro, branco limpo no claro. */
const SURFACE =
  "flex h-full flex-col overflow-hidden rounded-2xl border border-white/[0.08] bg-[#12151E]/90 shadow-[inset_0_1px_0_rgba(255,255,255,0.06)] light:border-black/[0.07] light:bg-white/95 light:shadow-[0_2px_12px_rgba(24,24,27,0.05)] light:backdrop-blur-sm";

const SURFACE_HOVER =
  "transition-all duration-300 hover:-translate-y-0.5 hover:border-white/[0.18] hover:shadow-[inset_0_1px_0_rgba(255,255,255,0.08),0_16px_36px_-12px_rgba(255,106,0,0.28)] light:hover:border-black/[0.1] light:hover:shadow-[0_14px_30px_-10px_rgba(24,24,27,0.14)] motion-reduce:hover:translate-y-0";

/** Cor do rótulo de movimento (as barras usam `movement.barClass`). */
const MOVEMENT_TEXT: Record<MovementLevel, string> = {
  closed: "text-muted",
  none: "text-muted",
  calm: "text-ok",
  moderate: "text-warn",
  high: "text-brand light:text-hot",
};

/** Sempre três cifrões: os do nível do local em destaque, os demais apagados. */
function PriceTier({ tier }: { tier: number }) {
  return (
    <span className="shrink-0 text-sm font-semibold tracking-wide tabular-nums">
      <span className="sr-only">Faixa de preço {tier} de 3</span>
      <span aria-hidden className="text-ink">{priceLabel(tier)}</span>
      <span aria-hidden className="text-ink/25">{priceLabel(3 - tier)}</span>
    </span>
  );
}

/** Medidor de intensidade: três barrinhas crescentes. */
function MovementBars({ movement }: { movement: Movement }) {
  return (
    <span aria-hidden className="flex h-3.5 shrink-0 items-end gap-0.5">
      {[1, 2, 3].map((n) => (
        <span
          key={n}
          className={`w-1 rounded-full ${n <= movement.bars ? movement.barClass : "bg-ink/15"}`}
          style={{ height: 2 + n * 4 }}
        />
      ))}
    </span>
  );
}

function CheckinPhrase({ count }: { count: number }) {
  if (count <= 0) return <>Seja o primeiro a fazer check-in hoje</>;
  return (
    <>
      <span className="font-semibold text-ink tabular-nums">{count}</span>{" "}
      {count === 1 ? "pessoa fez" : "pessoas fizeram"} check-in aqui hoje!
    </>
  );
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
      <Link to={pointPath(place.id)} className={`${SURFACE} ${SURFACE_HOVER}`}>
        <PlaceCover
          category={place.category}
          slug={place.slug}
          showLabel={false}
          vignette={false}
          className="aspect-[4/3] shrink-0 max-sm:aspect-[16/10]"
        >
          {/* Acabamento na junção da foto com o corpo. */}
          <span aria-hidden className="absolute inset-0 bg-gradient-to-t from-black/25 via-transparent to-transparent" />
          <CoverStatusPill compact status={place.status} timeZone={place.timezone} className="absolute top-3 left-3" />
          {trending && open && (
            <span className="absolute top-3 right-3 inline-flex items-center gap-2 rounded-full border border-brand/40 bg-black/60 px-2.5 py-1 text-xs font-semibold text-white shadow-glow backdrop-blur-md light:border-white/15 light:bg-black/45 light:shadow-none">
              <LiveDot />
              Bombando
            </span>
          )}
        </PlaceCover>

        <div className="flex flex-1 flex-col gap-2.5 p-3.5 sm:p-4">
          <div>
            <div className="flex items-baseline justify-between gap-3">
              <h2 className="min-w-0 truncate text-base font-semibold tracking-tight text-ink sm:text-lg">{place.name}</h2>
              <PriceTier tier={place.priceTier} />
            </div>
            <p className="mt-0.5 flex items-center gap-1 text-sm text-muted">
              <MapPin size={13} strokeWidth={1.8} aria-hidden className="shrink-0" />
              <span className="truncate">{where}</span>
            </p>
          </div>

          <div className="rounded-xl border border-hair bg-white/[0.035] px-3 py-2 light:bg-neutral-900/[0.03]">
            {open ? (
              <>
                <div className="flex items-center gap-2 text-xs font-semibold">
                  <MovementBars movement={movement} />
                  <span className={`truncate ${MOVEMENT_TEXT[movement.level]}`}>{movement.label}</span>
                  {place.checkedIn && (
                    <span className="ml-auto shrink-0 rounded-full bg-ok-bg px-2 py-0.5 text-[11px] text-ok">Você está aqui</span>
                  )}
                </div>
                <p className="mt-1 text-[13px] leading-snug text-muted">
                  <CheckinPhrase count={place.checkinCount} />
                </p>
              </>
            ) : (
              <p className="flex items-center gap-2 py-2.5 text-[13px] text-muted tabular-nums">
                <Clock size={15} strokeWidth={1.8} aria-hidden className="shrink-0" />
                <span className="truncate">
                  {place.status.nextOpensAt
                    ? `Abre ${formatUpcoming(place.status.nextOpensAt, place.timezone)}`
                    : "Fechado no momento"}
                </span>
              </p>
            )}
          </div>

          {place.featuredEvent && <FeaturedEventBand event={place.featuredEvent} timeZone={place.timezone} />}
          <span className="sr-only">Abrir página de {place.name}</span>
        </div>
      </Link>
    </motion.li>
  );
}

/**
 * Faixa no rodapé, só para o que está rolando agora ou começa hoje (no fuso do local).
 * `mt-auto` alinha as faixas entre os cards da mesma fileira.
 */
function FeaturedEventBand({ event, timeZone }: { event: NonNullable<EstablishmentSummary["featuredEvent"]>; timeZone: string }) {
  const ongoing = new Date(event.startsAt).getTime() <= Date.now();
  if (!ongoing && formatEventDay(event.startsAt, timeZone) !== "Hoje") return null;
  const Icon = EVENT_ICON[event.type];
  return (
    <p
      className={`mt-auto flex items-center gap-2 rounded-xl border px-3 py-2 text-[13px] text-ink ${
        ongoing
          ? "border-[#FF6A00]/20 bg-[#FF6A00]/12 light:bg-[#FF6A00]/[0.08]"
          : "border-hair bg-white/[0.035] light:bg-neutral-900/[0.03]"
      }`}
    >
      {ongoing ? <LiveDot /> : <Icon size={14} strokeWidth={1.8} aria-hidden className="shrink-0 text-warn" />}
      <span className="sr-only">{EVENT_TYPE_LABEL[event.type]}: </span>
      <span className={`shrink-0 font-semibold tabular-nums ${ongoing ? "text-brand light:text-hot" : "text-warn"}`}>
        {ongoing ? "Rolando agora" : `Hoje às ${formatTime(event.startsAt, timeZone)}`}
      </span>
      <span aria-hidden className="text-muted">·</span>
      <span className="truncate font-medium">{event.title}</span>
    </p>
  );
}

/** Espelha o card real: mesma superfície, foto de ponta a ponta, título, local e bloco de movimento. */
export function EstablishmentCardSkeleton() {
  return (
    <li aria-hidden className="min-w-0">
      <div className={SURFACE}>
        <div className="skeleton aspect-[4/3] max-sm:aspect-[16/10]" />
        <div className="space-y-2.5 p-3.5 sm:p-4">
          <div className="flex justify-between gap-6">
            <div className="skeleton h-6 w-2/3 rounded-lg" />
            <div className="skeleton h-5 w-8 rounded-lg" />
          </div>
          <div className="skeleton h-4 w-1/2 rounded-lg" />
          <div className="skeleton h-14 rounded-xl" />
        </div>
      </div>
    </li>
  );
}
