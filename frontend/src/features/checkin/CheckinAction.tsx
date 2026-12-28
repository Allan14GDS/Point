import { useState, type ReactNode } from "react";
import { Link } from "react-router";
import { AnimatePresence, motion } from "framer-motion";
import { ArrowRight, Check, MapPinCheck } from "lucide-react";
import { useAuth } from "@/features/auth/AuthContext";
import type { EstablishmentSummary } from "@/features/establishments/types";
import { ApiError, NETWORK_ERROR } from "@/lib/api";
import { checkinApi } from "./api";

type Patch = Pick<EstablishmentSummary, "checkinCount" | "checkedIn" | "checkedInAnonymously">;

interface Props {
  place: EstablishmentSummary;
  /** Atualiza o card com a contagem/estado novos (sem recarregar a lista). */
  onChange: (patch: Patch) => void;
  /** Conteúdo extra à esquerda da ação (ex.: atalho para o chat). */
  extra?: ReactNode;
}

const AVATAR_TONES = ["bg-[#F3B58A]", "bg-[#E8C9A8]", "bg-[#D9A47C]"];

/** Prova social estilo Partiful: até 3 bolinhas quentes empilhadas + contagem curta. */
function SocialProof({ count }: { count: number }) {
  if (count <= 0) return <p className="min-w-0 truncate text-xs font-medium text-muted/80">Sem check-ins</p>;
  return (
    <p className="flex min-w-0 items-center gap-2 text-sm font-semibold whitespace-nowrap text-ink tabular-nums" aria-live="polite">
      <span aria-hidden className="flex -space-x-1.5">
        {AVATAR_TONES.slice(0, Math.min(3, count)).map((tone, i) => (
          <span key={i} className={`size-6 rounded-full border-2 border-white ${tone}`} />
        ))}
      </span>
      {count} aqui
    </p>
  );
}

/**
 * Contagem de gente no point + ação de check-in. A noite operacional e a abertura vêm do backend
 * (fuso do local); aqui só se formata o horário do check-in no fuso IANA do estabelecimento.
 */
export function CheckinAction({ place, onChange, extra }: Props) {
  const { token, isAuthenticated, logout } = useAuth();
  const [choosing, setChoosing] = useState(false);
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const open = place.status.open;

  async function submit(anonymous: boolean) {
    if (!token) return;
    setSending(true);
    setError(null);
    try {
      const result = await checkinApi.create(place.id, { anonymous }, token);
      setChoosing(false);
      onChange({ checkinCount: result.count, checkedIn: true, checkedInAnonymously: result.anonymous });
    } catch (err) {
      const code = err instanceof ApiError ? err.code : undefined;
      if (code === "ALREADY_CHECKED_IN") {
        // Outra aba/aparelho já fez: só sincroniza o estado.
        setChoosing(false);
        onChange({ checkinCount: place.checkinCount, checkedIn: true, checkedInAnonymously: false });
      } else if (code === "ESTABLISHMENT_CLOSED") {
        setError("O local acabou de fechar. O check-in volta quando abrir.");
      } else if (code === "SUBSCRIPTION_INACTIVE") {
        setError("Este local não está disponível no momento.");
      } else if (err instanceof ApiError && err.status === 401) {
        logout();
        setError("Sua sessão expirou. Entre de novo para fazer check-in.");
      } else if (err instanceof ApiError && err.code === NETWORK_ERROR) {
        setError("Sem conexão. Tente de novo.");
      } else {
        setError("Não foi possível fazer o check-in agora.");
      }
    } finally {
      setSending(false);
    }
  }

  return (
    <div className="mt-auto border-t border-hair px-4 py-3">
      <div className="flex flex-nowrap items-center justify-between gap-2">
        <SocialProof count={place.checkinCount} />

        <div className="flex shrink-0 items-center gap-1.5">
          {open && extra}

          {!open ? (
            <Link
              to={`/estabelecimentos/${place.id}`}
              className="inline-flex min-h-11 items-center gap-1 rounded-full px-3 text-sm font-semibold whitespace-nowrap text-hot transition-colors hover:bg-peach md:min-h-9"
            >
              Ver local
              <ArrowRight size={14} strokeWidth={2} aria-hidden />
              <span className="sr-only"> {place.name}</span>
            </Link>
          ) : place.checkedIn ? (
            <motion.span
              initial={{ scale: 0.85, opacity: 0 }}
              animate={{ scale: 1, opacity: 1 }}
              transition={{ type: "spring", stiffness: 420, damping: 22 }}
              title={place.checkedInAnonymously ? "Check-in anônimo" : "Check-in público"}
              className="inline-flex shrink-0 items-center gap-1 rounded-full bg-[#DDF3E8] px-3 py-2 text-xs font-bold whitespace-nowrap text-ok"
            >
              <Check size={14} strokeWidth={2.2} aria-hidden />
              Você está aqui
            </motion.span>
          ) : !isAuthenticated ? (
            <Link
              to="/entrar"
              state={{ from: "/" }}
              className="inline-flex min-h-11 shrink-0 items-center gap-1.5 rounded-full bg-peach px-3.5 text-xs font-bold whitespace-nowrap text-hot transition-colors duration-300 hover:bg-brand hover:text-white md:min-h-9"
            >
              <MapPinCheck size={14} strokeWidth={1.8} aria-hidden />
              Check-in
              <span className="sr-only"> em {place.name} (entrar)</span>
            </Link>
          ) : (
            !choosing && (
              <motion.button
                type="button"
                whileTap={{ scale: 0.95 }}
                onClick={() => setChoosing(true)}
                className="inline-flex min-h-11 shrink-0 items-center gap-1.5 rounded-full bg-peach px-3.5 text-xs font-bold whitespace-nowrap text-hot transition-colors duration-300 hover:bg-brand hover:text-white md:min-h-9"
              >
                <MapPinCheck size={14} strokeWidth={1.8} aria-hidden />
                Check-in
                <span className="sr-only"> em {place.name}</span>
              </motion.button>
            )
          )}
        </div>
      </div>

      <AnimatePresence initial={false}>
        {choosing && !place.checkedIn && (
          <motion.div
            initial={{ opacity: 0, height: 0 }}
            animate={{ opacity: 1, height: "auto" }}
            exit={{ opacity: 0, height: 0 }}
            className="overflow-hidden"
          >
            <p className="mt-3 mb-2 text-xs text-muted">
              Como você quer aparecer? Anônimo conta na lotação, mas ninguém vê seu nome.
            </p>
            <div className="flex gap-2">
              <button
                type="button"
                disabled={sending}
                onClick={() => submit(false)}
                className="min-h-10 flex-1 rounded-full bg-brand text-sm font-bold text-white hover:bg-brand-hover disabled:opacity-60"
              >
                {sending ? "Enviando…" : "Público"}
              </button>
              <button
                type="button"
                disabled={sending}
                onClick={() => submit(true)}
                className="min-h-10 flex-1 rounded-full bg-peach text-sm font-semibold text-ink hover:bg-peach-strong disabled:opacity-60"
              >
                Anônimo
              </button>
              <button
                type="button"
                disabled={sending}
                onClick={() => setChoosing(false)}
                className="min-h-10 rounded-full px-3 text-sm text-muted hover:text-ink"
              >
                Cancelar
              </button>
            </div>
          </motion.div>
        )}
      </AnimatePresence>

      {error && (
        <p role="alert" className="mt-2 text-xs text-danger">
          {error}
        </p>
      )}
    </div>
  );
}
