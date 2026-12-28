import { apiFetch } from "@/lib/api";

export interface CheckinInput {
  anonymous: boolean;
  vibeTags?: string[];
  caption?: string;
}

export interface CheckinResult {
  id: string;
  /** Noite operacional (no fuso do local): 01:30 de sábado ainda é a noite de sexta. */
  operationalDate: string;
  anonymous: boolean;
  vibeTags: string[];
  caption: string | null;
  createdAt: string;
  /** Pessoas com check-in na noite, já contando este. */
  count: number;
}

/** Check-in público (anônimos nunca aparecem). `createdAt` vem com o offset do fuso do local. */
export interface CheckinFeedItem {
  id: string;
  username: string;
  name: string;
  createdAt: string;
  vibeTags: string[];
  caption: string | null;
}

export interface CheckinFeed {
  operationalDate: string;
  timezone: string;
  /** Todas as pessoas da noite (públicas + anônimas). */
  totalCount: number;
  anonymousCount: number;
  topVibes: { tag: string; count: number }[];
  items: CheckinFeedItem[];
  page: number;
  size: number;
  hasNext: boolean;
}

const base = (id: string) => `/api/establishments/${encodeURIComponent(id)}/checkins`;

export const checkinApi = {
  /** 409 ALREADY_CHECKED_IN; 403 ESTABLISHMENT_CLOSED | SUBSCRIPTION_INACTIVE; 400 INVALID_VIBE_TAG; 401 sem sessão. */
  create: (establishmentId: string, input: CheckinInput, token: string) =>
    apiFetch<CheckinResult>(base(establishmentId), { method: "POST", body: JSON.stringify(input) }, token),

  /** Público: check-ins da noite operacional atual, mais recentes primeiro. */
  feed: (establishmentId: string, page = 0, size = 10) =>
    apiFetch<CheckinFeed>(`${base(establishmentId)}?page=${page}&size=${size}`),
};
