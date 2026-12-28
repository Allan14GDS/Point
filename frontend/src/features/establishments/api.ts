import { apiFetch } from "@/lib/api";
import type { EstablishmentCategory, EstablishmentDetail, EstablishmentSummary, Page } from "./types";

export interface ListFilters {
  /** Trecho do nome, bairro ou cidade (sem diferenciar maiúsculas). */
  q?: string;
  category?: EstablishmentCategory | null;
  openNow?: boolean;
}

/** O token é opcional: com ele, a API informa também se o usuário já fez check-in na noite. */
export const establishmentsApi = {
  /** Já vem ordenada: abertos agora, mais check-ins na noite, nome. */
  list: (page = 0, size = 20, token?: string | null, filters: ListFilters = {}) => {
    const params = new URLSearchParams({ page: String(page), size: String(size) });
    if (filters.q?.trim()) params.set("q", filters.q.trim());
    if (filters.category) params.set("category", filters.category);
    if (filters.openNow) params.set("openNow", "true");
    return apiFetch<Page<EstablishmentSummary>>(`/api/establishments?${params}`, {}, token ?? undefined);
  },

  /** 404 ESTABLISHMENT_NOT_FOUND; 400 se o id não for um UUID; 403 SUBSCRIPTION_INACTIVE. */
  get: (id: string, token?: string | null) =>
    apiFetch<EstablishmentDetail>(`/api/establishments/${encodeURIComponent(id)}`, {}, token ?? undefined),
};
