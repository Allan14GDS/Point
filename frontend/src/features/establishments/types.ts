export type ScheduleSource = "REGULAR" | "OVERRIDE" | "NONE";

/** Status de funcionamento calculado no backend; é o mesmo que libera ou bloqueia o chat. */
export interface OperatingStatus {
  open: boolean;
  operationalDate: string;
  opensAt: string | null;
  closesAt: string | null;
  nextOpensAt: string | null;
  nextClosesAt: string | null;
  source: ScheduleSource | null;
  reason: string | null;
}

export type EstablishmentCategory =
  | "BAR"
  | "PUB"
  | "NIGHTCLUB"
  | "LOUNGE"
  | "RESTAURANT"
  | "LIVE_MUSIC"
  | "BEACH_CLUB"
  | "OTHER";

export interface EstablishmentSummary {
  id: string;
  name: string;
  slug: string;
  category: EstablishmentCategory;
  priceTier: 1 | 2 | 3;
  neighborhood: string | null;
  city: string;
  state: string;
  /** Fuso IANA do local (ex.: America/Recife): horários do status são exibidos nele. */
  timezone: string;
  /** Ambiências marcadas pelo dono (agitado, musica_ao_vivo, intimista...). */
  ambienceTags: string[];
  status: OperatingStatus;
  /** Pessoas com check-in na noite operacional atual (anônimos incluídos). */
  checkinCount: number;
  /** O usuário logado já fez check-in nesta noite (sempre falso para visitante). */
  checkedIn: boolean;
  checkedInAnonymously: boolean;
  featuredEvent: FeaturedEvent | null;
}

/** Evento/promo em destaque no card (primeiro vigente dos próximos 7 dias). */
export interface FeaturedEvent {
  id: string;
  title: string;
  type: "EVENT" | "LINEUP" | "PROMO";
  startsAt: string;
  endsAt: string | null;
}

/** Linha da grade semanal. `dayOfWeek`: 0 = domingo ... 6 = sábado. Horários ("18:00:00") são relógio de parede do local. */
export interface RegularHours {
  dayOfWeek: number;
  closed: boolean;
  openTime: string | null;
  closeTime: string | null;
  closesNextDay: boolean;
}

/** Exceção de horário da noite vigente (ex.: "Especial DJ Areia"). */
export interface TonightOverride {
  date: string;
  closed: boolean;
  openTime: string | null;
  closeTime: string | null;
  closesNextDay: boolean;
  reason: string | null;
}

/** Página do point (`GET /api/establishments/{id}`): o resumo + dados extras. */
export interface EstablishmentDetail extends EstablishmentSummary {
  description: string | null;
  address: string;
  instagramHandle: string | null;
  menuUrl: string | null;
  regularHours: RegularHours[];
  tonightOverride: TonightOverride | null;
}

export interface Page<T> {
  items: T[];
  page: number;
  size: number;
  hasNext: boolean;
}

export const CATEGORY_LABEL: Record<EstablishmentCategory, string> = {
  BAR: "Bar",
  PUB: "Pub",
  NIGHTCLUB: "Balada",
  LOUNGE: "Lounge",
  RESTAURANT: "Restaurante",
  LIVE_MUSIC: "Música ao vivo",
  BEACH_CLUB: "Beach club",
  OTHER: "Outro",
};

export const priceLabel = (tier: number) => "$".repeat(tier);

export const AMBIENCE_LABEL: Record<string, string> = {
  agitado: "Agitado",
  musica_ao_vivo: "Música ao vivo",
  eletronica_dj: "Eletrônica/DJ",
  intimista: "Intimista",
  tranquilo: "Tranquilo",
  familiar: "Familiar",
};

export const ambienceLabel = (tag: string) => AMBIENCE_LABEL[tag] ?? tag;

/** "Recife Antigo · Recife" (ou só a cidade, sem bairro). */
export const placeArea = (p: Pick<EstablishmentSummary, "neighborhood" | "city">) =>
  p.neighborhood ? `${p.neighborhood} · ${p.city}` : p.city;
