import { useCallback, useEffect, useState, type FormEvent } from "react";
import { TextField } from "@/components/TextField";
import { EVENT_TYPE_LABEL, type EventItem, type EventType } from "@/features/events/api";
import { formatEventDay, formatEventRange, formatTime } from "@/lib/format";
import { AnimatePresence, motion } from "framer-motion";
import { CalendarDays, Plus, Trash2, Users } from "lucide-react";
import { EVENT_ICON } from "@/features/events/eventIcons";
import { ownerApi, ownerErrorMessage, type OwnerDetail } from "./api";
import { PrimaryButton, SaveFeedback, SelectField, TextAreaField, type SaveState } from "./fields";

const TYPES = Object.keys(EVENT_TYPE_LABEL) as EventType[];

/** Eventos, line-ups e promoções do point: lista vigente + criação + exclusão com confirmação. */
export function AgendaTab({ detail, token }: { detail: OwnerDetail; token: string }) {
  const locked = !detail.manageable;
  const [items, setItems] = useState<EventItem[] | null>(null);
  const [loadError, setLoadError] = useState(false);
  const [creating, setCreating] = useState(false);
  const [confirming, setConfirming] = useState<string | null>(null);
  const [deleting, setDeleting] = useState<string | null>(null);
  const [deleteError, setDeleteError] = useState<string | null>(null);

  const reload = useCallback(async () => {
    try {
      setItems((await ownerApi.events(detail.id, token)).items);
      setLoadError(false);
    } catch {
      setLoadError(true);
    }
  }, [detail.id, token]);
  useEffect(() => void reload(), [reload]);

  async function remove(event: EventItem) {
    setDeleting(event.id);
    setDeleteError(null);
    try {
      await ownerApi.deleteEvent(detail.id, event.id, token);
      setConfirming(null);
      await reload();
    } catch (err) {
      setDeleteError(ownerErrorMessage(err));
    } finally {
      setDeleting(null);
    }
  }

  return (
    <section aria-labelledby="agenda-owner-title" className="space-y-5">
      <div className="flex items-center justify-between gap-3">
        <div>
          <h2 id="agenda-owner-title" className="text-xl font-bold tracking-tight text-ink">Minha programação</h2>
          <p className="text-sm text-muted">Eventos, line-ups e promoções que aparecem na página pública.</p>
        </div>
        <button type="button" disabled={locked || creating} onClick={() => setCreating(true)}
          className="inline-flex min-h-11 shrink-0 items-center gap-1.5 rounded-full bg-brand px-4 text-sm font-bold text-on-brand shadow-soft transition-colors hover:bg-brand-hover disabled:opacity-50">
          <Plus size={18} strokeWidth={1.8} aria-hidden />
          Novo evento
        </button>
      </div>

      <AnimatePresence initial={false}>
        {creating && (
          <motion.div
            key="new-event"
            initial={{ opacity: 0, height: 0 }}
            animate={{ opacity: 1, height: "auto" }}
            exit={{ opacity: 0, height: 0 }}
            className="overflow-hidden"
          >
            <NewEventForm detail={detail} token={token} onCancel={() => setCreating(false)}
              onCreated={async () => { setCreating(false); await reload(); }} />
          </motion.div>
        )}
      </AnimatePresence>

      {items === null && !loadError && <div aria-busy className="skeleton h-28" />}
      {loadError && (
        <p role="alert" className="text-sm text-danger">
          Não deu para carregar a agenda.{" "}
          <button type="button" onClick={() => void reload()} className="font-semibold underline">Tentar de novo</button>
        </p>
      )}
      {items && items.length === 0 && !creating && (
        <div className="rounded-2xl border border-dashed border-line bg-canvas p-6 text-center">
          <CalendarDays size={26} strokeWidth={1.8} aria-hidden className="mx-auto text-hot" />
          <p className="mt-2 text-sm text-muted">Nenhum evento ou promoção vigente. Toque em “Novo evento” para divulgar a programação.</p>
        </div>
      )}
      {items && items.length > 0 && (
        <ul className="space-y-3">
          {items.map((ev) => {
            const Icon = EVENT_ICON[ev.type];
            return (
              <li key={ev.id} className="overflow-hidden rounded-2xl border border-line bg-card shadow-soft">
                <div className="flex">
                  <div className="flex w-24 shrink-0 flex-col items-center justify-center gap-0.5 border-r border-dashed border-line bg-hot-bg px-2 py-4 text-center">
                    <span className="text-xs font-bold tracking-wide text-hot uppercase">{formatEventDay(ev.startsAt, detail.timezone)}</span>
                    <span className="text-xl font-extrabold tracking-tight text-ink tabular-nums">{formatTime(ev.startsAt, detail.timezone)}</span>
                  </div>
                  <div className="min-w-0 flex-1 p-4">
                    <p className="flex items-center gap-1.5 text-xs font-semibold tracking-wide text-muted uppercase">
                      <Icon size={14} strokeWidth={1.8} aria-hidden className="text-brand" />{EVENT_TYPE_LABEL[ev.type]}
                    </p>
                    <h3 className="mt-1 font-bold tracking-tight break-words text-ink">{ev.title}</h3>
                    <p className="text-sm text-muted tabular-nums">{formatEventRange(ev.startsAt, ev.endsAt, detail.timezone)}</p>
                    <p className="mt-1.5 flex items-center gap-1.5 text-xs font-medium text-muted tabular-nums">
                      <Users size={14} strokeWidth={1.8} aria-hidden />
                      {ev.confirmedCount} {ev.confirmedCount === 1 ? "vai" : "vão"} · {ev.interestedCount} {ev.interestedCount === 1 ? "interessado" : "interessados"}
                    </p>
                  </div>
                </div>
                <div className="border-t border-hair px-3 py-2">
                  {confirming === ev.id ? (
                    <div className="flex flex-wrap items-center gap-2" role="group" aria-label={`Confirmar exclusão de ${ev.title}`}>
                      <span className="min-w-0 flex-1 text-sm text-danger">Excluir? As confirmações de presença também somem.</span>
                      <button type="button" disabled={deleting === ev.id} onClick={() => void remove(ev)}
                        className="min-h-10 rounded-full bg-danger px-3.5 text-xs font-bold text-canvas disabled:opacity-60">
                        {deleting === ev.id ? "Excluindo…" : "Sim, excluir"}
                      </button>
                      <button type="button" disabled={deleting === ev.id} onClick={() => setConfirming(null)}
                        className="min-h-10 rounded-full border border-line bg-raised px-3.5 text-xs font-semibold text-ink">Não</button>
                    </div>
                  ) : (
                    <button type="button" disabled={locked} onClick={() => { setConfirming(ev.id); setDeleteError(null); }}
                      className="inline-flex min-h-10 items-center gap-1.5 rounded-full px-3 text-xs font-semibold text-muted transition-colors hover:bg-danger-bg hover:text-danger disabled:opacity-50">
                      <Trash2 size={16} strokeWidth={1.8} aria-hidden />
                      Excluir<span className="sr-only"> {ev.title}</span>
                    </button>
                  )}
                </div>
              </li>
            );
          })}
        </ul>
      )}
      {deleteError && <p role="alert" className="text-sm text-danger">{deleteError}</p>}
    </section>
  );
}

function NewEventForm({ detail, token, onCancel, onCreated }: { detail: OwnerDetail; token: string; onCancel: () => void; onCreated: () => Promise<void> }) {
  const [type, setType] = useState<EventType>("EVENT");
  const [title, setTitle] = useState("");
  const [description, setDescription] = useState("");
  const [startsAt, setStartsAt] = useState("");
  const [endsAt, setEndsAt] = useState("");
  const [bannerUrl, setBannerUrl] = useState("");
  const [errors, setErrors] = useState<Partial<Record<"title" | "startsAt" | "endsAt" | "bannerUrl", string>>>({});
  const [save, setSave] = useState<SaveState>({ kind: "idle" });

  async function submit(e: FormEvent) {
    e.preventDefault();
    const found: typeof errors = {};
    if (!title.trim()) found.title = "Informe o título.";
    else if (title.trim().length > 140) found.title = "Use até 140 caracteres.";
    if (!startsAt) found.startsAt = "Informe quando começa.";
    // Os dois campos são "YYYY-MM-DDTHH:mm": comparar como texto é comparar no tempo.
    if (endsAt && startsAt && endsAt <= startsAt) found.endsAt = "O término deve ser depois do início.";
    if (bannerUrl.trim() && !/^https?:\/\/\S+\.\S+/i.test(bannerUrl.trim())) found.bannerUrl = "Use um link começando com http:// ou https://.";
    setErrors(found);
    if (Object.keys(found).length > 0) return setSave({ kind: "error", message: "Corrija os campos destacados." });
    setSave({ kind: "saving" });
    try {
      await ownerApi.createEvent(detail.id, {
        type, title: title.trim(), description: description.trim() || undefined, startsAt,
        endsAt: endsAt || undefined, bannerUrl: bannerUrl.trim() || undefined,
      }, token);
      await onCreated();
    } catch (err) {
      setSave({ kind: "error", message: ownerErrorMessage(err) });
    }
  }
  const clear = (k: keyof typeof errors) => { setErrors((x) => ({ ...x, [k]: undefined })); setSave({ kind: "idle" }); };

  return (
    <form onSubmit={submit} noValidate className="space-y-4 rounded-2xl border border-brand/30 bg-card p-4 shadow-soft">
      <h3 className="text-sm font-bold">Novo evento ou promoção</h3>
      <fieldset disabled={save.kind === "saving"} className="space-y-4">
        <SelectField label="Tipo" value={type} onChange={(e) => setType(e.target.value as EventType)}>
          {TYPES.map((t) => (<option key={t} value={t}>{EVENT_TYPE_LABEL[t]}</option>))}
        </SelectField>
        <TextField label="Título" value={title} maxLength={140} placeholder="Ex.: Dobradinha de caipirinha" error={errors.title}
          onChange={(e) => { setTitle(e.target.value); clear("title"); }} />
        <TextAreaField label="Descrição (opcional)" rows={2} maxLength={2000} value={description} onChange={(e) => setDescription(e.target.value)} />
        <TextField label="Começa" type="datetime-local" value={startsAt} error={errors.startsAt}
          onChange={(e) => { setStartsAt(e.target.value); clear("startsAt"); }} />
        <TextField label="Termina (opcional)" type="datetime-local" value={endsAt} min={startsAt || undefined} error={errors.endsAt}
          onChange={(e) => { setEndsAt(e.target.value); clear("endsAt"); }} />
        <p className="-mt-2 text-xs text-muted">Horários no fuso do local ({detail.timezone}).</p>
        <TextField label="Link do banner (opcional)" type="url" inputMode="url" placeholder="https://" value={bannerUrl} error={errors.bannerUrl}
          onChange={(e) => { setBannerUrl(e.target.value); clear("bannerUrl"); }} />
      </fieldset>
      <SaveFeedback state={save} />
      <div className="grid grid-cols-[1fr_auto] gap-2">
        <PrimaryButton type="submit" saving={save.kind === "saving"}>Publicar</PrimaryButton>
        <button type="button" onClick={onCancel} disabled={save.kind === "saving"}
          className="min-h-12 rounded-2xl bg-peach px-4 text-sm font-semibold hover:bg-peach-strong">Cancelar</button>
      </div>
    </form>
  );
}
