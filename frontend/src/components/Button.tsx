import type { ReactNode } from "react";
import { motion, type HTMLMotionProps } from "framer-motion";

interface ButtonProps extends Omit<HTMLMotionProps<"button">, "children"> {
  loading?: boolean;
  children: ReactNode;
}

export function Button({ loading = false, disabled, children, className = "", ...props }: ButtonProps) {
  return (
    <motion.button
      whileTap={disabled || loading ? undefined : { scale: 0.97 }}
      disabled={disabled || loading}
      aria-busy={loading || undefined}
      className={`relative inline-flex min-h-12 w-full items-center justify-center rounded-full bg-brand px-5 text-base font-bold text-on-brand shadow-soft transition-colors hover:bg-brand-hover disabled:cursor-not-allowed disabled:opacity-60 ${className}`}
      {...props}
    >
      {loading && (
        <motion.span
          aria-hidden
          className="absolute left-5 size-4 rounded-full border-2 border-on-brand/30 border-t-on-brand"
          animate={{ rotate: 360 }}
          transition={{ duration: 0.8, repeat: Infinity, ease: "linear" }}
        />
      )}
      {children}
    </motion.button>
  );
}
