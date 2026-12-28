import { useCallback, useEffect, useRef, useState } from "react";
import { ApiError, NETWORK_ERROR } from "@/lib/api";
import { agendaApi, eventsApi, type AgendaWindow, type CityEvent, type RsvpStatus } from "@/features/events/api";

export type AgendaLoad = "loading" | "ready" | "error";

const PAGE = 10;

/** Agenda da cidade por janela (hoje, amanhã, fim de semana, todos) + RSVP direto da lista. */
export function useCityAgenda(window: AgendaWindow, token: string | null) {
  const [items, setItems] = useState<CityEvent[]>([]);
  const [load, setLoad] = useState<AgendaLoad>("loading");
  const [page, setPage] = useState(0);
  const [hasNext, setHasNext] = useState(false);
  const [loadingMore, setLoadingMore] = useState(false);
  const [reloadKey, setReloadKey] = useState(0);
  const [pending, setPending] = useState<ReadonlySet<string>>(new Set());
  const [errors, setErrors] = useState<Readonly<Record<string, string>>>({});
  /** Só a resposta da requisição mais recente vale (trocar de aba rápido não pode embaralhar a lista). */
  const requestId = useRef(0);

  useEffect(() => {
    const id = ++requestId.current;
    setLoad("loading");
    agendaApi
      .list(window, 0, PAGE, token)
      .then((p) => {
        if (id !== requestId.current) return;
        setItems(p.items);
        setPage(0);
        setHasNext(p.hasNext);
        setErrors({});
        setLoad("ready");
      })
      .catch(() => id === requestId.current && setLoad("error"));
  }, [window, token, reloadKey]);

  const loadMore = useCallback(async () => {
    if (!hasNext || loadingMore) return;
    const id = requestId.current;
    setLoadingMore(true);
    try {
      const p = await agendaApi.list(window, page + 1, PAGE, token);
      if (id !== requestId.current) return;
      setItems((cur) => [...cur, ...p.items.filter((e) => !cur.some((c) => c.id === e.id))]);
      setPage(p.page);
      setHasNext(p.hasNext);
    } catch {
      // O botão continua disponível para tentar de novo.
    } finally {
      setLoadingMore(false);
    }
  }, [hasNext, loadingMore, page, token, window]);

  /** Clicar no status atual remove o RSVP; outro status troca. Sem sessão devolve "unauthorized". */
  const toggle = useCallback(
    async (event: CityEvent, status: RsvpStatus): Promise<"ok" | "unauthorized"> => {
      if (!token) return "unauthorized";
      if (pending.has(event.id)) return "ok";
      setPending((p) => new Set(p).add(event.id));
      setErrors((e) => ({ ...e, [event.id]: "" }));
      try {
        const updated =
          event.myRsvpStatus === status
            ? await eventsApi.removeRsvp(event.establishmentId, event.id, token)
            : await eventsApi.rsvp(event.establishmentId, event.id, status, token);
        // A resposta do RSVP não traz o resumo do local: preserva o que a lista já tinha.
        setItems((cur) => cur.map((e) => (e.id === updated.id ? { ...e, ...updated } : e)));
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
