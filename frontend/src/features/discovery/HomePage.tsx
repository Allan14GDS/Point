import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { useAuth } from "@/features/auth/AuthContext";
import { AppHeader } from "@/components/AppHeader";
import { AnimatePresence, motion } from "framer-motion";
import { SegmentedControl } from "@/components/SegmentedControl";
import { establishmentsApi, type ListFilters } from "@/features/establishments/api";
import { CATEGORY_LABEL, type EstablishmentCategory, type EstablishmentSummary } from "@/features/establishments/types";
import { movementOf, VIBE_FILTERS, type VibeFilter } from "@/features/establishments/movement";
import { EstablishmentCard, EstablishmentCardSkeleton, LIST_VARIANTS } from "./EstablishmentCard";
import { CategoryStrip } from "./CategoryStrip";
import { OpenNowToggle } from "./OpenNowToggle";
import { SearchPill } from "./SearchPill";
import { SpotlightBanner } from "./SpotlightBanner";
import { TonightHero } from "./TonightHero";

type ListState =
  | { kind: "loading" }
  | { kind: "error" }
  | {
      kind: "ready";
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

export function HomePage() {
  const { token } = useAuth();
  const [state, setState] = useState<ListState>({ kind: "loading" });
  const [search, setSearch] = useState("");
  const [debouncedSearch, setDebouncedSearch] = useState("");
  const [category, setCategory] = useState<EstablishmentCategory | null>(null);
  const [openNow, setOpenNow] = useState(false);
  /** Filtro rápido de clima: client-side, sobre os points já carregados. */
  const [vibe, setVibe] = useState<VibeFilter>("all");
  /** Só a resposta da requisição mais recente vale (digitar rápido não pode embaralhar a lista). */
  const requestId = useRef(0);
  const searchRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    const timer = setTimeout(() => setDebouncedSearch(search.trim()), SEARCH_DEBOUNCE_MS);
    return () => clearTimeout(timer);
  }, [search]);

  const filters = useMemo<ListFilters>(
    () => ({ q: debouncedSearch, category, openNow }),
    [debouncedSearch, category, openNow],
  );
  const hasFilters = debouncedSearch !== "" || category !== null || openNow || vibe !== "all";

  const loadFirst = useCallback(() => {
    const id = ++requestId.current;
    setState((s) => (s.kind === "ready" ? { ...s, refreshing: true } : { kind: "loading" }));
    establishmentsApi
      .list(0, PAGE_SIZE, token, filters)
      .then((p) => {
        if (id === requestId.current)
          setState({ kind: "ready", items: p.items, page: 0, hasNext: p.hasNext, loadingMore: false, refreshing: false });
      })
      .catch(() => {
        if (id === requestId.current) setState({ kind: "error" });
      });
  }, [token, filters]);

  // Recarrega ao entrar/sair (o "você está aqui" depende do usuário) e ao mudar busca/filtros.
  useEffect(loadFirst, [loadFirst]);

  async function loadMore() {
    if (state.kind !== "ready" || state.loadingMore) return;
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
      setState((s) => (s.kind === "ready" ? { ...s, loadingMore: false } : s));
    }
  }

  function updateCheckin(id: string, patch: Partial<EstablishmentSummary>) {
    setState((s) =>
      s.kind === "ready" ? { ...s, items: s.items.map((p) => (p.id === id ? { ...p, ...patch } : p)) } : s,
    );
  }

  function clearFilters() {
    setSearch("");
    setDebouncedSearch("");
    setCategory(null);
    setOpenNow(false);
    setVibe("all");
  }

  const top = useMemo(() => (state.kind === "ready" ? topPlace(state.items) : undefined), [state]);
  // "Bombando" é escasso: só o #1 da noite, e só se o movimento for realmente alto.
  const trendingId = top && movementOf(top).level === "high" ? top.id : null;
  const visible = useMemo(() => {
    if (state.kind !== "ready") return [];
    return vibe === "all" ? state.items : state.items.filter((p) => movementOf(p).level === vibe);
  }, [state, vibe]);
  const showSpotlight = !hasFilters && state.kind === "ready" && !state.refreshing && top !== undefined;
  const first = state.kind === "ready" ? state.items[0] : undefined;
  const city = first ? `${first.city}, ${first.state}` : undefined;

  return (
    <div className="min-h-dvh overflow-x-clip">
      <AppHeader city={city} />
      <main className="mx-auto max-w-6xl pb-24 md:pb-12">
        <TonightHero />

        <div className="px-4 pt-1 pb-3">
          <SearchPill
            value={search}
            onChange={setSearch}
            onSubmit={() => setDebouncedSearch(search.trim())}
            inputRef={searchRef}
            maxLength={MAX_QUERY}
          />
          <div className="mt-4">
            <CategoryStrip categories={CATEGORY_CHIPS} value={category} onChange={setCategory} />
          </div>
          <div className="mt-4 flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
            <div className="flex flex-col items-stretch gap-2 sm:flex-row sm:items-center sm:gap-3">
              <span id="vibe-label" className="shrink-0 text-sm font-semibold text-ink">
                Qual é a sua vibe?
              </span>
              <SegmentedControl fitMobile label="Qual é a sua vibe?" options={VIBE_FILTERS} value={vibe} onChange={setVibe} />
            </div>
            <div className="self-start sm:self-auto">
              <OpenNowToggle checked={openNow} onChange={setOpenNow} />
            </div>
          </div>
        </div>

      <section
        aria-label="Estabelecimentos"
        aria-busy={state.kind === "loading" || (state.kind === "ready" && state.refreshing)}
        className="px-4 pt-2"
      >
        <AnimatePresence initial={false}>{showSpotlight && top && <SpotlightBanner key="spotlight" place={top} />}</AnimatePresence>

        {state.kind === "loading" && (
          <ul className="grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-3">
            {[0, 1, 2, 3].map((i) => (
              <EstablishmentCardSkeleton key={i} />
            ))}
          </ul>
        )}

        {state.kind === "error" && (
          <div role="alert" className="rounded-2xl border border-line bg-card p-6 text-center shadow-soft">
            <p className="font-semibold text-ink">Não deu para carregar os points agora.</p>
            <p className="mt-1 text-sm text-muted">Verifique sua conexão e tente de novo.</p>
            <button
              type="button"
              onClick={loadFirst}
              className="mt-4 min-h-11 rounded-full bg-brand px-5 text-sm font-bold text-white hover:bg-brand-hover"
            >
              Tentar de novo
            </button>
          </div>
        )}

        {state.kind === "ready" && visible.length === 0 && !state.refreshing && (
          <div className="rounded-2xl border border-line bg-card p-6 text-center shadow-soft">
            <p className="font-semibold text-ink">{hasFilters ? "Nenhum point com esses filtros." : "Nenhum point por aqui ainda."}</p>
            <p className="mt-1 text-sm text-muted">
              {hasFilters
                ? "Tente outra busca ou veja todos os points."
                : "Logo os bares, restaurantes e eventos da cidade aparecem nesta lista."}
            </p>
            {hasFilters && (
              <button
                type="button"
                onClick={clearFilters}
                className="mt-4 min-h-11 rounded-full bg-peach px-5 text-sm font-semibold text-hot hover:bg-peach-strong"
              >
                Limpar filtros
              </button>
            )}
          </div>
        )}

        {state.kind === "ready" && (visible.length > 0 || state.hasNext) && (
          <div className={state.refreshing ? "opacity-50 transition-opacity" : "transition-opacity"}>
            {visible.length > 0 && (
              <>
                <p className="sr-only" role="status">
                  {visible.length} {visible.length === 1 ? "point encontrado" : "points encontrados"}
                </p>
                <motion.ul
                  variants={LIST_VARIANTS}
                  initial="hidden"
                  animate="show"
                  className="grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-3"
                >
                  {visible.map((place) => (
                    <EstablishmentCard
                      key={place.id}
                      place={place}
                      trending={place.id === trendingId}
                      onCheckinChange={updateCheckin}
                    />
                  ))}
                </motion.ul>
              </>
            )}
            {state.hasNext && (
              <button
                type="button"
                onClick={loadMore}
                disabled={state.loadingMore}
                className="mt-5 min-h-11 w-full rounded-full border border-line bg-card text-sm font-semibold text-ink shadow-soft hover:bg-peach disabled:opacity-60"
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
