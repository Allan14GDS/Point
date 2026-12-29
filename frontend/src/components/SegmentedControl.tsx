import { useId } from "react";
import { motion } from "framer-motion";

/** Segmented control estilo iOS: trilho escuro e pílula elevada que desliza entre as opções. */
export function SegmentedControl<T extends string>({
  label,
  options,
  value,
  onChange,
  block = false,
  fitMobile = false,
  glass = false,
}: {
  label: string;
  options: readonly { id: T; label: string }[];
  value: T;
  onChange: (id: T) => void;
  /** Ocupa toda a largura, com opções de tamanho igual. */
  block?: boolean;
  /** Largura total no mobile (opções iguais, texto compacto, sem corte) e compacto a partir de `sm`. */
  fitMobile?: boolean;
  /** Trilho translúcido com borda, para ficar sobre imagem. */
  glass?: boolean;
}) {
  const layoutId = useId();
  return (
    <div role="radiogroup" aria-label={label} className={`rounded-full p-1 ${glass ? "border border-glass-line bg-glass/85 shadow-glass backdrop-blur-md transition-colors hover:border-glass-line-hover light:bg-glass/90 light:hover:border-glass-line max-md:p-0.5" : "bg-track"} ${
        fitMobile ? "grid w-full auto-cols-fr grid-flow-col sm:inline-flex sm:w-auto" : block ? "grid auto-cols-fr grid-flow-col" : "inline-flex max-w-full"
      }`}>
      {options.map((o) => {
        const on = o.id === value;
        return (
          <button
            key={o.id}
            type="button"
            role="radio"
            aria-checked={on}
            onClick={() => onChange(o.id)}
            className={`relative min-h-10 rounded-full md:min-h-9 px-2 text-xs font-semibold whitespace-nowrap sm:px-3.5 sm:text-sm transition active:scale-[0.97] ${glass ? "max-md:min-h-11" : ""} ${
              on ? "text-ink" : "text-muted hover:text-ink"
            }`}
          >
            {on && (
              <motion.span
                layoutId={`vibe-pill-${layoutId}`}
                aria-hidden
                className={`absolute inset-0 rounded-full ${glass ? "border border-white/10 bg-pill-glass light:border-black/[0.06]" : "border border-white/10 bg-pill light:border-transparent light:shadow-[0_1px_4px_rgba(28,25,23,0.12)]"}`}
                transition={{ type: "spring", stiffness: 500, damping: 36 }}
              />
            )}
            <span className="relative">{o.label}</span>
          </button>
        );
      })}
    </div>
  );
}
