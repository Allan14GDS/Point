import { useEffect, useRef, useState } from "react";
import { motion } from "framer-motion";
import { Check } from "lucide-react";
import { cityLabel, parseCity, sameCity, SUGGESTED_CITIES, type City } from "./city";

/** Popover de cidades: sugeridas ou texto livre. Fecha com Esc, clique fora ou ao escolher. */
export function CityPicker({
  value,
  onSelect,
  onClose,
}: {
  value: City;
  onSelect: (city: City) => void;
  /** `restoreFocus`: falso quando o usuário clicou em outro lugar. */
  onClose: (restoreFocus: boolean) => void;
}) {
  const [text, setText] = useState("");
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    ref.current?.focus({ preventScroll: true }); // no contêiner, para o teclado do celular não abrir sozinho
    const onKey = (e: KeyboardEvent) => e.key === "Escape" && onClose(true);
    const onPointer = (e: PointerEvent) => {
      const target = e.target as Element;
      if (!ref.current?.contains(target) && !target.closest("[data-city-trigger]")) onClose(false);
    };
    document.addEventListener("keydown", onKey);
    document.addEventListener("pointerdown", onPointer);
    return () => {
      document.removeEventListener("keydown", onKey);
      document.removeEventListener("pointerdown", onPointer);
    };
  }, [onClose]);

  return (
    <motion.div
      ref={ref}
      role="dialog"
      aria-label="Escolher cidade"
      tabIndex={-1}
      initial={{ opacity: 0, y: -6, scale: 0.98 }}
      animate={{ opacity: 1, y: 0, scale: 1 }}
      exit={{ opacity: 0, y: -6, scale: 0.98 }}
      transition={{ type: "spring", stiffness: 500, damping: 34 }}
      className="absolute top-full left-0 z-20 mt-2 w-full max-w-80 origin-top-left rounded-3xl border border-glass-line bg-glass/95 p-2 backdrop-blur-md light:bg-glass shadow-lift outline-none"
    >
      <form
        onSubmit={(e) => {
          e.preventDefault();
          const city = parseCity(text);
          if (city) onSelect(city);
        }}
      >
        <label htmlFor="city-input" className="sr-only">
          Outra cidade
        </label>
        <input
          id="city-input"
          value={text}
          onChange={(e) => setText(e.target.value)}
          maxLength={60}
          autoComplete="off"
          enterKeyHint="go"
          placeholder="Digite uma cidade e tecle Enter"
          className="h-11 w-full rounded-2xl bg-track px-4 text-base text-ink placeholder:text-sm placeholder:text-muted focus:ring-2 focus:ring-brand/50 light:focus:ring-night/20"
        />
      </form>
      <ul className="mt-1">
        {SUGGESTED_CITIES.map((city) => {
          const active = sameCity(city, value);
          return (
            <li key={cityLabel(city)}>
              <button
                type="button"
                aria-pressed={active}
                onClick={() => onSelect(city)}
                className="flex min-h-11 w-full items-center justify-between rounded-2xl px-4 text-sm font-semibold text-ink transition hover:bg-track active:scale-[0.97]"
              >
                {cityLabel(city)}
                {active && <Check size={16} strokeWidth={2.2} aria-hidden />}
              </button>
            </li>
          );
        })}
      </ul>
    </motion.div>
  );
}
