import { Music, Sparkles, Tag, type LucideIcon } from "lucide-react";
import type { EventType } from "./api";

/** Ícone Lucide por tipo de evento/promo. */
export const EVENT_ICON: Record<EventType, LucideIcon> = { EVENT: Sparkles, LINEUP: Music, PROMO: Tag };
