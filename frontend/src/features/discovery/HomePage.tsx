import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { useAuth } from "@/features/auth/AuthContext";
import { AppHeader } from "@/components/AppHeader";
import { MapBackdrop } from "@/components/MapBackdrop";
import { AnimatePresence } from "framer-motion";
import { SegmentedControl } from "@/components/SegmentedControl";
import { establishmentsApi, type ListFilters } from "@/features/establishments/api";
import { CATEGORY_LABEL, type EstablishmentCategory, type EstablishmentSummary } from "@/features/establishments/types";
import { movementOf, VIBE_FILTERS, type VibeFilter } from "@/features/establishments/movement";
import { EstablishmentCard, EstablishmentCardSkeleton } from "./EstablishmentCard";
import { CategoryStrip } from "./CategoryStrip";
import { OpenNowToggle } from "./OpenNowToggle";
import { SearchPill } from "./SearchPill";
import { TonightHero } from "./TonightHero";
import { useTheme } from "@/lib/theme";
import { cityLabel, DEFAULT, sameCity, setCity, useCity } from "./city";

type ListState =
  | { kind: "loading" }
  | { kind: "error" }
  | {
      kind: "ready";
      /** Cidade a que os itens pertencem: de outra cidade, eles não podem ir para a tela. */
      cityKey: string;
      items: EstablishmentSummary[];
      page: number;
      hasNext: boolean;
      loadingMore: boolean;
      /** Filtros mudaram: a lista anterior fica na tela (esmaecida) até a nova chegar. */
      refreshing: boolean;
    };

const PAGE_SIZE = 20;
const SEARCH_DEBOUNCE_MS = 300;
const MAX_QUERY = 80;

const CATEGORY_CHIPS = (Object.keys(CATEGORY_LABEL) as EstablishmentCategory[]).filter((c) => c !== "OTHER");

/** O point aberto com mais gente na noite (precisa ter ao menos 1 check-in). */
function topPlace(items: EstablishmentSummary[]): EstablishmentSummary | undefined {
  return items
    .filter((p) => p.status.open && p.checkinCount > 0)
    .sort((a, b) => b.checkinCount - a.checkinCount)[0];
}

/** Fundo do tema claro: o pôr do sol com coqueiros. Só é montado no claro, então o escuro não baixa a imagem. */
function SunsetBackdrop() {
  return (
    <>
      {/* Calor do pôr do sol que continua sob a imagem e se dissolve no fundo da página. */}
      <div
        aria-hidden
        className="pointer-events-none absolute inset-0 -z-10 bg-[linear-gradient(to_bottom,#FDF0E4_0px,#FDF0E4_600px,#FCFAF8_1500px)]"
      />
      {/* Fundo decorativo do topo: desce atrás da primeira fileira e some por máscara. */}
      <div
        aria-hidden
        className="pointer-events-none absolute top-0 right-0 left-0 -z-10 h-[640px] max-h-full overflow-hidden sm:h-[720px] lg:h-[760px] xl:h-[clamp(780px,62vw,900px)]"
      >
        <img
          src="/images/sunset-bg.webp"
          loading="eager"
          fetchPriority="high"
          decoding="async"
          alt=""
          draggable={false}
          className="h-full w-full object-cover object-[18%_top] opacity-85 select-none [mask-image:linear-gradient(to_bottom,rgba(0,0,0,1)_0%,rgba(0,0,0,1)_55%,rgba(0,0,0,0.6)_70%,rgba(0,0,0,0.22)_85%,rgba(0,0,0,0)_100%)] sm:object-[24%_top] md:object-top"
        />
        {/* Véu na faixa dos textos dos cards. */}
        <div className="absolute inset-0 bg-[linear-gradient(to_bottom,rgb(255_255_255/0.25)_0%,transparent_40%,rgb(253_240_228/0.75)_56%,rgb(253_240_228/0.75)_72%,transparent_100%)] sm:bg-[linear-gradient(to_bottom,rgb(255_255_255/0.25)_0%,transparent_30%,transparent_55%,rgb(253_240_228/0.85)_82%,transparent_100%)]" />
        {/* Véu claro atrás do header: o logo não se perde nas palmeiras. */}
        <div className="absolute inset-x-0 top-0 h-24 bg-gradient-to-b from-white/70 via-white/35 to-transparent" />
      </div>
    </>
  );
}

export function HomePage() {
  const { token } = useAuth();
  const { theme } = useTheme();
  const [loaded, setState] = useState<ListState>({ kind: "loading" });
  const [search, setSearch] = useState("");
  const [debouncedSearch, setDebouncedSearch] = useState("");
  const [category, setCategory] = useState<EstablishmentCategory | null>(null);
  const [openNow, setOpenNow] = useState(false);
  /** Filtro rápido de clima: client-side, sobre os points já carregados. */
  const [vibe, setVibe] = useState<VibeFilter>("all");
  /** Só a resposta da requisição mais recente vale (digitar rápido não pode embaralhar a lista). */
  const requestId = useRef(0);
  const searchRef = useRef<HTMLInputElement>(null);
  const cityButtonRef = useRef<HTMLButtonElement>(null);
  const city = useCity();
  const cityKey = cityLabel(city);
  /** Logo após a troca de cidade (antes mesmo do efeito pedir a nova lista), o que há é o skeleton. */
  const state: ListState = loaded.kind === "ready" && loaded.cityKey !== cityKey ? { kind: "loading" } : loaded;
  const [pickerOpen, setPickerOpen] = useState(false);

  useEffect(() => {
    const timer = setTimeout(() => setDebouncedSearch(search.trim()), SEARCH_DEBOUNCE_MS);
    return () => clearTimeout(timer);
  }, [search]);

  const filters = useMemo<ListFilters>(
    () => ({
      q: debouncedSearch,
      category,
      openNow,
      city: city.name,
      ...(city.state && { state: city.state }),
    }),
    [debouncedSearch, category, openNow, city.name, city.state],
  );
  const hasFilters = debouncedSearch !== "" || category !== null || openNow || vibe !== "all";

  const loadFirst = useCallback(() => {
    const id = ++requestId.current;
    setState((s) => (s.kind === "ready" && s.cityKey === cityKey ? { ...s, refreshing: true } : { kind: "loading" }));
    establishmentsApi
      .list(0, PAGE_SIZE, token, filters)
      .then((p) => {
        if (id === requestId.current)
          setState({ kind: "ready", cityKey, items: p.items, page: 0, hasNext: p.hasNext, loadingMore: false, refreshing: false });
      })
      .catch(() => {
        if (id === requestId.current) setState({ kind: "error" });
      });
  }, [token, filters, cityKey]);

  // Recarrega ao entrar/sair (o "você está aqui" depende do usuário) e ao mudar cidade/busca/filtros.
  useEffect(loadFirst, [loadFirst]);

  async function loadMore() {
    if (state.kind !== "ready" || state.loadingMore || state.refreshing) return;
    const id = requestId.current;
    setState({ ...state, loadingMore: true });
    try {
      const p = await establishmentsApi.list(state.page + 1, PAGE_SIZE, token, filters);
      if (id !== requestId.current) return;
      setState((s) =>
        s.kind === "ready"
          ? { ...s, items: [...s.items, ...p.items], page: p.page, hasNext: p.hasNext, loadingMore: false }
          : s,
      );
    } catch {
      if (id !== requestId.current) return;
      setState((s) => (s.kind === "ready" ? { ...s, loadingMore: false } : s));
    }
  }

  function clearFilters() {
    setSearch("");
    setDebouncedSearch("");
    setCategory(null);
    setOpenNow(false);
    setVibe("all");
  }

  const items = state.kind === "ready" ? state.items : undefined;
  const top = useMemo(() => topPlace(items ?? []), [items]);
  // "Bombando" é escasso: só o #1 da noite, e só se o movimento for realmente alto.
  const trendingId = top && movementOf(top).level === "high" ? top.id : null;
  const visible = useMemo(
    () => (items ?? []).filter((p) => vibe === "all" || movementOf(p).level === vibe),
    [items, vibe],
  );
  const awayFromDefault = !sameCity(city, DEFAULT);

  function openPickerFromHeader() {
    window.scrollTo({ top: 0, behavior: "smooth" });
    setPickerOpen(true);
  }

  return (
    <div className="relative isolate min-h-dvh overflow-x-clip">
      {theme === "light" ? <SunsetBackdrop /> : <MapBackdrop className="absolute inset-x-0 top-0 -z-10 h-[500px] max-h-full md:h-[560px]" />}
      <AppHeader city={cityLabel(city)} onCityClick={openPickerFromHeader} />
      {/* A folga inferior reserva o lugar do futuro botão flutuante "Ver no mapa". */}
      <main className="mx-auto max-w-6xl pb-36 md:pb-28">
        <TonightHero />

        <div className="px-4 pb-4 max-md:pb-2">
          {/* Busca e filtros na mesma largura: as bordas ficam alinhadas. */}
          <div className="mx-auto w-full max-w-2xl">
            <SearchPill
              value={search}
              onChange={setSearch}
              onSubmit={() => setDebouncedSearch(search.trim())}
              inputRef={searchRef}
              maxLength={MAX_QUERY}
              city={city}
              onCityChange={setCity}
              pickerOpen={pickerOpen}
              onPickerOpenChange={setPickerOpen}
              cityButtonRef={cityButtonRef}
            />
            <div className="mt-3 max-md:mt-2 flex flex-col items-center gap-1 sm:flex-row sm:justify-between sm:gap-3">
              <SegmentedControl glass fitMobile label="Qual é a sua vibe?" options={VIBE_FILTERS} value={vibe} onChange={setVibe} />
              <div className="rounded-full border border-glass-line bg-glass/85 pr-2 pl-1 shadow-glass backdrop-blur-md transition-colors hover:border-glass-line-hover light:bg-glass/75 light:hover:border-glass-line">
                <OpenNowToggle checked={openNow} onChange={setOpenNow} />
              </div>
            </div>
          </div>
          <div className="mt-1">
            <CategoryStrip categories={CATEGORY_CHIPS} value={category} onChange={setCategory} />
          </div>
        </div>

      <section
        aria-label="Estabelecimentos"
        aria-busy={state.kind === "loading" || (state.kind === "ready" && state.refreshing)}
        className="px-4"
      >
        {state.kind === "loading" && (
          <ul className="grid grid-cols-1 gap-5 lg:gap-6 sm:grid-cols-2 lg:grid-cols-3">
            {[0, 1, 2, 3].map((i) => (
              <EstablishmentCardSkeleton key={i} />
            ))}
          </ul>
        )}

        {state.kind === "error" && (
          <div role="alert" className="rounded-3xl border border-line bg-card p-6 text-center">
            <p className="font-semibold text-ink">Não deu para carregar os points agora.</p>
            <p className="mt-1 text-sm text-muted">Verifique sua conexão e tente de novo.</p>
            <button
              type="button"
              onClick={loadFirst}
              className="mt-4 min-h-11 rounded-full bg-night px-5 text-sm font-bold text-canvas transition hover:bg-night-hover active:scale-[0.97]"
            >
              Tentar de novo
            </button>
          </div>
        )}

        {state.kind === "ready" && visible.length === 0 && !state.refreshing && (
          <div className="rounded-3xl border border-line bg-card px-6 py-10 text-center">
            <p className="font-semibold text-ink">
              {awayFromDefault && state.items.length === 0
                ? `Ainda não há points em ${cityLabel(city)}${hasFilters ? " com esses filtros" : ""}.`
                : hasFilters
                  ? "Nenhum point com esses filtros."
                  : "Nenhum point por aqui ainda."}
            </p>
            <p className="mt-1 text-sm text-muted">
              {hasFilters
                ? "Tente outra busca ou veja todos os points."
                : "Logo os bares, restaurantes e eventos da cidade aparecem nesta lista."}
            </p>
            <div className="mt-5 flex flex-wrap justify-center gap-2">
              {awayFromDefault && state.items.length === 0 && (
                <button
                  type="button"
                  onClick={() => setCity(DEFAULT)}
                  className="min-h-11 rounded-full bg-night px-5 text-sm font-bold text-canvas transition hover:bg-night-hover active:scale-[0.97]"
                >
                  Voltar para {DEFAULT.name}
                </button>
              )}
              {hasFilters && (
                <button
                  type="button"
                  onClick={clearFilters}
                  className="min-h-11 rounded-full border border-line px-5 text-sm font-semibold text-ink transition hover:bg-track active:scale-[0.97]"
                >
                  Limpar filtros
                </button>
              )}
            </div>
          </div>
        )}

        {state.kind === "ready" && (
          <div className={state.refreshing ? "opacity-50 transition-opacity" : "transition-opacity"}>
            <p className="sr-only" role="status">
              {visible.length} {visible.length === 1 ? "point encontrado" : "points encontrados"} em {cityLabel(city)}
            </p>
            <ul className="relative grid grid-cols-1 gap-5 lg:gap-6 sm:grid-cols-2 lg:grid-cols-3">
              <AnimatePresence mode="popLayout">
                {visible.map((place, index) => (
                  <EstablishmentCard key={place.id} index={index} place={place} trending={place.id === trendingId} />
                ))}
              </AnimatePresence>
            </ul>
            {state.hasNext && (
              <button
                type="button"
                onClick={loadMore}
                disabled={state.loadingMore || state.refreshing}
                className="mt-8 min-h-11 w-full rounded-full border border-line bg-card text-sm font-semibold text-ink transition hover:bg-track active:scale-[0.97] disabled:opacity-60"
              >
                {state.loadingMore ? "Carregando…" : "Ver mais points"}
              </button>
            )}
          </div>
        )}
      </section>
      </main>
    </div>
  );
}
