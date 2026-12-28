import { useId, type ReactNode, type SelectHTMLAttributes, type TextareaHTMLAttributes } from "react";
import { AnimatePresence, motion } from "framer-motion";
import { CircleAlert, CircleCheck } from "lucide-react";

const control =
  "w-full rounded-2xl border bg-card px-4 text-base text-ink shadow-none ring-0 outline-none transition focus:ring-3 focus:outline-none focus-visible:outline-none disabled:opacity-50";
const ring = (error?: string) => (error ? "border-danger/70 focus:border-danger focus:ring-danger/20" : "border-line focus:border-brand focus:ring-brand/20");

function Wrapper({ id, label, error, hint, children }: { id: string; label: string; error?: string; hint?: string; children: ReactNode }) {
  return (
    <div>
      <label htmlFor={id} className="mb-1.5 block text-sm font-semibold text-ink">
        {label}
      </label>
      {children}
      {hint && !error && <p className="mt-1 text-xs text-muted">{hint}</p>}
      {error && (
        <p id={`${id}-error`} className="mt-1.5 text-sm text-danger">
          {error}
        </p>
      )}
    </div>
  );
}

export function SelectField({
  label, error, hint, children, className = "", ...props
}: SelectHTMLAttributes<HTMLSelectElement> & { label: string; error?: string; hint?: string }) {
  const id = useId();
  return (
    <Wrapper id={id} label={label} error={error} hint={hint}>
      <select id={id} aria-invalid={error ? true : undefined} aria-describedby={error ? `${id}-error` : undefined}
        className={`${control} ${ring(error)} min-h-12 ${className}`} {...props}>
        {children}
      </select>
    </Wrapper>
  );
}

export function TextAreaField({
  label, error, hint, className = "", ...props
}: TextareaHTMLAttributes<HTMLTextAreaElement> & { label: string; error?: string; hint?: string }) {
  const id = useId();
  return (
    <Wrapper id={id} label={label} error={error} hint={hint}>
      <textarea id={id} aria-invalid={error ? true : undefined} aria-describedby={error ? `${id}-error` : undefined}
        className={`${control} ${ring(error)} py-3 ${className}`} {...props} />
    </Wrapper>
  );
}

export type SaveState = { kind: "idle" } | { kind: "saving" } | { kind: "saved"; message: string } | { kind: "error"; message: string };

/** Feedback de salvamento: "Salvando…", "Salvo" (some na próxima edição) ou o erro, com transição suave. */
export function SaveFeedback({ state }: { state: SaveState }) {
  return (
    <AnimatePresence initial={false} mode="wait">
      {state.kind === "saving" && (
        <motion.p key="saving" role="status" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} className="text-sm text-muted">
          Salvando…
        </motion.p>
      )}
      {state.kind === "saved" && (
        <motion.p
          key="saved"
          role="status"
          initial={{ opacity: 0, y: -4 }}
          animate={{ opacity: 1, y: 0 }}
          exit={{ opacity: 0 }}
          className="flex items-start gap-2 rounded-2xl bg-emerald-50 px-4 py-2.5 text-sm font-semibold text-ok"
        >
          <CircleCheck size={18} strokeWidth={1.8} aria-hidden className="mt-px shrink-0" />
          {state.message}
        </motion.p>
      )}
      {state.kind === "error" && (
        <motion.p
          key="error"
          role="alert"
          initial={{ opacity: 0, y: -4 }}
          animate={{ opacity: 1, y: 0 }}
          exit={{ opacity: 0 }}
          className="flex items-start gap-2 rounded-2xl bg-danger-bg px-4 py-2.5 text-sm font-medium text-danger"
        >
          <CircleAlert size={18} strokeWidth={1.8} aria-hidden className="mt-px shrink-0" />
          {state.message}
        </motion.p>
      )}
    </AnimatePresence>
  );
}

/** Cartão de seção do painel: título curto + conteúdo. */
export function Section({ title, hint, children }: { title: string; hint?: string; children: ReactNode }) {
  return (
    <section className="space-y-4 rounded-2xl border border-line bg-card p-5 shadow-soft">
      <div>
        <h2 className="text-base font-bold tracking-tight text-ink">{title}</h2>
        {hint && <p className="mt-0.5 text-xs text-muted">{hint}</p>}
      </div>
      {children}
    </section>
  );
}

export function PrimaryButton({ saving, children, ...props }: React.ButtonHTMLAttributes<HTMLButtonElement> & { saving?: boolean }) {
  return (
    <button
      {...props}
      disabled={props.disabled || saving}
      aria-busy={saving || undefined}
      className="min-h-12 w-full rounded-full bg-brand px-5 text-base font-bold text-white shadow-soft transition-colors hover:bg-brand-hover disabled:cursor-not-allowed disabled:opacity-60"
    >
      {saving ? "Salvando…" : children}
    </button>
  );
}
