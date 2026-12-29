import { useState } from "react";
import { Link, useLocation } from "react-router";
import { motion } from "framer-motion";
import { CalendarDays, MapPin } from "lucide-react";
import { AppHeader } from "@/components/AppHeader";
import { SegmentedControl } from "@/components/SegmentedControl";
import { Skeleton } from "@/components/Skeleton";
import { useAuth } from "@/features/auth/AuthContext";
import { EventTicket } from "@/features/events/EventTicket";
import type { AgendaWindow } from "@/features/events/api";
import { CATEGORY_LABEL, type EstablishmentCategory } from "@/features/establishments/types";
import { useCityAgenda } from "./useCityAgenda";

const TABS: readonly { id: AgendaWindow; label: string }[] = [
  { id: "TODAY", label: "Hoje" },
  { id: "TOMORROW", label: "Amanhã" },
  { id: "WEEKEND", label: "Fds" },
  { id: "ALL", label: "Todos" },
];

const EMPTY: Record<AgendaWindow, { title: string; text: string }> = {
  TODAY: { title: "Nada programado para hoje", text: "Veja o que rola amanhã ou no fim de semana." },
  TOMORROW: { title: "Nada programado para amanhã", text: "Dê uma olhada em hoje, no fim de semana ou em todos os eventos." },
  WEEKEND: { title: "Fim de semana ainda sem programação", text: "Os locais costumam divulgar com antecedência. Volte em breve!" },
  ALL: { title: "Nenhum evento por aqui ainda", text: "Quando os locais publicarem a programação, ela aparece nesta lista." },
};

/** Agenda da cidade: eventos e promoções de todos os points, por janela, com RSVP direto da lista. */
export function AgendaPage() {
  const { token } = useAuth();
  const location = useLocation();
  const [window, setWindow] = useState<AgendaWindow>("TODAY");
  const agenda = useCityAgenda(window, token);

  return (
    <div className="min-h-dvh overflow-x-clip">
      <AppHeader />
      <main className="mx-auto max-w-3xl px-4 pb-24 md:pb-12">
        <motion.header
          initial={{ opacity: 0, y: 12 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.4, ease: "easeOut" }}
          className="pt-8 pb-5"
        >
          <h1 className="text-3xl leading-tight font-extrabold tracking-tight text-ink sm:text-4xl">Agenda da cidade</h1>
          <p className="mt-2 text-base text-muted sm:text-lg">Descubra o que acontece hoje e planeje os próximos dias</p>
        </motion.header>

        <div className="sticky top-[68px] z-20 -mx-4 bg-canvas/85 px-4 pb-3 backdrop-blur-xl">
          <SegmentedControl fitMobile label="Período da agenda" options={TABS} value={window} onChange={setWindow} />
        </div>

        <section aria-label="Eventos" aria-busy={agenda.load === "loading"} className="mt-2">
          {agenda.load === "loading" && (
            <ul className="space-y-4">
              {[0, 1, 2].map((i) => (
                <li key={i} aria-hidden>
                  <Skeleton className="h-44" />
                </li>
              ))}
            </ul>
          )}

          {agenda.load === "error" && (
            <div role="alert" className="rounded-2xl border border-line bg-card p-6 text-center shadow-soft">
              <p className="font-semibold text-ink">Não deu para carregar a agenda agora.</p>
              <p className="mt-1 text-sm text-muted">Verifique sua conexão e tente de novo.</p>
              <button
                type="button"
                onClick={agenda.retry}
                className="mt-4 min-h-11 rounded-full bg-brand px-5 text-sm font-bold text-on-brand hover:bg-brand-hover"
              >
                Tentar de novo
              </button>
            </div>
          )}

          {agenda.load === "ready" && agenda.items.length === 0 && (
            <div className="rounded-2xl border border-line bg-card p-8 text-center shadow-soft">
              <span aria-hidden className="mx-auto grid size-14 place-items-center rounded-full bg-peach text-hot">
                <CalendarDays size={26} strokeWidth={1.8} />
              </span>
              <p className="mt-4 font-bold text-ink">{EMPTY[window].title}</p>
              <p className="mt-1 text-sm text-muted">{EMPTY[window].text}</p>
              {window !== "ALL" && (
                <button
                  type="button"
                  onClick={() => setWindow("ALL")}
                  className="mt-4 min-h-11 rounded-full bg-peach px-5 text-sm font-semibold text-hot hover:bg-peach-strong"
                >
                  Ver todos os eventos
                </button>
              )}
            </div>
          )}

          {agenda.load === "ready" && agenda.items.length > 0 && (
            <ul className="space-y-4">
              {agenda.items.map((event) => (
                <EventTicket
                  key={event.id}
                  event={event}
                  timeZone={event.timezone}
                  busy={agenda.pending.has(event.id)}
                  error={agenda.errors[event.id] || null}
                  authenticated={Boolean(token)}
                  from={location.pathname}
                  onToggle={(status) => agenda.toggle(event, status)}
                  venue={
                    <Link
                      to={`/estabelecimentos/${event.establishmentId}`}
                      className="mb-1.5 inline-flex max-w-full items-center gap-1.5 rounded-full bg-peach px-2.5 py-1 text-xs font-semibold text-hot transition-colors hover:bg-peach-strong"
                    >
                      <MapPin size={14} strokeWidth={1.8} aria-hidden className="shrink-0" />
                      <span className="truncate">
                        {event.establishmentName}
                        {event.neighborhood ? ` · ${event.neighborhood}` : ""}
                      </span>
                      <span className="sr-only">
                        {" "}
                        ({CATEGORY_LABEL[event.establishmentCategory as EstablishmentCategory] ?? "Local"}), abrir página do local
                      </span>
                    </Link>
                  }
                />
              ))}
            </ul>
          )}

          {agenda.hasNext && (
            <button
              type="button"
              onClick={agenda.loadMore}
              disabled={agenda.loadingMore}
              className="mt-5 min-h-11 w-full rounded-full border border-line bg-card text-sm font-semibold text-ink shadow-soft hover:bg-peach disabled:opacity-60"
            >
              {agenda.loadingMore ? "Carregando…" : "Ver mais"}
            </button>
          )}
        </section>
      </main>
    </div>
  );
}
