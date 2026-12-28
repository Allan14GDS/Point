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
 * Faixa de categorias estilo Airbnb: ícone acima, rótulo curto abaixo, barra laranja animada no ativo.
 * Sangra de ponta a ponta no mobile, sem scrollbar.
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
    <div role="group" aria-label="Categorias" className="category-strip -mx-4 flex gap-1 overflow-x-auto border-b border-hair px-4 md:mx-0 md:px-0">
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
            className={`group/cat relative flex min-w-[72px] shrink-0 flex-col items-center gap-1 px-3 pt-1.5 pb-2 text-xs font-semibold whitespace-nowrap transition-colors duration-300 ${
              active ? "text-ink" : "text-muted/70 hover:text-ink"
            }`}
          >
            <Icon size={20} strokeWidth={active ? 2 : 1.6} aria-hidden className={active ? "text-brand" : ""} />
            <span>{SHORT[c] ?? CATEGORY_LABEL[c]}</span>
            {active && (
              <motion.span
                layoutId="category-underline"
                aria-hidden
                className="absolute inset-x-3 -bottom-px h-[3px] rounded-full bg-brand"
                transition={{ type: "spring", stiffness: 500, damping: 36 }}
              />
            )}
          </motion.button>
        );
      })}
    </div>
  );
}
