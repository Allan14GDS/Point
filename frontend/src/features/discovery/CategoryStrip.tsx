import { motion } from "framer-motion";
import { CATEGORY_ICON } from "@/features/establishments/categoryIcons";
import { CATEGORY_LABEL, type EstablishmentCategory } from "@/features/establishments/types";

/** Rótulos curtos para caber sob o ícone (o rótulo completo vai no aria-label). */
const SHORT: Partial<Record<EstablishmentCategory, string>> = {
  RESTAURANT: "Restaurante",
  LIVE_MUSIC: "Ao vivo",
  BEACH_CLUB: "Beach club",
};

/**
 * Faixa de categorias estilo Airbnb: ícone acima, rótulo curto abaixo, barra animada no ativo.
 * No mobile (< md) quebra em duas linhas centralizadas (4 + 3), sem rolagem; a partir de `md`, linha única.
 */
export function CategoryStrip({
  categories,
  value,
  onChange,
}: {
  categories: EstablishmentCategory[];
  value: EstablishmentCategory | null;
  onChange: (next: EstablishmentCategory | null) => void;
}) {
  return (
    <div role="group" aria-label="Categorias" className="category-strip flex justify-center border-b border-line max-md:mx-auto max-md:max-w-sm max-md:flex-wrap md:gap-1 md:overflow-x-auto">
      {categories.map((c) => {
        const Icon = CATEGORY_ICON[c];
        const active = value === c;
        return (
          <motion.button
            key={c}
            type="button"
            aria-pressed={active}
            aria-label={CATEGORY_LABEL[c]}
            onClick={() => onChange(active ? null : c)}
            whileTap={{ scale: 0.94 }}
            className={`group/cat relative flex min-w-[72px] shrink-0 flex-col items-center gap-1 px-3 pt-1.5 pb-2 text-xs font-semibold whitespace-nowrap transition duration-300 active:scale-[0.97] max-md:w-1/4 max-md:min-w-0 max-md:gap-0.5 max-md:px-0 max-md:pt-1 max-md:pb-1.5 max-md:text-[11px] max-md:leading-4 ${
              active ? "text-night" : "text-muted hover:text-night light:text-neutral-800"
            }`}
          >
            <Icon size={20} strokeWidth={active ? 2 : 1.6} aria-hidden className="max-md:size-[18px]" />
            <span>{SHORT[c] ?? CATEGORY_LABEL[c]}</span>
            {active && (
              <motion.span
                layoutId="category-underline"
                aria-hidden
                className="absolute inset-x-3 -bottom-px h-[2px] rounded-full bg-brand shadow-[0_0_10px_rgba(255,106,0,0.7)] light:bg-night light:shadow-none"
                transition={{ type: "spring", stiffness: 500, damping: 36 }}
              />
            )}
          </motion.button>
        );
      })}
    </div>
  );
}
