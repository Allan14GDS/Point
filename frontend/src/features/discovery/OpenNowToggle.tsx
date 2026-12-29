import { motion } from "framer-motion";

/** Toggle "Abertos agora": rótulo e mini switch animado, sem caixa. */
export function OpenNowToggle({ checked, onChange }: { checked: boolean; onChange: (next: boolean) => void }) {
  return (
    <motion.button
      type="button"
      role="switch"
      aria-checked={checked}
      onClick={() => onChange(!checked)}
      whileTap={{ scale: 0.97 }}
      className="inline-flex min-h-11 items-center gap-2 rounded-full pl-2 text-sm font-semibold text-ink transition active:scale-[0.97] md:min-h-10"
    >
      Abertos agora
      <span aria-hidden className={`relative h-6 w-10 rounded-full transition-colors duration-300 ${checked ? "bg-brand light:bg-night" : "bg-switch"}`}>
        <motion.span
          className="absolute top-0.5 left-0.5 size-5 rounded-full bg-white shadow-[0_1px_3px_rgba(28,25,23,0.25)]"
          animate={{ x: checked ? 16 : 0 }}
          transition={{ type: "spring", stiffness: 600, damping: 22 }}
        />
      </span>
    </motion.button>
  );
}
