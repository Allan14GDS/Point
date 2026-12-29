import { useEffect, useRef, useState, type FormEvent, type KeyboardEvent } from "react";
import { AnimatePresence, motion } from "framer-motion";
import { SendHorizontal } from "lucide-react";
import { MAX_MESSAGE_LENGTH } from "./types";

interface ChatComposerProps {
  disabled: boolean;
  /** Chat encerrado: o campo só aparece (para leitura) se houver rascunho não enviado. */
  closed: boolean;
  /** Retorna true quando a mensagem foi aceita (o rascunho é limpo). */
  onSend: (content: string) => Promise<boolean>;
  error: string | null;
  onClearError: () => void;
}

const COUNTER_FROM = MAX_MESSAGE_LENGTH - 200;

export function ChatComposer({ disabled, closed, onSend, error, onClearError }: ChatComposerProps) {
  const [draft, setDraft] = useState("");
  const [sending, setSending] = useState(false);
  const textareaRef = useRef<HTMLTextAreaElement>(null);
  const content = draft.trim();
  const canSend = !disabled && !sending && content.length > 0 && draft.length <= MAX_MESSAGE_LENGTH;

  // Cresce com o texto até ~5 linhas.
  useEffect(() => {
    const el = textareaRef.current;
    if (!el) return;
    el.style.height = "auto";
    el.style.height = `${Math.min(el.scrollHeight, 132)}px`;
  }, [draft, closed]);

  async function submit(e?: FormEvent) {
    e?.preventDefault();
    if (!canSend) return;
    setSending(true);
    const ok = await onSend(content);
    setSending(false);
    if (ok) {
      setDraft("");
      textareaRef.current?.focus();
    }
  }

  function onKeyDown(e: KeyboardEvent<HTMLTextAreaElement>) {
    // Enter envia; Shift+Enter quebra linha. Ignora durante composição (acentos/IME).
    if (e.key === "Enter" && !e.shiftKey && !e.nativeEvent.isComposing) {
      e.preventDefault();
      void submit();
    }
  }

  // Continua montado sem aparecer: o rascunho volta se o chat reabrir.
  if (closed && !draft) return null;

  return (
    <form onSubmit={submit} className="border-t border-line bg-card/85 px-4 pt-3 pb-4 backdrop-blur-xl">
      <AnimatePresence initial={false}>
        {error && (
          <motion.p
            role="alert"
            initial={{ opacity: 0, height: 0 }}
            animate={{ opacity: 1, height: "auto" }}
            exit={{ opacity: 0, height: 0 }}
            className="mb-2 text-sm text-danger"
          >
            {error}
          </motion.p>
        )}
      </AnimatePresence>
      <div className="flex items-end gap-2 rounded-[28px] bg-raised p-1.5 pl-4 border border-line shadow-lift transition focus-within:border-brand focus-within:ring-3 focus-within:ring-brand/20">
        <label htmlFor="chat-input" className="sr-only">
          Mensagem
        </label>
        <textarea
          id="chat-input"
          ref={textareaRef}
          rows={1}
          value={draft}
          onChange={(e) => {
            setDraft(e.target.value);
            if (error) onClearError();
          }}
          onKeyDown={onKeyDown}
          disabled={disabled && !closed}
          // Travado no envio (o sucesso limpa o campo) e com o chat encerrado; readOnly mantém o foco e permite copiar.
          readOnly={sending || closed}
          maxLength={MAX_MESSAGE_LENGTH}
          enterKeyHint="send"
          placeholder={disabled ? "Chat encerrado" : "Como está o clima aí?"}
          aria-describedby={error ? undefined : "chat-counter"}
          className="max-h-33 min-h-10 flex-1 resize-none border-0 bg-transparent py-2 text-base text-ink shadow-none ring-0 outline-none placeholder:text-muted focus:outline-none focus:ring-0 focus-visible:outline-none disabled:cursor-not-allowed disabled:opacity-50"
        />
        <motion.button
          type="submit"
          disabled={!canSend}
          whileTap={canSend ? { scale: 0.88 } : undefined}
          aria-label={sending ? "Enviando mensagem" : "Enviar mensagem"}
          aria-busy={sending || undefined}
          className="grid size-10 shrink-0 place-items-center rounded-full bg-brand text-on-brand shadow-soft transition-colors hover:bg-brand-hover disabled:cursor-not-allowed disabled:opacity-40"
        >
          <SendHorizontal size={18} strokeWidth={1.8} aria-hidden />
        </motion.button>
      </div>
      {draft.length >= COUNTER_FROM && (
        <p id="chat-counter" className="mt-1 pr-3 text-right text-xs text-muted tabular-nums">
          {draft.length}/{MAX_MESSAGE_LENGTH}
        </p>
      )}
    </form>
  );
}
