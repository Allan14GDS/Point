/** Vocabulário de "vibe da noite": o mesmo conjunto aceito pelo backend (VibeTags.ALLOWED). */
export const VIBES = [
  { tag: "animado", label: "Animado" },
  { tag: "lotado", label: "Lotado" },
  { tag: "tranquilo", label: "Tranquilo" },
  { tag: "vazio", label: "Vazio" },
  { tag: "musica_alta", label: "Música alta" },
  { tag: "musica_ao_vivo", label: "Música ao vivo" },
  { tag: "dj", label: "DJ" },
  { tag: "intimista", label: "Intimista" },
  { tag: "familiar", label: "Familiar" },
  { tag: "fila", label: "Fila" },
  { tag: "promocao", label: "Promoção" },
] as const;

export const MAX_VIBES = 3;
export const MAX_CAPTION = 280;

const BY_TAG = new Map<string, (typeof VIBES)[number]>(VIBES.map((v) => [v.tag, v]));

export const vibeLabel = (tag: string) => BY_TAG.get(tag)?.label ?? tag;
