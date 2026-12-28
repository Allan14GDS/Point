import { useCallback, useEffect, useRef, useState } from "react";
import { ApiError } from "@/lib/api";
import { ownerApi, type OwnerDetail } from "./api";

export type OwnerLoad = "loading" | "ready" | "not-found" | "forbidden" | "error";

const POLL_MS = 30_000;

/**
 * Detalhe do point para o painel. O status aberto/fechado é recalculado pelo backend: a cada 30s (aba
 * visível) só ele é atualizado, para não sobrescrever o que a pessoa está editando nos formulários.
 */
export function useOwnerEstablishment(id: string, token: string | null) {
  const [detail, setDetail] = useState<OwnerDetail | null>(null);
  const [load, setLoad] = useState<OwnerLoad>("loading");
  const [reloadKey, setReloadKey] = useState(0);
  const idRef = useRef(id);
  idRef.current = id;

  useEffect(() => {
    if (!token) return;
    let cancelled = false;
    setLoad("loading");
    ownerApi
      .detail(id, token)
      .then((d) => {
        if (cancelled) return;
        setDetail(d);
        setLoad("ready");
      })
      .catch((err) => {
        if (cancelled) return;
        if (err instanceof ApiError && err.status === 404) setLoad("not-found");
        else if (err instanceof ApiError && err.status === 403) setLoad("forbidden");
        else setLoad("error");
      });
    return () => {
      cancelled = true;
    };
  }, [id, token, reloadKey]);

  /** Atualiza só o status ao vivo (depois de salvar horários/exceções e no polling). */
  const refreshStatus = useCallback(async () => {
    if (!token) return;
    const current = idRef.current;
    try {
      const fresh = await ownerApi.detail(current, token);
      if (idRef.current === current) setDetail((d) => (d ? { ...d, status: fresh.status } : d));
    } catch {
      // Mantém o último status conhecido.
    }
  }, [token]);

  useEffect(() => {
    if (load !== "ready") return;
    const tick = () => {
      if (document.visibilityState === "visible") void refreshStatus();
    };
    const timer = setInterval(tick, POLL_MS);
    document.addEventListener("visibilitychange", tick);
    return () => {
      clearInterval(timer);
      document.removeEventListener("visibilitychange", tick);
    };
  }, [load, refreshStatus]);

  return { detail, setDetail, load, refreshStatus, retry: () => setReloadKey((k) => k + 1) };
}
