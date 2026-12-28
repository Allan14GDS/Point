import { useState, type FormEvent } from "react";
import { Link, useLocation } from "react-router";
import { AnimatePresence, motion } from "framer-motion";
import { Chip } from "@/components/Chip";
import { SegmentedControl } from "@/components/SegmentedControl";
import { Check, Clock, Eye, EyeOff, LogIn, MapPinCheck } from "lucide-react";
import { vibeIcon } from "@/features/checkin/vibeIcons";
import { movementOf } from "@/features/establishments/movement";
import { useAuth } from "@/features/auth/AuthContext";
import { checkinApi } from "@/features/checkin/api";
import { MAX_CAPTION, MAX_VIBES, VIBES } from "@/features/checkin/vibes";
import type { EstablishmentDetail } from "@/features/establishments/types";
import { ApiError, NETWORK_ERROR } from "@/lib/api";
import { formatTime } from "@/lib/format";

/** Check-in da página do point: vibe da noite (até 3 tags), legenda opcional e público/anônimo. */
export function CheckinPanel({ place, onDone }: { place: EstablishmentDetail; onDone: () => void }) {
  const { token, isAuthenticated, logout } = useAuth();
  const location = useLocation();
  const [tags, setTags] = useState<string[]>([]);
  const [caption, setCaption] = useState("");
  const [anonymous, setAnonymous] = useState(false);
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [doneAt, setDoneAt] = useState<string | null>(null);
  const open = place.status.open;
  const movement = movementOf(place);

  function toggle(tag: string) {
    setTags((cur) => (cur.includes(tag) ? cur.filter((t) => t !== tag) : cur.length < MAX_VIBES ? [...cur, tag] : cur));
  }

  async function submit(e: FormEvent) {
    e.preventDefault();
    if (!token || sending) return;
    setSending(true);
    setError(null);
    try {
      const result = await checkinApi.create(place.id, { anonymous, vibeTags: tags, caption: caption.trim() || undefined }, token);
      setDoneAt(result.createdAt);
      onDone();
    } catch (err) {
      const code = err instanceof ApiError ? err.code : undefined;
      if (code === "ALREADY_CHECKED_IN") onDone(); // outra aba/aparelho já fez: só sincroniza
      else if (code === "ESTABLISHMENT_CLOSED") {
        setError("O local acabou de fechar. O check-in volta quando abrir.");
        onDone();
      } else if (code === "SUBSCRIPTION_INACTIVE") setError("Este local não está disponível no momento.");
      else if (err instanceof ApiError && err.status === 401) {
        logout();
        setError("Sua sessão expirou. Entre de novo para fazer check-in.");
      } else if (code === NETWORK_ERROR) setError("Sem conexão. Tente de novo.");
      else setError("Não foi possível fazer o check-in agora.");
    } finally {
      setSending(false);
    }
  }

  return (
    <section aria-labelledby="checkin-title" className="rounded-2xl border border-line bg-card p-5 shadow-soft">
      <div className="flex items-start justify-between gap-3">
        <h2 id="checkin-title" className="text-base font-bold tracking-tight text-ink">
          Check-in
        </h2>
        <p className="flex items-center gap-2 text-right text-xs font-semibold text-ink tabular-nums" aria-live="polite">
          {open && (
            <span aria-hidden className="flex h-4 items-end gap-0.5">
              {[1, 2, 3].map((n) => (
                <span key={n} className={`w-1 rounded-full ${n <= movement.bars ? movement.barClass : "bg-line"}`} style={{ height: 6 + n * 4 }} />
              ))}
            </span>
          )}
          <span className="text-left leading-tight">
            {open ? movement.label : "Fechado agora"}
            <span className="block font-medium text-muted">
              {place.checkinCount > 0
                ? `${place.checkinCount} ${place.checkinCount === 1 ? "pessoa" : "pessoas"} na noite`
                : "Sem check-ins ainda"}
            </span>
          </span>
        </p>
      </div>

      {place.checkedIn ? (
        <motion.p
          initial={{ opacity: 0, scale: 0.96 }}
          animate={{ opacity: 1, scale: 1 }}
          className="mt-4 flex items-center gap-2 rounded-2xl bg-emerald-50 px-4 py-3 text-sm font-semibold text-ok tabular-nums"
        >
          <Check size={18} strokeWidth={2} aria-hidden className="shrink-0" />
          <span>
            Você está aqui nesta noite{place.checkedInAnonymously ? " (anônimo)" : ""}
            {doneAt && ` · ${formatTime(doneAt, place.timezone)}`}
          </span>
        </motion.p>
      ) : !isAuthenticated ? (
        <>
          <p className="mt-3 text-sm text-muted">Entre para avisar que você está aqui e contar como está o clima.</p>
          <Link
            to="/entrar"
            state={{ from: location.pathname }}
            className="mt-3 flex min-h-12 items-center justify-center gap-2 rounded-full bg-brand px-4 text-sm font-bold text-white shadow-soft transition-colors hover:bg-brand-hover"
          >
            <LogIn size={18} strokeWidth={1.8} aria-hidden />
            Entrar para fazer check-in
          </Link>
        </>
      ) : !open ? (
        <p className="mt-3 flex items-start gap-2 text-sm text-muted">
          <Clock size={16} strokeWidth={1.8} aria-hidden className="mt-0.5 shrink-0" />
          O check-in abre junto com o local. Volte quando estiver aberto.
        </p>
      ) : (
        <form onSubmit={submit} className="mt-4 space-y-5">
          <fieldset>
            <legend className="mb-2 text-sm font-semibold text-ink">
              Qual é a vibe agora? <span className="font-normal text-muted">(até {MAX_VIBES})</span>
            </legend>
            <div className="flex flex-wrap gap-2">
              {VIBES.map((v) => {
                const on = tags.includes(v.tag);
                return (
                  <Chip
                    key={v.tag}
                    icon={vibeIcon(v.tag)}
                    active={on}
                    disabled={!on && tags.length >= MAX_VIBES}
                    onClick={() => toggle(v.tag)}
                    className="min-h-9 px-3 text-[13px] font-medium"
                  >
                    {v.label}
                  </Chip>
                );
              })}
            </div>
          </fieldset>

          <div>
            <label htmlFor="checkin-caption" className="mb-1.5 block text-sm font-semibold text-ink">
              Legenda <span className="font-normal text-muted">(opcional)</span>
            </label>
            <textarea
              id="checkin-caption"
              rows={2}
              value={caption}
              maxLength={MAX_CAPTION}
              onChange={(e) => setCaption(e.target.value)}
              placeholder="Ex.: banda ao vivo começou, casa enchendo!"
              className="w-full resize-none rounded-2xl border border-line bg-canvas px-4 py-3 text-base text-ink shadow-none ring-0 outline-none placeholder:text-muted/60 focus:border-brand focus:ring-3 focus:ring-brand/20 focus:outline-none focus-visible:outline-none"
            />
            <p className="mt-1 text-right text-xs text-muted tabular-nums">
              {caption.length}/{MAX_CAPTION}
            </p>
          </div>

          <div>
            <SegmentedControl
              block
              label="Quem pode ver seu nome"
              value={anonymous ? "anon" : "public"}
              onChange={(v) => setAnonymous(v === "anon")}
              options={[
                { id: "public", label: "Público" },
                { id: "anon", label: "Anônimo" },
              ]}
            />
            <p className="mt-2 flex items-start gap-2 text-xs text-muted" aria-live="polite">
              {anonymous ? (
                <EyeOff size={14} strokeWidth={1.8} aria-hidden className="mt-px shrink-0" />
              ) : (
                <Eye size={14} strokeWidth={1.8} aria-hidden className="mt-px shrink-0" />
              )}
              {anonymous
                ? "Anônimo: conta no movimento sem mostrar seu nome. Ninguém vê seu nome nem sua legenda."
                : "Público: seu @usuário aparece em “Como está agora”."}
            </p>
          </div>

          <motion.button
            type="submit"
            disabled={sending}
            whileTap={{ scale: 0.97 }}
            className="flex min-h-12 w-full items-center justify-center gap-2 rounded-full bg-brand text-base font-bold text-white shadow-soft transition-colors hover:bg-brand-hover disabled:opacity-60"
          >
            <MapPinCheck size={18} strokeWidth={1.8} aria-hidden />
            {sending ? "Enviando…" : "Fazer check-in"}
          </motion.button>
        </form>
      )}

      <AnimatePresence initial={false}>
        {error && (
          <motion.p
            role="alert"
            initial={{ opacity: 0, height: 0 }}
            animate={{ opacity: 1, height: "auto" }}
            exit={{ opacity: 0, height: 0 }}
            className="mt-3 text-sm text-danger"
          >
            {error}
          </motion.p>
        )}
      </AnimatePresence>
    </section>
  );
}
