import { AnimatePresence, motion } from "framer-motion";
import { Moon, Sun } from "lucide-react";
import { useTheme } from "@/lib/theme";

/** Alternador Sol/Lua: o ícone mostra o tema para o qual o toque leva. */
export function ThemeToggle() {
  const { theme, toggleTheme } = useTheme();
  const Icon = theme === "dark" ? Sun : Moon;
  const label = theme === "dark" ? "Ativar modo claro" : "Ativar modo escuro";
  return (
    <button
      type="button"
      onClick={toggleTheme}
      aria-label={label}
      title={label}
      className="grid size-10 shrink-0 place-items-center overflow-hidden rounded-full border border-glass-line bg-glass/80 text-ink shadow-glass backdrop-blur-md transition hover:border-glass-line-hover active:scale-95"
    >
      <AnimatePresence mode="popLayout" initial={false}>
        <motion.span
          key={theme}
          className="flex"
          initial={{ opacity: 0, rotate: -90, scale: 0.6 }}
          animate={{ opacity: 1, rotate: 0, scale: 1 }}
          exit={{ opacity: 0, rotate: 90, scale: 0.6 }}
          transition={{ duration: 0.22, ease: "easeOut" }}
        >
          <Icon size={18} strokeWidth={1.8} aria-hidden />
        </motion.span>
      </AnimatePresence>
    </button>
  );
}
