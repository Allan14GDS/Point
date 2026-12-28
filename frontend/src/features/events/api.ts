import { apiFetch } from "@/lib/api";
import type { Page } from "@/features/establishments/types";

export type EventType = "EVENT" | "LINEUP" | "PROMO";
export type RsvpStatus = "INTERESTED" | "CONFIRMED";

/** Evento/promo da agenda do point. Horários vêm com o offset do fuso do local. */
export interface EventItem {
  id: string;
  title: string;
  description: string | null;
  type: EventType;
  startsAt: string;
  endsAt: string | null;
  bannerUrl: string | null;
  interestedCount: number;
  confirmedCount: number;
  /** RSVP do usuário logado (nulo: sem RSVP ou visitante). */
  myRsvpStatus: RsvpStatus | null;
}

const base = (establishmentId: string) => `/api/establishments/${encodeURIComponent(establishmentId)}/events`;

export const eventsApi = {
  /** Vigentes e futuros, em ordem cronológica. 403 SUBSCRIPTION_INACTIVE. */
  list: (establishmentId: string, page = 0, size = 10, token?: string | null) =>
    apiFetch<Page<EventItem>>(`${base(establishmentId)}?page=${page}&size=${size}`, {}, token ?? undefined),

  /** Registra ou troca o RSVP; devolve o evento com contadores atualizados. 409 EVENT_ENDED. */
  rsvp: (establishmentId: string, eventId: string, status: RsvpStatus, token: string) =>
    apiFetch<EventItem>(
      `${base(establishmentId)}/${encodeURIComponent(eventId)}/rsvp`,
      { method: "PUT", body: JSON.stringify({ status }) },
      token,
    ),

  /** Remove o RSVP (idempotente). */
  removeRsvp: (establishmentId: string, eventId: string, token: string) =>
    apiFetch<EventItem>(`${base(establishmentId)}/${encodeURIComponent(eventId)}/rsvp`, { method: "DELETE" }, token),
};

export const EVENT_TYPE_LABEL: Record<EventType, string> = { EVENT: "Evento", LINEUP: "Line-up", PROMO: "Promo" };

/** Item da agenda da cidade: o evento + um resumo do estabelecimento (horários no fuso `timezone` dele). */
export interface CityEvent extends EventItem {
  establishmentId: string;
  establishmentName: string;
  establishmentCategory: string;
  neighborhood: string | null;
  city: string;
  timezone: string;
}

export type AgendaWindow = "ALL" | "TODAY" | "TOMORROW" | "WEEKEND";

export const agendaApi = {
  /** Público; com token, traz `myRsvpStatus`. Só eventos vigentes de locais ACTIVE/TRIAL, em ordem cronológica. */
  list: (window: AgendaWindow, page = 0, size = 10, token?: string | null) =>
    apiFetch<Page<CityEvent>>(`/api/events?window=${window}&page=${page}&size=${size}`, {}, token ?? undefined),
};
