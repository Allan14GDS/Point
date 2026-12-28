import { Beer, Disc3, MapPin, Martini, Music, Sofa, Sun, UtensilsCrossed, type LucideIcon } from "lucide-react";
import type { EstablishmentCategory } from "./types";

/** Ícone Lucide por categoria (chips de filtro). */
export const CATEGORY_ICON: Record<EstablishmentCategory, LucideIcon> = {
  BAR: Martini,
  PUB: Beer,
  NIGHTCLUB: Disc3,
  LOUNGE: Sofa,
  RESTAURANT: UtensilsCrossed,
  LIVE_MUSIC: Music,
  BEACH_CLUB: Sun,
  OTHER: MapPin,
};
