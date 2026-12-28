import { useLocation } from "react-router";
import { useAuth } from "@/features/auth/AuthContext";
import { EventTicket } from "@/features/events/EventTicket";
import { useEvents } from "./useEvents";

/** "Agenda & Promos": eventos, line-ups e promoções vigentes, com RSVP ("Tenho interesse" / "Eu vou"). */
export function AgendaSection({ establishmentId, timeZone }: { establishmentId: string; timeZone: string }) {
  const { token } = useAuth();
  const location = useLocation();
  const agenda = useEvents(establishmentId, token);

  return (
    <section aria-labelledby="agenda-title" className="rounded-2xl border border-line bg-card p-5 shadow-soft">
      <h2 id="agenda-title" className="text-lg font-bold tracking-tight text-ink">
        Agenda & Promos
      </h2>

      {agenda.load === "loading" && (
        <div aria-busy className="mt-4 space-y-3">
          {[0, 1].map((i) => (
            <div key={i} className="skeleton h-28 rounded-2xl" />
          ))}
        </div>
      )}

      {agenda.load === "error" && (
        <div role="alert" className="mt-3 text-sm">
          <p className="text-muted">Não deu para carregar a agenda agora.</p>
          <button
            type="button"
            onClick={agenda.retry}
            className="mt-2 min-h-10 rounded-full bg-peach px-4 text-sm font-semibold text-hot hover:bg-peach-strong"
          >
            Tentar de novo
          </button>
        </div>
      )}

      {agenda.load === "ready" && agenda.items.length === 0 && (
        <p className="mt-2 text-sm text-muted">Nenhum evento ou promoção programado por enquanto. Volte em breve!</p>
      )}

      {agenda.load === "ready" && agenda.items.length > 0 && (
        <ul className="mt-4 space-y-3">
          {agenda.items.map((event) => (
            <EventTicket
              key={event.id}
              event={event}
              timeZone={timeZone}
              busy={agenda.pending.has(event.id)}
              error={agenda.errors[event.id] || null}
              authenticated={Boolean(token)}
              from={location.pathname}
              onToggle={(status) => agenda.toggle(event, status)}
            />
          ))}
        </ul>
      )}

      {agenda.hasNext && (
        <button
          type="button"
          onClick={agenda.loadMore}
          disabled={agenda.loadingMore}
          className="mt-4 min-h-11 w-full rounded-full bg-peach text-sm font-semibold text-hot hover:bg-peach-strong disabled:opacity-60"
        >
          {agenda.loadingMore ? "Carregando…" : "Ver mais"}
        </button>
      )}
    </section>
  );
}

