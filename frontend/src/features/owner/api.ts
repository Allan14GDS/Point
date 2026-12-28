import { apiFetch, ApiError, NETWORK_ERROR } from "@/lib/api";
import type { EventItem, EventType } from "@/features/events/api";
import type {
  EstablishmentCategory,
  OperatingStatus,
  Page,
  RegularHours,
  TonightOverride,
} from "@/features/establishments/types";

export type SubscriptionStatus = "ACTIVE" | "TRIAL" | "PAST_DUE" | "CANCELED";

export interface OwnerSummary {
  id: string;
  name: string;
  slug: string;
  category: EstablishmentCategory;
  neighborhood: string | null;
  city: string;
  timezone: string;
  subscriptionStatus: SubscriptionStatus;
  status: OperatingStatus;
  /** Check-ins (públicos + anônimos) na noite operacional vigente. */
  checkinsTonight: number;
  /** Eventos/promos vigentes (em andamento ou futuros). */
  currentEvents: number;
}

export interface OwnerDetail {
  id: string;
  name: string;
  slug: string;
  category: EstablishmentCategory;
  priceTier: number;
  description: string | null;
  address: string;
  neighborhood: string | null;
  city: string;
  state: string;
  timezone: string;
  ambienceTags: string[];
  instagramHandle: string | null;
  menuUrl: string | null;
  subscriptionStatus: SubscriptionStatus;
  /** Assinatura ACTIVE/TRIAL. Falso = painel somente leitura (alterações respondem 403 SUBSCRIPTION_INACTIVE). */
  manageable: boolean;
  status: OperatingStatus;
  regularHours: RegularHours[];
}

/** Perfil completo do formulário. Texto vazio limpa os campos opcionais. */
export interface ProfileInput {
  name: string;
  description: string;
  neighborhood: string;
  address: string;
  menuUrl: string;
  instagramHandle: string;
  ambienceTags: string[];
  category: EstablishmentCategory;
  timezone: string;
}

export interface HoursDayInput {
  dayOfWeek: number;
  closed: boolean;
  /** "HH:mm". */
  openTime?: string;
  closeTime?: string;
}

export interface OwnerHours {
  regularHours: RegularHours[];
  status: OperatingStatus;
}

export interface OverrideInput {
  /** Noite operacional (YYYY-MM-DD) em que a exceção começa. */
  date: string;
  closed: boolean;
  openTime?: string;
  closeTime?: string;
  reason?: string;
}

export interface EventInput {
  title: string;
  description?: string;
  type: EventType;
  /** Horário de parede no fuso do estabelecimento: "YYYY-MM-DDTHH:mm". */
  startsAt: string;
  endsAt?: string;
  bannerUrl?: string;
}

const base = (id: string) => `/api/owner/establishments/${encodeURIComponent(id)}`;
const json = (method: string, body: unknown): RequestInit => ({ method, body: JSON.stringify(body) });

/** Painel B2B. 403 FORBIDDEN (não é seu / sem role), 403 SUBSCRIPTION_INACTIVE (alterações), 404. */
export const ownerApi = {
  list: (token: string, page = 0, size = 50) =>
    apiFetch<Page<OwnerSummary>>(`/api/owner/establishments?page=${page}&size=${size}`, {}, token),
  detail: (id: string, token: string) => apiFetch<OwnerDetail>(base(id), {}, token),
  update: (id: string, input: ProfileInput, token: string) => apiFetch<OwnerDetail>(base(id), json("PATCH", input), token),
  replaceHours: (id: string, days: HoursDayInput[], token: string) =>
    apiFetch<OwnerHours>(`${base(id)}/hours`, json("PUT", { days }), token),
  overrides: (id: string, token: string) => apiFetch<Page<TonightOverride>>(`${base(id)}/overrides?size=100`, {}, token),
  upsertOverride: (id: string, input: OverrideInput, token: string) =>
    apiFetch<TonightOverride>(`${base(id)}/overrides`, json("POST", input), token),
  deleteOverride: (id: string, date: string, token: string) =>
    apiFetch<void>(`${base(id)}/overrides/${encodeURIComponent(date)}`, { method: "DELETE" }, token),
  events: (id: string, token: string) => apiFetch<Page<EventItem>>(`${base(id)}/events?size=50`, {}, token),
  createEvent: (id: string, input: EventInput, token: string) =>
    apiFetch<EventItem>(`${base(id)}/events`, json("POST", input), token),
  deleteEvent: (id: string, eventId: string, token: string) =>
    apiFetch<void>(`${base(id)}/events/${encodeURIComponent(eventId)}`, { method: "DELETE" }, token),
};

export const SUBSCRIPTION_LABEL: Record<SubscriptionStatus, string> = {
  ACTIVE: "Assinatura ativa",
  TRIAL: "Período de teste",
  PAST_DUE: "Pagamento pendente",
  CANCELED: "Assinatura cancelada",
};

/** Mensagem amigável para falhas de gravação (a API já devolve texto claro nos erros de validação). */
export function ownerErrorMessage(err: unknown): string {
  if (err instanceof ApiError) {
    if (err.code === NETWORK_ERROR) return "Sem conexão. Tente de novo.";
    if (err.status === 401) return "Sua sessão expirou. Entre de novo.";
    if (err.code === "SUBSCRIPTION_INACTIVE") return "Assinatura inativa: alterações bloqueadas até regularizar.";
    if (err.code === "FORBIDDEN") return "Você não tem permissão para alterar este point.";
    if (err.code?.startsWith("INVALID_") || err.code === "EVENT_IN_PAST") return err.message;
    if (err.status === 400) return "Confira os campos e tente de novo.";
  }
  return "Não foi possível salvar agora. Tente de novo.";
}
