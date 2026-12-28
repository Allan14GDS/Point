import { Link } from "react-router";
import { motion, useReducedMotion, type Variants } from "framer-motion";
import { Flame, MessageCircle } from "lucide-react";
import { CoverStatusPill, PlaceCover } from "@/components/PlaceCover";
import { EVENT_TYPE_LABEL } from "@/features/events/api";
import { EVENT_ICON } from "@/features/events/eventIcons";
import { formatEventDay, formatTime } from "@/lib/format";
import { CheckinAction } from "@/features/checkin/CheckinAction";
import {
  ambienceLabel,
  CATEGORY_LABEL,
  priceLabel,
  type EstablishmentSummary,
} from "@/features/establishments/types";
import { movementOf } from "@/features/establishments/movement";

export const pointPath = (establishmentId: string) => `/estabelecimentos/${establishmentId}`;
export const chatPath = (establishmentId: string) => `/estabelecimentos/${establishmentId}/chat`;

type CheckinPatch = Pick<EstablishmentSummary, "checkinCount" | "checkedIn" | "checkedInAnonymously">;

const MAX_AMBIENCE = 2;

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
  onCheckinChange,
}: {
  place: EstablishmentSummary;
  /** O point mais movimentado da noite (movimento alto): único com o selo "Bombando". */
  trending: boolean;
  onCheckinChange: (id: string, patch: CheckinPatch) => void;
}) {
  const reduceMotion = useReducedMotion();
  const movement = movementOf(place);
  const open = place.status.open;
  const ambience = place.ambienceTags.slice(0, MAX_AMBIENCE).map(ambienceLabel).join(" · ");
  const where = [CATEGORY_LABEL[place.category], place.neighborhood ?? place.city].join(" · ");

  return (
    <motion.li
      layout={reduceMotion ? false : "position"}
      variants={reduceMotion ? STATIC_VARIANTS : ITEM_VARIANTS}
      transition={{ layout: { type: "spring", stiffness: 260, damping: 28 } }}
      whileTap={reduceMotion ? undefined : { scale: 0.985 }}
      className="group flex h-full flex-col overflow-hidden rounded-3xl border border-line/80 bg-card shadow-card transition-[translate,box-shadow] duration-500 ease-[cubic-bezier(0.22,1,0.36,1)] hover:-translate-y-1 hover:shadow-card-hover motion-reduce:transition-none motion-reduce:hover:translate-y-0"
    >
      {/* Check-in e atalho do chat ficam fora do <Link>: botão/link dentro de link não é HTML válido nem acessível. */}
      <Link to={pointPath(place.id)} className="flex flex-1 flex-col rounded-t-3xl">
        <PlaceCover category={place.category} slug={place.slug} showLabel={false} className="aspect-[16/10]">
          <CoverStatusPill status={place.status} timeZone={place.timezone} className="absolute top-3 left-3" />
          {trending && open && (
            <span className="absolute top-3 right-3 inline-flex items-center gap-1 rounded-full bg-gradient-to-r from-brand to-amber-500 px-2.5 py-1 text-xs font-bold text-white shadow-soft">
              <Flame size={14} strokeWidth={1.8} aria-hidden />
              Bombando
            </span>
          )}
          <span className="absolute right-3 bottom-3 left-3 truncate text-xs font-semibold tracking-wide text-white/95 drop-shadow">
            {where}
          </span>
        </PlaceCover>

        <div className="flex flex-1 flex-col gap-2 p-4 pb-3.5">
          <div className="flex items-baseline justify-between gap-3">
            <h2 className="text-[17px] leading-snug font-bold tracking-tight text-[#1C1E21]">{place.name}</h2>
            <span className="shrink-0 text-sm font-medium text-muted/80" aria-label={`Faixa de preço ${priceLabel(place.priceTier)}`}>
              {priceLabel(place.priceTier)}
            </span>
          </div>
          {ambience && <p className="text-sm text-muted">{ambience}</p>}

          {open && (
            <p className="flex items-center gap-2 text-sm font-semibold text-ink">
              <span aria-hidden className="flex h-4 items-end gap-0.5">
                {[1, 2, 3].map((n) => (
                  <span
                    key={n}
                    className={`w-1 rounded-full ${n <= movement.bars ? movement.barClass : "bg-line"}`}
                    style={{ height: 6 + n * 4 }}
                  />
                ))}
              </span>
              {movement.label}
            </p>
          )}

          {place.featuredEvent && <FeaturedEventLine event={place.featuredEvent} timeZone={place.timezone} />}
          <span className="sr-only">Abrir página de {place.name}</span>
        </div>
      </Link>

      <CheckinAction
        place={place}
        onChange={(patch) => onCheckinChange(place.id, patch)}
        extra={
          <Link
            to={chatPath(place.id)}
            className="inline-flex min-h-11 shrink-0 items-center gap-1.5 rounded-full px-2.5 text-xs font-semibold whitespace-nowrap text-muted transition-colors hover:bg-peach hover:text-hot md:min-h-9"
          >
            <MessageCircle size={16} strokeWidth={1.8} aria-hidden />
            Chat
            <span className="sr-only"> de {place.name}</span>
          </Link>
        }
      />
    </motion.li>
  );
}

/** Destaque do evento: ícone, título (até 2 linhas) e horário completo na linha de baixo. */
function FeaturedEventLine({ event, timeZone }: { event: NonNullable<EstablishmentSummary["featuredEvent"]>; timeZone: string }) {
  const ongoing = new Date(event.startsAt).getTime() <= Date.now();
  const when = ongoing ? "Rolando agora" : `${formatEventDay(event.startsAt, timeZone)} às ${formatTime(event.startsAt, timeZone)}`;
  const Icon = EVENT_ICON[event.type];
  return (
    <p className="mt-1 flex items-center gap-2.5 rounded-2xl border border-[#F6DFC9] bg-[#FFF7F0] p-2 pr-3">
      <span aria-hidden className="grid size-8 shrink-0 place-items-center rounded-full bg-[#FFE4CC]">
        <Icon size={16} strokeWidth={1.8} className="text-brand" />
      </span>
      <span className="min-w-0">
        <span className="sr-only">{EVENT_TYPE_LABEL[event.type]}: </span>
        <span className="block text-sm leading-snug font-semibold text-ink">{event.title}</span>
        <span className="block text-xs font-medium text-hot tabular-nums">{when}</span>
      </span>
    </p>
  );
}

/** Espelha o card real: capa, três linhas de texto e rodapé. */
export function EstablishmentCardSkeleton() {
  return (
    <li aria-hidden className="flex h-full flex-col overflow-hidden rounded-3xl border border-line bg-card">
      <div className="skeleton aspect-[16/10] rounded-none" />
      <div className="flex flex-1 flex-col gap-2.5 p-4">
        <div className="flex justify-between gap-6">
          <div className="skeleton h-5 w-2/3 rounded-lg" />
          <div className="skeleton h-5 w-8 rounded-lg" />
        </div>
        <div className="skeleton h-4 w-3/4 rounded-lg" />
        <div className="skeleton h-4 w-1/3 rounded-lg" />
        <div className="skeleton mt-1 h-12 rounded-xl" />
      </div>
      <div className="mt-auto flex items-center justify-between border-t border-hair px-4 py-3">
        <div className="skeleton h-5 w-24 rounded-lg" />
        <div className="skeleton h-9 w-32 rounded-full" />
      </div>
    </li>
  );
}
