import { useCallback, useEffect, useRef, useState } from "react";
import { ApiError, NETWORK_ERROR } from "@/lib/api";
import { eventsApi, type EventItem, type RsvpStatus } from "@/features/events/api";

export type EventsLoad = "loading" | "ready" | "error";

const PAGE = 10;

/** Agenda do point + RSVP. As respostas do PUT/DELETE já trazem o evento com contadores atualizados. */
export function useEvents(establishmentId: string, token: string | null) {
  const [items, setItems] = useState<EventItem[]>([]);
  const [load, setLoad] = useState<EventsLoad>("loading");
  const [page, setPage] = useState(0);
  const [hasNext, setHasNext] = useState(false);
  const [loadingMore, setLoadingMore] = useState(false);
  const [reloadKey, setReloadKey] = useState(0);
  /** Eventos com RSVP em andamento (bloqueia clique duplo) e erro por evento. */
  const [pending, setPending] = useState<ReadonlySet<string>>(new Set());
  const [errors, setErrors] = useState<Readonly<Record<string, string>>>({});
  const idRef = useRef(establishmentId);
  idRef.current = establishmentId;

  useEffect(() => {
    let cancelled = false;
    setLoad("loading");
    eventsApi
      .list(establishmentId, 0, PAGE, token)
      .then((p) => {
        if (cancelled) return;
        setItems(p.items);
        setPage(0);
        setHasNext(p.hasNext);
        setErrors({});
        setLoad("ready");
      })
      .catch(() => !cancelled && setLoad("error"));
    return () => {
      cancelled = true;
    };
  }, [establishmentId, token, reloadKey]);

  const loadMore = useCallback(async () => {
    if (!hasNext || loadingMore) return;
    setLoadingMore(true);
    try {
      const p = await eventsApi.list(idRef.current, page + 1, PAGE, token);
      setItems((cur) => [...cur, ...p.items.filter((e) => !cur.some((c) => c.id === e.id))]);
      setPage(p.page);
      setHasNext(p.hasNext);
    } catch {
      // O botão continua disponível para tentar de novo.
    } finally {
      setLoadingMore(false);
    }
  }, [hasNext, loadingMore, page, token]);

  /**
   * Alterna o RSVP: clicar no status atual remove; outro status troca. Retorna "unauthorized" sem sessão
   * (o chamador manda para /entrar).
   */
  const toggle = useCallback(
    async (event: EventItem, status: RsvpStatus): Promise<"ok" | "unauthorized"> => {
      if (!token) return "unauthorized";
      if (pending.has(event.id)) return "ok";
      setPending((p) => new Set(p).add(event.id));
      setErrors((e) => ({ ...e, [event.id]: "" }));
      try {
        const updated =
          event.myRsvpStatus === status
            ? await eventsApi.removeRsvp(idRef.current, event.id, token)
            : await eventsApi.rsvp(idRef.current, event.id, status, token);
        setItems((cur) => cur.map((e) => (e.id === updated.id ? updated : e)));
      } catch (err) {
        let message = "Não foi possível salvar agora. Tente de novo.";
        if (err instanceof ApiError) {
          if (err.code === "EVENT_ENDED") {
            message = "Esse evento já terminou.";
            setItems((cur) => cur.filter((e) => e.id !== event.id));
          } else if (err.code === NETWORK_ERROR) message = "Sem conexão. Tente de novo.";
          else if (err.status === 401) message = "Sua sessão expirou. Entre de novo.";
          else if (err.code === "SUBSCRIPTION_INACTIVE") message = "Este local não está disponível no momento.";
        }
        setErrors((e) => ({ ...e, [event.id]: message }));
      } finally {
        setPending((p) => {
          const next = new Set(p);
          next.delete(event.id);
          return next;
        });
      }
      return "ok";
    },
    [token, pending],
  );

  return { items, load, hasNext, loadingMore, loadMore, toggle, pending, errors, retry: () => setReloadKey((k) => k + 1) };
}
