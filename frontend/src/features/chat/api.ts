import { apiFetch } from "@/lib/api";
import type { ChatMessage, ChatMessagePage } from "./types";

const base = (establishmentId: string) => `/api/establishments/${encodeURIComponent(establishmentId)}/chat`;

export interface MessagesQuery {
  /** Mensagens mais antigas que este id. */
  cursor?: string | null;
  /** Noite operacional (YYYY-MM-DD). Sem ela, o backend usa a noite atual. */
  date?: string | null;
  size?: number;
}

export const chatApi = {
  messages: (establishmentId: string, { cursor, date, size }: MessagesQuery = {}) => {
    const params = new URLSearchParams();
    if (cursor) params.set("cursor", cursor);
    if (date) params.set("date", date);
    if (size) params.set("size", String(size));
    const qs = params.toString();
    return apiFetch<ChatMessagePage>(`${base(establishmentId)}/messages${qs ? `?${qs}` : ""}`);
  },

  /** 403 CHAT_CLOSED quando o local está fechado (nada é gravado); 401 com token inválido/expirado. */
  send: (establishmentId: string, content: string, token: string) =>
    apiFetch<ChatMessage>(
      `${base(establishmentId)}/messages`,
      { method: "POST", body: JSON.stringify({ content }) },
      token,
    ),
};
