import { useId, type InputHTMLAttributes, type ReactNode } from "react";
import { AnimatePresence, motion } from "framer-motion";

interface TextFieldProps extends InputHTMLAttributes<HTMLInputElement> {
  label: string;
  error?: string;
  /** Conteúdo à direita do input (ex.: botão mostrar senha). */
  trailing?: ReactNode;
}

export function TextField({ label, error, trailing, className = "", ...input }: TextFieldProps) {
  const id = useId();
  const errorId = `${id}-error`;

  return (
    <div className={className}>
      <label htmlFor={id} className="mb-1.5 block text-sm font-semibold text-ink">
        {label}
      </label>
      <div
        className={`flex items-center rounded-2xl border bg-card transition focus-within:ring-3 ${
          error
            ? "border-danger/70 focus-within:border-danger focus-within:ring-danger/20"
            : "border-line focus-within:border-brand focus-within:ring-brand/20"
        }`}
      >
        <input
          id={id}
          aria-invalid={error ? true : undefined}
          aria-describedby={error ? errorId : undefined}
          // text-base (16px) evita o zoom automático do iOS ao focar.
          className="min-h-12 w-full min-w-0 appearance-none rounded-2xl border-0 bg-transparent px-4 text-base text-ink tabular-nums shadow-none ring-0 outline-none placeholder:text-muted/60 focus:outline-none focus:ring-0 focus-visible:outline-none disabled:opacity-50"
          {...input}
        />
        {trailing}
      </div>
      <AnimatePresence initial={false}>
        {error && (
          <motion.p
            id={errorId}
            initial={{ opacity: 0, height: 0 }}
            animate={{ opacity: 1, height: "auto" }}
            exit={{ opacity: 0, height: 0 }}
            className="mt-1.5 text-sm text-danger"
          >
            {error}
          </motion.p>
        )}
      </AnimatePresence>
    </div>
  );
}
