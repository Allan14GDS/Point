import { useCallback, useEffect, useRef, useState } from "react";
import { ApiError } from "@/lib/api";
import { checkinApi, type CheckinFeed } from "@/features/checkin/api";
import { establishmentsApi } from "@/features/establishments/api";
import type { EstablishmentDetail } from "@/features/establishments/types";

export type PointLoad = "loading" | "ready" | "not-found" | "unavailable" | "error";

const FEED_PAGE = 10;
const POLL_MS = 30_000;

/**
 * Carrega a página do point (detalhe + "Como está agora") e a mantém fresca enquanto a aba está visível.
 * Tudo da noite operacional (status, contagem, feed) vem pronto do backend, no fuso do local.
 */
export function usePointPage(establishmentId: string, token: string | null) {
  const [place, setPlace] = useState<EstablishmentDetail | null>(null);
  const [feed, setFeed] = useState<CheckinFeed | null>(null);
  const [load, setLoad] = useState<PointLoad>("loading");
  const [loadingMore, setLoadingMore] = useState(false);
  const [reloadKey, setReloadKey] = useState(0);
  const idRef = useRef(establishmentId);
  idRef.current = establishmentId;

  useEffect(() => {
    let cancelled = false;
    setLoad("loading");
    setPlace(null);
    setFeed(null);
    Promise.all([establishmentsApi.get(establishmentId, token), checkinApi.feed(establishmentId, 0, FEED_PAGE)])
      .then(([p, f]) => {
        if (cancelled) return;
        setPlace(p);
        setFeed(f);
        setLoad("ready");
      })
      .catch((err) => {
        if (cancelled) return;
        if (err instanceof ApiError && err.code === "SUBSCRIPTION_INACTIVE") return setLoad("unavailable");
        setLoad(err instanceof ApiError && (err.status === 404 || err.status === 400) ? "not-found" : "error");
      });
    return () => {
      cancelled = true;
    };
  }, [establishmentId, token, reloadKey]);

  /** Atualiza status, contagem e a primeira página do feed (descarta páginas extras já carregadas). */
  const refresh = useCallback(async () => {
    const id = idRef.current;
    try {
      const [p, f] = await Promise.all([establishmentsApi.get(id, token), checkinApi.feed(id, 0, FEED_PAGE)]);
      if (idRef.current !== id) return;
      setPlace(p);
      setFeed(f);
    } catch {
      // Mantém o que já está na tela; a próxima rodada tenta de novo.
    }
  }, [token]);

  useEffect(() => {
    if (load !== "ready") return;
    const tick = () => {
      if (document.visibilityState === "visible") void refresh();
    };
    const timer = setInterval(tick, POLL_MS);
    document.addEventListener("visibilitychange", tick);
    return () => {
      clearInterval(timer);
      document.removeEventListener("visibilitychange", tick);
    };
  }, [load, refresh]);

  const loadMore = useCallback(async () => {
    if (!feed?.hasNext || loadingMore) return;
    setLoadingMore(true);
    try {
      const next = await checkinApi.feed(idRef.current, feed.page + 1, FEED_PAGE);
      setFeed((cur) => (cur && next.operationalDate === cur.operationalDate ? { ...next, items: [...cur.items, ...next.items] } : next));
    } catch {
      // O botão continua disponível para tentar de novo.
    } finally {
      setLoadingMore(false);
    }
  }, [feed, loadingMore]);

  return { place, feed, load, loadingMore, loadMore, refresh, retry: () => setReloadKey((k) => k + 1) };
}
