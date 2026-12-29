import { useCallback, useSyncExternalStore, type RefObject } from "react";
import { AnimatePresence } from "framer-motion";
import { MapPin, Search, X } from "lucide-react";
import { CityPicker } from "./CityPicker";
import { cityLabel, type City } from "./city";

const NARROW = window.matchMedia("(max-width: 639px)");

/** Acompanha a largura da tela: o placeholder muda também ao redimensionar ou girar o aparelho. */
function subscribeNarrow(onChange: () => void) {
  NARROW.addEventListener("change", onChange);
  return () => NARROW.removeEventListener("change", onChange);
}

/** Pílula única estilo Airbnb: cidade ativa | busca. */
export function SearchPill({
  value,
  onChange,
  onSubmit,
  inputRef,
  maxLength,
  city,
  onCityChange,
  pickerOpen,
  onPickerOpenChange,
  cityButtonRef,
}: {
  value: string;
  onChange: (next: string) => void;
  onSubmit: () => void;
  inputRef: RefObject<HTMLInputElement | null>;
  maxLength: number;
  city: City;
  onCityChange: (next: City) => void;
  pickerOpen: boolean;
  onPickerOpenChange: (open: boolean) => void;
  cityButtonRef: RefObject<HTMLButtonElement | null>;
}) {
  const narrow = useSyncExternalStore(subscribeNarrow, () => NARROW.matches);

  const closePicker = useCallback(
    (restoreFocus: boolean) => {
      onPickerOpenChange(false);
      if (restoreFocus) cityButtonRef.current?.focus({ preventScroll: true });
    },
    [onPickerOpenChange, cityButtonRef],
  );

  return (
    <div className="relative">
      <div className="flex h-14 items-center rounded-full border border-glass-line bg-glass/90 pr-2 pl-1.5 shadow-search backdrop-blur-md transition hover:border-glass-line-hover focus-within:border-brand/60 focus-within:ring-4 focus-within:ring-brand/15 light:hover:border-glass-line light:focus-within:border-line light:focus-within:shadow-lift light:focus-within:ring-0 max-sm:h-[52px] sm:h-16">
        <button
          ref={cityButtonRef}
          type="button"
          data-city-trigger
          aria-haspopup="dialog"
          aria-expanded={pickerOpen}
          onClick={() => onPickerOpenChange(!pickerOpen)}
          className="flex h-11 max-w-[45%] shrink-0 items-center gap-1.5 rounded-full px-2.5 text-sm font-bold text-ink transition hover:bg-track active:scale-[0.97] max-[359px]:gap-1 max-[359px]:px-2 sm:h-12 sm:px-4"
        >
          <MapPin size={16} strokeWidth={2} aria-hidden className="shrink-0" />
          <span className="sr-only">Cidade: </span>
          <span className="truncate">
            {city.name}
            {city.state && <span className="max-sm:sr-only">, {city.state}</span>}
          </span>
        </button>
        <span aria-hidden className="mx-1 h-7 w-px shrink-0 bg-glass-line sm:mx-2" />

        <form
          role="search"
          onSubmit={(e) => {
            e.preventDefault();
            onSubmit();
            inputRef.current?.blur();
          }}
          className="flex min-w-0 flex-1 items-center"
        >
          <label htmlFor="home-search" className="sr-only">
            Buscar locais, restaurantes ou bairros em {cityLabel(city)}
          </label>
          <input
            ref={inputRef}
            id="home-search"
            type="search"
            value={value}
            maxLength={maxLength}
            onChange={(e) => onChange(e.target.value)}
            enterKeyHint="search"
            autoComplete="off"
            placeholder={narrow ? "Buscar locais" : "Buscar locais, restaurantes ou bairros"}
            className="h-11 min-w-0 flex-1 border-0 bg-transparent px-2 text-base text-ellipsis text-ink outline-none placeholder:text-muted max-sm:placeholder:text-[15px] max-[359px]:px-1 max-[359px]:placeholder:text-sm [&::-webkit-search-cancel-button]:hidden"
          />
          {value !== "" && (
            <button
              type="button"
              onClick={() => {
                onChange("");
                inputRef.current?.focus();
              }}
              aria-label="Limpar busca"
              className="mr-1 grid size-8 shrink-0 place-items-center rounded-full text-muted transition hover:bg-track hover:text-ink active:scale-[0.97]"
            >
              <X size={16} strokeWidth={1.8} aria-hidden />
            </button>
          )}
          <button
            type="submit"
            aria-label="Buscar"
            className="grid size-10 shrink-0 place-items-center rounded-full bg-gradient-to-br from-[#FF4D00] to-[#FF9500] text-on-brand transition hover:shadow-glow hover:brightness-110 light:bg-none light:bg-brand light:hover:bg-brand-hover light:hover:shadow-none light:hover:brightness-100 active:scale-[0.97]"
          >
            <Search size={18} strokeWidth={2.2} aria-hidden />
          </button>
        </form>
      </div>

      <AnimatePresence>
        {pickerOpen && (
          <CityPicker
            value={city}
            onClose={closePicker}
            onSelect={(next) => {
              onCityChange(next);
              closePicker(true);
            }}
          />
        )}
      </AnimatePresence>
    </div>
  );
}
