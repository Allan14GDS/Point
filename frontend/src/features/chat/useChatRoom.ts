import { useCallback, useEffect, useRef, useState } from "react";
import { ApiError, NETWORK_ERROR } from "@/lib/api";
import { establishmentsApi } from "@/features/establishments/api";
import type { EstablishmentSummary } from "@/features/establishments/types";
import { chatApi } from "./api";
import type { ChatMessage, ChatMessagePage } from "./types";

const PAGE_SIZE = 30;
/** Atualização das novas mensagens e do status enquanto a aba está visível. */
const POLL_MS = 15_000;
const MAX_TIMEOUT = 2_147_483_647;

/** "unavailable": o local existe, mas a assinatura está inativa (PAST_DUE/CANCELED). */
export type RoomLoad = "loading" | "ready" | "not-found" | "unavailable" | "error";

export type SendResult =
  | { ok: true }
  | { ok: false; reason: "closed" | "unauthorized" | "error"; message: string };

/** Mensagens em ordem cronológica (mais antiga primeiro), sem ids repetidos. */
function merge(older: ChatMessage[], newer: ChatMessage[]): ChatMessage[] {
  const seen = new Set<number>();
  const out: ChatMessage[] = [];
  for (const m of [...older, ...newer]) {
    if (!seen.has(m.id)) {
      seen.add(m.id);
      out.push(m);
    }
  }
  return out.sort((a, b) => a.id - b.id);
}

const chronological = (page: ChatMessagePage) => [...page.items].reverse();

export function useChatRoom(establishmentId: string, token: string | null) {
  const [establishment, setEstablishment] = useState<EstablishmentSummary | null>(null);
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [olderCursor, setOlderCursor] = useState<string | null>(null);
  const [load, setLoad] = useState<RoomLoad>("loading");
  const [loadingOlder, setLoadingOlder] = useState(false);
  const [olderError, setOlderError] = useState(false);
  const [reloadKey, setReloadKey] = useState(0);

  // Refs para os callbacks assíncronos lerem o estado atual sem recriar timers.
  const dateRef = useRef<string | null>(null);
  const messagesRef = useRef<ChatMessage[]>([]);
  const idRef = useRef(establishmentId);
  idRef.current = establishmentId;
  messagesRef.current = messages;

  const applyFresh = useCallback((page: ChatMessagePage) => {
    dateRef.current = page.operationalDate;
    setMessages(chronological(page));
    setOlderCursor(page.nextCursor);
    setOlderError(false);
  }, []);

  // Carga inicial (e "tentar de novo").
  useEffect(() => {
    let cancelled = false;
    setLoad("loading");
    setEstablishment(null);
    setMessages([]);
    dateRef.current = null;
    Promise.all([establishmentsApi.get(establishmentId), chatApi.messages(establishmentId, { size: PAGE_SIZE })])
      .then(([est, page]) => {
        if (cancelled) return;
        setEstablishment(est);
        applyFresh(page);
        setLoad("ready");
      })
      .catch((err) => {
        if (cancelled) return;
        if (err instanceof ApiError && err.code === "SUBSCRIPTION_INACTIVE") return setLoad("unavailable");
        const notFound = err instanceof ApiError && (err.status === 404 || err.status === 400);
        setLoad(notFound ? "not-found" : "error");
      });
    return () => {
      cancelled = true;
    };
  }, [establishmentId, reloadKey, applyFresh]);

  const refreshStatus = useCallback(async () => {
    const id = idRef.current;
    try {
      const est = await establishmentsApi.get(id);
      if (idRef.current === id) setEstablishment(est);
    } catch {
      // Mantém o último status conhecido; a próxima rodada tenta de novo.
    }
  }, []);

  /** Busca a página mais recente e junta as mensagens novas. */
  const refreshMessages = useCallback(async () => {
    const id = idRef.current;
    let page: ChatMessagePage;
    try {
      page = await chatApi.messages(id, { size: PAGE_SIZE });
    } catch {
      return;
    }
    if (idRef.current !== id) return;

    // Virou a noite operacional: é outra sala, recomeça.
    if (page.operationalDate !== dateRef.current) return applyFresh(page);

    const lastId = messagesRef.current.at(-1)?.id ?? 0;
    const overlaps = page.nextCursor === null || page.items.some((m) => m.id <= lastId);
    // Chegaram mais mensagens do que cabe numa página desde a última busca: recomeça para não deixar buraco.
    if (!overlaps) return applyFresh(page);

    const newer = page.items.filter((m) => m.id > lastId);
    if (newer.length > 0) setMessages((prev) => merge(prev, newer));
  }, [applyFresh]);

  // Polling com a aba visível + atualização imediata ao voltar para a aba.
  useEffect(() => {
    if (load !== "ready") return;
    const tick = () => {
      if (document.visibilityState !== "visible") return;
      void refreshMessages();
      void refreshStatus();
    };
    const timer = setInterval(tick, POLL_MS);
    document.addEventListener("visibilitychange", tick);
    return () => {
      clearInterval(timer);
      document.removeEventListener("visibilitychange", tick);
    };
  }, [load, refreshMessages, refreshStatus]);

  // Reavalia o status no instante exato de fechamento/abertura informado pelo backend.
  const boundary = establishment?.status.open ? establishment.status.closesAt : establishment?.status.nextOpensAt;
  useEffect(() => {
    if (!boundary) return;
    const ms = new Date(boundary).getTime() - Date.now() + 500;
    const timer = setTimeout(() => void refreshStatus(), Math.min(Math.max(ms, 0), MAX_TIMEOUT));
    return () => clearTimeout(timer);
  }, [boundary, refreshStatus]);

  const loadOlder = useCallback(async (): Promise<boolean> => {
    if (!olderCursor || loadingOlder) return false;
    setLoadingOlder(true);
    setOlderError(false);
    try {
      // Mesma noite da primeira página: o cursor só faz sentido dentro dela.
      const page = await chatApi.messages(establishmentId, {
        cursor: olderCursor,
        date: dateRef.current,
        size: PAGE_SIZE,
      });
      setMessages((prev) => merge(chronological(page), prev));
      setOlderCursor(page.nextCursor);
      return true;
    } catch {
      setOlderError(true);
      return false;
    } finally {
      setLoadingOlder(false);
    }
  }, [establishmentId, olderCursor, loadingOlder]);

  const send = useCallback(
    async (content: string): Promise<SendResult> => {
      if (!token) return { ok: false, reason: "unauthorized", message: "Sua sessão expirou." };
      try {
        const sent = await chatApi.send(establishmentId, content, token);
        setMessages((prev) => merge(prev, [sent]));
        return { ok: true };
      } catch (err) {
        if (err instanceof ApiError) {
          if (err.code === "CHAT_CLOSED") {
            void refreshStatus();
            return { ok: false, reason: "closed", message: "O chat fechou e sua mensagem não foi enviada." };
          }
          if (err.code === "SUBSCRIPTION_INACTIVE")
            return { ok: false, reason: "error", message: "Este local não está disponível no momento." };
          if (err.status === 401) return { ok: false, reason: "unauthorized", message: "Sua sessão expirou." };
          if (err.code === NETWORK_ERROR)
            return { ok: false, reason: "error", message: "Sem conexão. Sua mensagem não foi enviada." };
          if (err.status === 400)
            return { ok: false, reason: "error", message: "Mensagem inválida. Confira o texto e tente de novo." };
        }
        return { ok: false, reason: "error", message: "Não foi possível enviar agora. Tente de novo." };
      }
    },
    [establishmentId, token, refreshStatus],
  );

  return {
    establishment,
    messages,
    load,
    retry: () => setReloadKey((k) => k + 1),
    hasOlder: olderCursor !== null,
    loadingOlder,
    olderError,
    loadOlder,
    send,
  };
}
