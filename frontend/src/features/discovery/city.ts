import { useSyncExternalStore } from "react";
import type { EstablishmentSummary } from "@/features/establishments/types";

/** Cidade em que o usuário está buscando. A API ainda não filtra por cidade: o filtro é no cliente. */
export interface City {
  name: string;
  /** UF; ausente quando o usuário digita só o nome. */
  state?: string;
}

export const DEFAULT: City = { name: "Guarapari", state: "ES" };

export const SUGGESTED_CITIES: City[] = [
  DEFAULT,
  { name: "Vitória", state: "ES" },
  { name: "Rio de Janeiro", state: "RJ" },
  { name: "São Paulo", state: "SP" },
];

export const cityLabel = (c: City) => (c.state ? `${c.name}, ${c.state}` : c.name);

/** Sem acentos, caixa ou espaços sobrando: "sao  paulo" casa com "São Paulo". */
const fold = (s: string) => s.normalize("NFD").replace(/\p{Diacritic}/gu, "").replace(/\s+/g, " ").trim().toLowerCase();

export const inCity = (p: Pick<EstablishmentSummary, "city" | "state">, c: City) =>
  fold(p.city) === fold(c.name) && (!c.state || fold(p.state) === fold(c.state));

export const sameCity = (a: City, b: City) => cityLabel(a) === cityLabel(b);

/** Texto livre ("Vila Velha" ou "Vila Velha, es"); se for uma sugestão, usa a grafia dela. */
export function parseCity(text: string): City | null {
  const [name = "", uf = ""] = text.split(",").map((part) => part.trim());
  if (!name) return null;
  const state = /^[a-z]{2}$/i.test(uf) ? uf.toUpperCase() : undefined;
  const known = SUGGESTED_CITIES.find((c) => fold(c.name) === fold(name) && (!state || c.state === state));
  return known ?? { name, state };
}

const KEY = "point.city";

function read(): City {
  try {
    return parseCity(localStorage.getItem(KEY) ?? "") ?? DEFAULT;
  } catch {
    return DEFAULT; // armazenamento bloqueado
  }
}

let current = read();
const listeners = new Set<() => void>();

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => void listeners.delete(listener);
}

export function setCity(next: City) {
  current = next;
  try {
    localStorage.setItem(KEY, cityLabel(next));
  } catch {
    // sem persistência: vale só nesta sessão
  }
  listeners.forEach((l) => l());
}

export const useCity = () => useSyncExternalStore(subscribe, () => current);
