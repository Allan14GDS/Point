import { useEffect, useState } from "react";
import { Link } from "react-router";
import { motion } from "framer-motion";
import { AlertTriangle, ArrowRight, Calendar, Store, Users } from "lucide-react";
import { PlaceCover } from "@/components/PlaceCover";
import { Skeleton } from "@/components/Skeleton";
import { useAuth } from "@/features/auth/AuthContext";
import { ChatStatusBadge } from "@/features/chat/ChatStatusBadge";
import { CATEGORY_LABEL, placeArea } from "@/features/establishments/types";
import { ownerApi, type OwnerSummary, type SubscriptionStatus } from "./api";
import { PanelShell } from "./PanelShell";

type State = { kind: "loading" } | { kind: "error" } | { kind: "ready"; items: OwnerSummary[] };

/** Meu Painel: os points do dono com status ao vivo e as métricas da noite. */
export function PanelHomePage() {
  const { token } = useAuth();
  const [state, setState] = useState<State>({ kind: "loading" });
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    if (!token) return;
    let cancelled = false;
    setState({ kind: "loading" });
    ownerApi
      .list(token)
      .then((p) => !cancelled && setState({ kind: "ready", items: p.items }))
      .catch(() => !cancelled && setState({ kind: "error" }));
    return () => {
      cancelled = true;
    };
  }, [token, reloadKey]);

  const count = state.kind === "ready" ? state.items.length : null;
  return (
    <PanelShell>
      <header>
        <h1 className="text-3xl font-extrabold tracking-tight text-ink">Seus estabelecimentos</h1>
        <p className="mt-1 text-sm text-muted">
          {count === null
            ? "Gerencie perfil, horários e agenda dos seus points."
            : `${count} ${count === 1 ? "point" : "points"} · gerencie perfil, horários e agenda.`}
        </p>
      </header>

      <section aria-label="Meus points" aria-busy={state.kind === "loading"} className="mt-8">
        {state.kind === "loading" && (
          <ul className="space-y-4">
            {[0, 1].map((i) => (
              <li key={i} aria-hidden>
                <Skeleton className="h-64" />
              </li>
            ))}
          </ul>
        )}
        {state.kind === "error" && (
          <div role="alert" className="rounded-2xl border border-line bg-card p-6 text-center shadow-soft">
            <p className="font-semibold text-ink">Não deu para carregar seus points.</p>
            <button
              type="button"
              onClick={() => setReloadKey((k) => k + 1)}
              className="mt-4 min-h-11 rounded-full bg-brand px-5 text-sm font-bold text-white hover:bg-brand-hover"
            >
              Tentar de novo
            </button>
          </div>
        )}
        {state.kind === "ready" && state.items.length === 0 && (
          <div className="rounded-2xl border border-line bg-peach p-6 text-center">
            <Store size={28} strokeWidth={1.8} aria-hidden className="mx-auto text-hot" />
            <p className="mt-3 font-semibold text-ink">Você ainda não tem nenhum point.</p>
            <p className="mt-1 text-sm text-muted">Fale com a gente para cadastrar seu estabelecimento.</p>
          </div>
        )}
        {state.kind === "ready" && state.items.length > 0 && (
          <ul className="space-y-5">
            {state.items.map((p, i) => (
              <OwnerCard key={p.id} p={p} index={i} />
            ))}
          </ul>
        )}
      </section>
    </PanelShell>
  );
}

const SUBSCRIPTION_BADGE: Record<SubscriptionStatus, { label: string; tone: string; warn: boolean }> = {
  ACTIVE: { label: "Ativo", tone: "bg-emerald-50 text-ok", warn: false },
  TRIAL: { label: "Trial", tone: "bg-amber-50 text-amber-700", warn: false },
  PAST_DUE: { label: "Pendência", tone: "bg-danger-bg text-danger", warn: true },
  CANCELED: { label: "Inativo", tone: "bg-danger-bg text-danger", warn: true },
};

function OwnerCard({ p, index }: { p: OwnerSummary; index: number }) {
  const badge = SUBSCRIPTION_BADGE[p.subscriptionStatus];
  return (
    <motion.li
      initial={{ opacity: 0, y: 12 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ delay: Math.min(index, 6) * 0.05 }}
      className="overflow-hidden rounded-2xl border border-line bg-card shadow-soft transition-shadow hover:shadow-lift"
    >
      <PlaceCover category={p.category} slug={p.slug} className="h-24" />
      <div className="p-5">
        <div className="flex items-start justify-between gap-3">
          <div className="min-w-0">
            <h2 className="truncate text-lg font-bold tracking-tight text-ink">{p.name}</h2>
            <p className="truncate text-sm text-muted">
              {CATEGORY_LABEL[p.category]} · {placeArea(p)}
            </p>
          </div>
          <span className={`inline-flex shrink-0 items-center gap-1 rounded-full px-2.5 py-1 text-xs font-bold ${badge.tone}`}>
            {badge.warn && <AlertTriangle size={13} strokeWidth={1.8} aria-hidden />}
            {badge.label}
          </span>
        </div>

        {badge.warn && (
          <p role="note" className="mt-3 flex items-start gap-2 rounded-2xl bg-danger-bg px-4 py-3 text-sm text-danger">
            <AlertTriangle size={16} strokeWidth={1.8} aria-hidden className="mt-0.5 shrink-0" />
            <span>
              <span className="font-bold">Assinatura {p.subscriptionStatus === "PAST_DUE" ? "em atraso" : "cancelada"}.</span> O local
              fica fora da descoberta e o painel está somente leitura até regularizar.
            </span>
          </p>
        )}

        <div className="mt-3">
          <ChatStatusBadge status={p.status} timeZone={p.timezone} />
        </div>
        <dl className="mt-4 grid grid-cols-2 gap-3">
          <div className="rounded-2xl bg-hot-bg px-4 py-3">
            <dt className="flex items-center gap-1.5 text-xs font-medium text-hot">
              <Users size={14} strokeWidth={1.8} aria-hidden />
              Check-ins hoje
            </dt>
            <dd className="mt-0.5 text-3xl font-extrabold tracking-tight text-ink tabular-nums">{p.checkinsTonight}</dd>
          </div>
          <div className="rounded-2xl bg-peach px-4 py-3">
            <dt className="flex items-center gap-1.5 text-xs font-medium text-muted">
              <Calendar size={14} strokeWidth={1.8} aria-hidden />
              Eventos ativos
            </dt>
            <dd className="mt-0.5 text-3xl font-extrabold tracking-tight text-ink tabular-nums">{p.currentEvents}</dd>
          </div>
        </dl>
        <Link
          to={`/painel/estabelecimentos/${p.id}`}
          className="mt-4 flex min-h-12 items-center justify-center gap-2 rounded-full bg-brand px-4 text-sm font-bold text-white shadow-soft transition-colors hover:bg-brand-hover"
        >
          Gerenciar<span className="sr-only"> {p.name}</span>
          <ArrowRight size={16} strokeWidth={1.8} aria-hidden />
        </Link>
      </div>
    </motion.li>
  );
}
