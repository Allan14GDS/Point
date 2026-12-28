import { Armchair, Disc3, Hourglass, Heart, House, Leaf, Music, PartyPopper, Sparkles, Tag, Users, Volume2, type LucideIcon } from "lucide-react";

/** Ícone Lucide por vibe (as tags são o vocabulário fechado de vibes.ts). */
const ICONS: Record<string, LucideIcon> = {
  animado: PartyPopper,
  lotado: Users,
  tranquilo: Leaf,
  vazio: Armchair,
  musica_alta: Volume2,
  musica_ao_vivo: Music,
  dj: Disc3,
  intimista: Heart,
  familiar: House,
  fila: Hourglass,
  promocao: Tag,
};

export const vibeIcon = (tag: string): LucideIcon => ICONS[tag] ?? Sparkles;
