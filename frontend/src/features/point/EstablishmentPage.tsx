import { Link, useParams } from "react-router";
import { ThemeToggle } from "@/components/ThemeToggle";
import { motion } from "framer-motion";
import { ArrowLeft, AtSign, ExternalLink, MapPin, MessageCircle, Navigation, Sparkles, UtensilsCrossed } from "lucide-react";
import { Ban, SearchX, WifiOff } from "lucide-react";
import { AppHeader } from "@/components/AppHeader";
import { CenteredMessage } from "@/components/CenteredMessage";
import { CoverStatusPill, PlaceCover } from "@/components/PlaceCover";
import { Skeleton } from "@/components/Skeleton";
import { useAuth } from "@/features/auth/AuthContext";
import {
  CATEGORY_LABEL,
  ambienceLabel,
  placeArea,
  priceLabel,
  type EstablishmentDetail,
  type TonightOverride,
} from "@/features/establishments/types";
import { AgendaSection } from "./AgendaSection";
import { CheckinPanel } from "./CheckinPanel";
import { HoursGrid, hhmm } from "./HoursGrid";
import { NightFeed } from "./NightFeed";
import { usePointPage } from "./usePointPage";

/** Só links http(s) viram âncora (o menu_url é digitado pelo dono). */
const safeUrl = (url: string | null) => (url && /^https?:\/\//i.test(url) ? url : null);

/** Rota no Google Maps a partir do endereço do local (link externo, sem coordenadas expostas). */
function mapsUrl(p: Pick<EstablishmentDetail, "name" | "address" | "neighborhood" | "city" | "state">): string {
  const query = [p.name, p.address, p.neighborhood, p.city, p.state].filter(Boolean).join(", ");
  return `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(query)}`;
}

function OverrideBanner({ override }: { override: TonightOverride }) {
  const text = override.closed
    ? "Fechado nesta noite"
    : `Hoje ${hhmm(override.openTime)} – ${hhmm(override.closeTime)}${override.closesNextDay ? " (dia seguinte)" : ""}`;
  return (
    <motion.div
      initial={{ opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      role="note"
      className="flex items-start gap-3 rounded-2xl border border-warn-line bg-gradient-to-br from-warn-bg to-hot-bg px-4 py-3.5"
    >
      <Sparkles size={20} strokeWidth={1.8} aria-hidden className="mt-0.5 shrink-0 text-warn" />
      <div>
        <p className="text-xs font-bold tracking-wide text-warn uppercase">Horário especial da noite</p>
        {override.reason && <p className="mt-0.5 text-lg font-extrabold tracking-tight text-ink">{override.reason}</p>}
        <p className="text-sm font-medium text-hot tabular-nums">{text}</p>
      </div>
    </motion.div>
  );
}

const secondary =
  "inline-flex min-h-12 flex-1 items-center justify-center gap-2 rounded-full border border-line bg-raised px-5 text-sm font-semibold whitespace-nowrap text-ink shadow-soft transition-all hover:shadow-lift active:scale-[0.98]";

function PageSkeleton() {
  return (
    <main aria-busy className="mx-auto max-w-6xl pb-24 sm:px-4 sm:pt-4 md:pb-12">
      <Skeleton className="h-56 rounded-none sm:h-72 sm:rounded-3xl" />
      <div className="space-y-6 px-4 pt-6 sm:px-0">
        <div className="space-y-3">
          <Skeleton className="h-4 w-40 rounded-lg" />
          <Skeleton className="h-9 w-72 rounded-lg" />
          <Skeleton className="h-4 w-56 rounded-lg" />
        </div>
        <Skeleton className="h-14 rounded-full" />
        <div className="grid gap-8 lg:grid-cols-[1fr_360px]">
          <div className="space-y-6">
            <Skeleton className="h-56" />
            <Skeleton className="h-64" />
          </div>
          <div className="space-y-6">
            <Skeleton className="h-72" />
            <Skeleton className="h-64" />
          </div>
        </div>
      </div>
    </main>
  );
}

/** Página pública do point: status no fuso do local, horários, check-in com vibe, "Como está agora" e chat. */
export function EstablishmentPage() {
  const { establishmentId = "" } = useParams();
  const { token } = useAuth();
  const { place, feed, load, loadingMore, loadMore, refresh, retry } = usePointPage(establishmentId, token);

  if (load === "not-found") {
    return <CenteredMessage icon={SearchX} title="Esse point não existe mais." description="Ele pode ter saído do Point ou o link está errado." />;
  }
  if (load === "unavailable") {
    return (
      <CenteredMessage icon={Ban}
        title="Esse point não está disponível no momento."
        description="O estabelecimento está com a assinatura inativa. Volte mais tarde."
      />
    );
  }
  if (load === "error") {
    return (
      <CenteredMessage icon={WifiOff} title="Não deu para abrir o point." description="Verifique sua conexão e tente de novo.">
        <button
          type="button"
          onClick={retry}
          className="mt-4 min-h-11 rounded-full bg-brand px-5 text-sm font-bold text-on-brand hover:bg-brand-hover"
        >
          Tentar de novo
        </button>
      </CenteredMessage>
    );
  }
  if (load === "loading" || !place || !feed) return <PageSkeleton />;

  const menu = safeUrl(place.menuUrl);
  const instagram = place.instagramHandle ? `https://instagram.com/${place.instagramHandle}` : null;

  return (
    <div className="overflow-x-clip">
    <AppHeader desktopOnly city={`${place.city}, ${place.state}`} />
    <main className="mx-auto max-w-6xl pb-24 sm:px-4 sm:pt-4 md:pb-12">
      <PlaceCover category={place.category} slug={place.slug} showLabel={false} className="h-56 sm:h-72 sm:rounded-3xl">
        <Link
          to="/"
          aria-label="Voltar para o início"
          className="absolute top-4 left-4 grid size-10 place-items-center rounded-full bg-stone-950/45 text-white backdrop-blur-md transition-colors hover:bg-stone-950/60"
        >
          <ArrowLeft size={20} strokeWidth={1.8} aria-hidden />
        </Link>
        {/* No desktop o alternador está no AppHeader; no celular ele fica sobre a capa e o status desce. */}
        <div className="absolute top-4 right-4 md:hidden">
          <ThemeToggle variant="overlay" />
        </div>
        <CoverStatusPill status={place.status} timeZone={place.timezone} className="absolute right-4 bottom-4 md:top-4 md:bottom-auto" />
      </PlaceCover>

      <div className="space-y-6 px-4 pt-6 sm:px-0">
        <motion.header initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.35 }}>
          <p className="text-sm font-semibold text-hot">
            {CATEGORY_LABEL[place.category]} <span aria-hidden>·</span>{" "}
            <span aria-label={`Faixa de preço ${priceLabel(place.priceTier)}`} className="text-muted">
              {priceLabel(place.priceTier)}
            </span>
          </p>
          <h1 className="mt-1 text-3xl leading-tight font-extrabold tracking-tight text-ink">{place.name}</h1>
          <ul className="mt-2 space-y-1 text-sm text-muted">
            <li className="flex items-start gap-1.5">
              <MapPin size={16} strokeWidth={1.8} aria-hidden className="mt-0.5 shrink-0" />
              <span>
                {place.address}
                <span className="text-muted"> · {placeArea(place)}</span>
              </span>
            </li>
            {instagram && (
              <li>
                <a
                  href={instagram}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="inline-flex items-center gap-1.5 font-semibold text-ink hover:text-hot"
                >
                  <AtSign size={16} strokeWidth={1.8} aria-hidden className="text-muted" />
                  {place.instagramHandle}
                  <span className="sr-only"> no Instagram (abre em nova aba)</span>
                </a>
              </li>
            )}
          </ul>
          {place.ambienceTags.length > 0 && (
            <ul className="mt-3 flex flex-wrap gap-1.5" aria-label="Ambiente">
              {place.ambienceTags.map((tag) => (
                <li key={tag} className="rounded-full border border-line bg-raised px-2.5 py-0.5 text-xs font-medium text-muted">
                  {ambienceLabel(tag)}
                </li>
              ))}
            </ul>
          )}
          {place.description && <p className="mt-3 max-w-2xl text-sm leading-relaxed text-muted">{place.description}</p>}
        </motion.header>

        {place.tonightOverride && <OverrideBanner override={place.tonightOverride} />}

        <div className="flex flex-col gap-2.5 sm:flex-row">
          <Link
            to={`/estabelecimentos/${place.id}/chat`}
            className="flex min-h-14 flex-[2] items-center justify-between gap-3 rounded-full bg-brand px-6 text-on-brand shadow-soft transition-all hover:bg-brand-hover hover:shadow-lift active:scale-[0.99]"
          >
            <span className="flex items-center gap-3">
              <MessageCircle size={22} strokeWidth={1.8} aria-hidden />
              <span>
                <span className="block text-base leading-tight font-extrabold">Entrar no Chat da noite</span>
                <span className="block text-xs font-medium text-white/90">
                  {place.status.open ? "Aberto: conte como está o clima" : "Fechado: leia o histórico da noite"}
                </span>
              </span>
            </span>
          </Link>
          <a href={mapsUrl(place)} target="_blank" rel="noopener noreferrer" className={secondary}>
            <Navigation size={18} strokeWidth={1.8} aria-hidden />
            Como chegar
            <ExternalLink size={14} strokeWidth={1.8} aria-hidden className="text-muted" />
            <span className="sr-only"> (abre o Google Maps em nova aba)</span>
          </a>
          {menu && (
            <a href={menu} target="_blank" rel="noopener noreferrer" className={secondary}>
              <UtensilsCrossed size={18} strokeWidth={1.8} aria-hidden />
              Cardápio
              <span className="sr-only"> (abre em nova aba)</span>
            </a>
          )}
        </div>

        <div className="grid items-start gap-8 lg:grid-cols-[1fr_360px]">
          <div className="min-w-0 space-y-6">
            <AgendaSection establishmentId={place.id} timeZone={place.timezone} />
            <NightFeed feed={feed} timeZone={place.timezone} loadingMore={loadingMore} onLoadMore={loadMore} />
          </div>
          <aside aria-label="Check-in e horários" className="order-first min-w-0 space-y-6 lg:sticky lg:top-6 lg:order-none">
            <CheckinPanel place={place} onDone={() => void refresh()} />
            <HoursGrid hours={place.regularHours} operationalDate={place.status.operationalDate} override={place.tonightOverride} />
          </aside>
        </div>
      </div>
    </main>
    </div>
  );
}
