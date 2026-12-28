import { type RefObject } from "react";
import { motion } from "framer-motion";
import { ArrowRight, Search, X } from "lucide-react";

/** Search pill escultural estilo Airbnb: ícone, campo limpo, limpar e botão circular laranja. */
export function SearchPill({
  value,
  onChange,
  onSubmit,
  inputRef,
  maxLength,
}: {
  value: string;
  onChange: (next: string) => void;
  onSubmit: () => void;
  inputRef: RefObject<HTMLInputElement | null>;
  maxLength: number;
}) {
  const typing = value !== "";
  return (
    <form
      role="search"
      onSubmit={(e) => {
        e.preventDefault();
        onSubmit();
        inputRef.current?.blur();
      }}
      className="flex h-14 items-center rounded-full border border-[#EAE0D5] bg-white pr-2 pl-5 shadow-search transition-all duration-300 focus-within:border-[#F96316] focus-within:ring-4 focus-within:ring-[#F96316]/12"
    >
      <label htmlFor="home-search" className="sr-only">
        Buscar bares, restaurantes ou bairros
      </label>
      <Search size={19} strokeWidth={1.8} aria-hidden className="shrink-0 text-muted" />
      <input
        ref={inputRef}
        id="home-search"
        type="search"
        value={value}
        maxLength={maxLength}
        onChange={(e) => onChange(e.target.value)}
        enterKeyHint="search"
        autoComplete="off"
        placeholder="Buscar bares, restaurantes ou bairros..."
        className="h-full min-w-0 flex-1 border-0 bg-transparent px-3 text-base text-ink shadow-none ring-0 outline-none placeholder:text-muted/70 focus:outline-none focus:ring-0 focus-visible:outline-none [&::-webkit-search-cancel-button]:hidden"
      />
      {typing && (
        <button
          type="button"
          onClick={() => {
            onChange("");
            inputRef.current?.focus();
          }}
          aria-label="Limpar busca"
          className="mr-1.5 grid size-8 shrink-0 place-items-center rounded-full text-muted transition-colors hover:bg-peach hover:text-ink"
        >
          <X size={16} strokeWidth={1.8} aria-hidden />
        </button>
      )}
      <motion.button
        type="submit"
        whileTap={{ scale: 0.92 }}
        aria-label="Buscar"
        className="grid size-10 shrink-0 place-items-center rounded-full bg-[#F96316] text-white shadow-sm transition-colors hover:bg-[#E0520B]"
      >
        {typing ? <ArrowRight size={18} strokeWidth={2.2} aria-hidden /> : <Search size={18} strokeWidth={2.2} aria-hidden />}
      </motion.button>
    </form>
  );
}
