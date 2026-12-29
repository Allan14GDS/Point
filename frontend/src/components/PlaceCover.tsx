import { useState, type ReactNode } from "react";
import { useReducedMotion } from "framer-motion";
import { statusLabel } from "@/features/chat/ChatStatusBadge";
import { formatTime } from "@/lib/format";
import { CATEGORY_LABEL, type EstablishmentCategory, type OperatingStatus } from "@/features/establishments/types";

type Pattern = "night" | "terracotta" | "sand";

interface Theme {
  /** Camadas radiais sobrepostas (mesh gradient) + base linear. */
  mesh: string;
  accent: string;
  soft: string;
  pattern: Pattern;
}

const mesh = (a: string, b: string, c: string, base1: string, base2: string) =>
  [
    `radial-gradient(60% 80% at 85% 8%, ${a}, transparent 62%)`,
    `radial-gradient(75% 90% at 8% 100%, ${b}, transparent 66%)`,
    `radial-gradient(45% 60% at 52% 42%, ${c}, transparent 70%)`,
    `linear-gradient(150deg, ${base1}, ${base2})`,
  ].join(", ");

const NIGHT = { accent: "#FF9A52", soft: "#A5A0F0", pattern: "night" as const };
const TERRA = { accent: "#7C2D12", soft: "#FFE3CF", pattern: "terracotta" as const };
const SAND = { accent: "#4D5A2E", soft: "#FFFFFF", pattern: "sand" as const };

const THEME: Record<EstablishmentCategory, Theme> = {
  NIGHTCLUB: { ...NIGHT, mesh: mesh("#FF9A5299", "#7B61E0cc", "#4A3AA8", "#1B1747", "#2B2370") },
  LIVE_MUSIC: { ...NIGHT, mesh: mesh("#F9631699", "#9B4FD0cc", "#5B3FA8", "#241A57", "#4A2A7A") },
  BAR: { ...TERRA, mesh: mesh("#FFD3A8cc", "#B8501Fcc", "#F9631688", "#F4B58C", "#E2703A") },
  PUB: { ...TERRA, mesh: mesh("#FFC38Acc", "#8C3A14cc", "#E2703A88", "#E9A26D", "#B8501F") },
  RESTAURANT: { ...SAND, mesh: mesh("#FFF8E6cc", "#8E9A5Bcc", "#D8CFA9", "#EFE5CC", "#B4B58A") },
  LOUNGE: { ...SAND, mesh: mesh("#FFF1DCcc", "#7F8C5Fcc", "#CDBF9C", "#EADFCB", "#A3A582") },
  BEACH_CLUB: { accent: "#C2410C", soft: "#FFFFFF", pattern: "sand", mesh: mesh("#FFF3CCcc", "#F5A55Ccc", "#FFD28A", "#FFE7B8", "#F5A55C") },
  OTHER: { accent: "#F96316", soft: "#FFFFFF", pattern: "terracotta", mesh: mesh("#FFF1E6cc", "#F1B98Acc", "#FFD3B0", "#FFF1E6", "#F1D3B8") },
};

const unsplash = (id: string) => `https://images.unsplash.com/photo-${id}?auto=format&fit=crop&w=900&q=80`;

/** Fotos editoriais por slug (os points de Guarapari) e, na falta, por categoria (locais novos do painel). */
const PHOTO_BY_SLUG: Record<string, string> = {
  "bar-da-praia": unsplash("1543007630-9710e4a00a20"), // bar com luzes quentes
  "bacutia-beach-club": unsplash("1507525428034-b723cf961d3e"), // litoral ao pôr do sol
  "castanheiras-pub": unsplash("1514933651103-005eec06c04b"), // pub aconchegante, madeira e chopp
  "bistro-da-orla": unsplash("1414235077428-338989a2e8c0"), // jantar intimista
  "mirante-lounge": unsplash("1572116469696-31de0f17cc34"), // lounge elegante em tons âmbar
  "praca-cultura-da-orla": unsplash("1470229722913-7c0e2dbbafd3"), // palco, música e luzes
};

const PHOTO_BY_CATEGORY: Partial<Record<EstablishmentCategory, string>> = {
  BAR: unsplash("1470337458703-46ad1756a187"),
  PUB: unsplash("1514933651103-005eec06c04b"),
  NIGHTCLUB: unsplash("1514525253161-7a46d19cd819"),
  LOUNGE: unsplash("1566417713940-fe7c737a9ef2"),
  RESTAURANT: unsplash("1414235077428-338989a2e8c0"),
  LIVE_MUSIC: unsplash("1533174072545-7a4b6ad7a6c3"),
  BEACH_CLUB: unsplash("1507525428034-b723cf961d3e"),
};

export const photoFor = (category: EstablishmentCategory, slug?: string): string | undefined =>
  (slug ? PHOTO_BY_SLUG[slug] : undefined) ?? PHOTO_BY_CATEGORY[category];

/** Textura de grão (ruído fractal) em SVG, aplicada com opacidade baixa. */
export const GRAIN = `url("data:image/svg+xml,${encodeURIComponent(
  "<svg xmlns='http://www.w3.org/2000/svg' width='160' height='160'><filter id='n'><feTurbulence type='fractalNoise' baseFrequency='.8' numOctaves='2' stitchTiles='stitch'/></filter><rect width='100%' height='100%' filter='url(#n)'/></svg>",
)}")`;

function Shapes({ t }: { t: Theme }) {
  if (t.pattern === "night") {
    return (
      <>
        <circle cx="320" cy="50" r="80" fill={t.soft} opacity="0.12" />
        <circle cx="320" cy="50" r="38" fill={t.accent} opacity="0.9" />
        <circle cx="60" cy="170" r="60" fill={t.soft} opacity="0.1" />
        {[[90, 40], [180, 24], [240, 80], [30, 90], [150, 120]].map(([x, y], i) => (
          <circle key={i} cx={x} cy={y} r={i % 2 ? 2 : 3} fill="#fff" opacity="0.7" />
        ))}
        <path d="M0 160 L70 120 L130 150 L210 100 L300 150 L400 110 V200 H0Z" fill="#000" opacity="0.18" />
      </>
    );
  }
  if (t.pattern === "terracotta") {
    return (
      <>
        <path d="M-20 200 A120 120 0 0 1 220 200Z" fill={t.soft} opacity="0.35" />
        <path d="M60 200 A80 80 0 0 1 220 200Z" fill={t.accent} opacity="0.35" />
        <path d="M200 200 A100 100 0 0 1 400 200Z" fill={t.soft} opacity="0.3" />
        <circle cx="340" cy="45" r="30" fill={t.soft} opacity="0.55" />
        <rect x="30" y="24" width="60" height="8" rx="4" fill={t.soft} opacity="0.5" />
        <rect x="30" y="40" width="36" height="8" rx="4" fill={t.soft} opacity="0.35" />
      </>
    );
  }
  return (
    <>
      <rect x="250" y="-20" width="140" height="140" rx="40" fill={t.soft} opacity="0.45" transform="rotate(14 320 50)" />
      <rect x="-30" y="110" width="150" height="120" rx="40" fill={t.accent} opacity="0.16" transform="rotate(-10 40 170)" />
      <path d="M300 200c0-60 40-90 100-90v90Z" fill={t.accent} opacity="0.2" />
      <circle cx="150" cy="40" r="14" fill={t.soft} opacity="0.6" />
    </>
  );
}

/**
 * Capa atmosférica (sem foto): mesh gradient em camadas, formas geométricas, grão e vinheta inferior.
 * O zoom suave no hover acontece quando o ancestral tem a classe `group`.
 * Os overlays (status, destaque) entram como `children`, posicionados pelo chamador.
 */
export function PlaceCover({
  category,
  slug,
  className = "",
  showLabel = true,
  vignette = true,
  children,
}: {
  category: EstablishmentCategory;
  /** Seleciona a foto do local; sem slug (ou sem foto), usa a da categoria. */
  slug?: string;
  className?: string;
  /** Rótulo da categoria na base esquerda (sobre a vinheta). */
  showLabel?: boolean;
  /** Escurecimento na base, para texto sobre a foto. */
  vignette?: boolean;
  children?: ReactNode;
}) {
  const t = THEME[category];
  const photo = photoFor(category, slug);
  // Foto só aparece depois de carregar; se falhar (offline/404), fica o gradiente da categoria.
  const [loadedSrc, setLoadedSrc] = useState<string | null>(null);
  const [failedSrc, setFailedSrc] = useState<string | null>(null);
  const showPhoto = photo !== undefined && failedSrc !== photo;
  return (
    <div className={`relative isolate overflow-hidden ${className}`}>
      <div
        aria-hidden
        className="absolute inset-0 -z-10 transition-transform duration-500 ease-out group-hover:scale-[1.035] motion-reduce:transition-none motion-reduce:group-hover:scale-100"
        style={{ backgroundImage: t.mesh }}
      >
        <svg focusable="false" viewBox="0 0 400 200" preserveAspectRatio="xMidYMid slice" className="absolute inset-0 size-full opacity-80">
          <Shapes t={t} />
        </svg>
        <div className="absolute inset-0 opacity-[0.06] mix-blend-multiply" style={{ backgroundImage: GRAIN }} />
        {showPhoto && (
          <img
            src={photo}
            alt=""
            loading="lazy"
            decoding="async"
            referrerPolicy="no-referrer"
            onLoad={() => setLoadedSrc(photo)}
            onError={() => setFailedSrc(photo)}
            className={`absolute inset-0 size-full object-cover transition-opacity duration-700 ease-out ${
              loadedSrc === photo ? "opacity-100" : "opacity-0"
            }`}
          />
        )}
      </div>
      {vignette && (
        <div aria-hidden className="absolute inset-0 -z-10 bg-gradient-to-t from-stone-950/75 via-stone-950/15 to-transparent" />
      )}
      {showLabel && (
        <span className="absolute bottom-3 left-4 text-xs font-semibold tracking-wide text-white/90 drop-shadow-sm">
          {CATEGORY_LABEL[category]}
        </span>
      )}
      {children}
    </div>
  );
}

/** Pílula de status ao vivo em vidro escuro, legível inclusive sobre capas claras. Horários no fuso do local. */
export function CoverStatusPill({
  status,
  timeZone,
  className = "",
  compact = false,
}: {
  status: OperatingStatus;
  timeZone: string;
  className?: string;
  /** Versão enxuta e estática dos cards: "Até 06h", "Aberto" ou "Fechado". */
  compact?: boolean;
}) {
  const reduceMotion = useReducedMotion();
  const short = !status.open
    ? "Fechado"
    : status.closesAt
      ? `Até ${formatTime(status.closesAt, timeZone).replace(":00", "h").replace(":", "h")}`
      : "Aberto";
  return (
    <span
      className={`inline-flex max-w-[70%] items-center gap-1.5 rounded-full border border-white/15 bg-black/60 light:bg-black/45 px-2.5 py-1 text-xs font-semibold text-white tabular-nums backdrop-blur-md ${className}`}
    >
      <span className="relative flex size-2 shrink-0" aria-hidden>
        {status.open && !compact && !reduceMotion && <span className="absolute inline-flex size-full animate-ping rounded-full bg-emerald-400/80" />}
        <span className={`relative inline-flex size-2 rounded-full ${status.open ? "bg-emerald-400" : "bg-white/60"}`} />
      </span>
      <span className="truncate">{compact ? short : statusLabel(status, timeZone)}</span>
    </span>
  );
}
