import { motion, useReducedMotion } from "framer-motion";

/** Toggle tátil "Abertos agora": caixinha branca com dot verde pulsante e mini switch animado. */
export function OpenNowToggle({ checked, onChange }: { checked: boolean; onChange: (next: boolean) => void }) {
  const reduceMotion = useReducedMotion();
  return (
    <motion.button
      type="button"
      role="switch"
      aria-checked={checked}
      onClick={() => onChange(!checked)}
      whileTap={{ scale: 0.97 }}
      className={`inline-flex min-h-11 items-center gap-2.5 rounded-full border bg-white py-1.5 pr-2 pl-3.5 text-sm font-semibold text-ink shadow-soft transition-colors duration-300 md:min-h-10 ${
        checked ? "border-brand/50" : "border-line hover:border-brand/40"
      }`}
    >
      <span aria-hidden className="relative flex size-2.5">
        {!reduceMotion && <span className="absolute inline-flex size-full animate-ping rounded-full bg-emerald-400/70" />}
        <span className="relative inline-flex size-2.5 rounded-full bg-emerald-500" />
      </span>
      Abertos agora
      <span aria-hidden className={`relative h-6 w-10 rounded-full transition-colors duration-300 ${checked ? "bg-brand" : "bg-[#E4D9CC]"}`}>
        <motion.span
          className="absolute top-0.5 left-0.5 size-5 rounded-full bg-white shadow-[0_1px_3px_rgba(28,25,23,0.25)]"
          animate={{ x: checked ? 16 : 0 }}
          transition={{ type: "spring", stiffness: 500, damping: 32 }}
        />
      </span>
    </motion.button>
  );
}
