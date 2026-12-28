import type { ReactNode } from "react";
import { motion } from "framer-motion";
import type { LucideIcon } from "lucide-react";

/** Chip/pílula alternável (filtros, vibes) com ícone opcional e feedback tátil. */
export function Chip({
  active,
  onClick,
  disabled,
  icon: Icon,
  children,
  className = "",
}: {
  active: boolean;
  onClick: () => void;
  disabled?: boolean;
  icon?: LucideIcon;
  children: ReactNode;
  className?: string;
}) {
  return (
    <motion.button
      type="button"
      aria-pressed={active}
      disabled={disabled}
      onClick={onClick}
      whileTap={disabled ? undefined : { scale: 0.94 }}
      transition={{ type: "spring", stiffness: 500, damping: 30 }}
      className={`inline-flex min-h-11 shrink-0 md:min-h-10 items-center gap-1.5 rounded-full border px-4 text-sm font-semibold transition-colors disabled:cursor-not-allowed disabled:opacity-40 ${
        active
          ? "border-brand bg-brand text-white shadow-soft"
          : "border-line bg-peach text-ink hover:border-brand/40 hover:bg-peach-strong"
      } ${className}`}
    >
      {Icon && <Icon size={14} strokeWidth={1.8} aria-hidden />}
      {children}
    </motion.button>
  );
}
