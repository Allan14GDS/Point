import { useCallback, useEffect, useState, type FormEvent } from "react";
import { Copy, Moon, Trash2 } from "lucide-react";
import { SegmentedControl } from "@/components/SegmentedControl";
import { Switch } from "@/components/Switch";
import { TextField } from "@/components/TextField";
import type { RegularHours, TonightOverride } from "@/features/establishments/types";
import { formatDateOnly, todayIn } from "@/lib/format";
import { ownerApi, ownerErrorMessage, type OwnerDetail, type OwnerHours } from "./api";
import { PrimaryButton, SaveFeedback, TextAreaField, type SaveState } from "./fields";

/** Segunda a domingo (o backend usa 0 = domingo). */
const ORDER = [1, 2, 3, 4, 5, 6, 0];
const DAY_NAME = ["Domingo", "Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado"];
const hhmm = (t: string | null | undefined) => (t ? t.slice(0, 5) : "");

interface DayDraft { closed: boolean; open: string; close: string }
const EMPTY_DAY: DayDraft = { closed: true, open: "", close: "" };

const toDrafts = (hours: RegularHours[]): Record<number, DayDraft> =>
  Object.fromEntries(hours.map((h) => [h.dayOfWeek, { closed: h.closed, open: hhmm(h.openTime), close: hhmm(h.closeTime) }]));

/** "fecha 02:00 do dia seguinte" / "24 horas" a partir dos horários (mesma regra do backend: close <= open). */
function hint(d: DayDraft): string {
  if (d.closed || !d.open || !d.close) return "";
  if (d.open === d.close) return `24 horas (até ${d.close} do dia seguinte)`;
  return d.close < d.open ? `fecha ${d.close} do dia seguinte` : "";
}

function rangeLabel(o: TonightOverride): string {
  if (o.closed) return "Fechado o dia todo";
  return `${hhmm(o.openTime)} – ${hhmm(o.closeTime)}${o.closesNextDay ? " (dia seguinte)" : ""}`;
}

/** Data pura como tile de calendário (mês, dia e dia da semana), sem passar pelo fuso do aparelho. */
function DateTile({ date }: { date: string }) {
  const d = new Date(`${date}T12:00:00Z`);
  const month = new Intl.DateTimeFormat("pt-BR", { month: "short", timeZone: "UTC" }).format(d).replace(".", "");
  const weekday = new Intl.DateTimeFormat("pt-BR", { weekday: "short", timeZone: "UTC" }).format(d).replace(".", "");
  return (
    <span aria-hidden className="flex w-14 shrink-0 flex-col items-center rounded-xl bg-hot-bg py-1.5 text-center">
      <span className="text-[10px] font-bold tracking-wide text-hot uppercase">{month}</span>
      <span className="text-xl leading-none font-extrabold text-ink tabular-nums">{date.slice(8, 10)}</span>
      <span className="text-[10px] font-medium text-muted uppercase">{weekday}</span>
    </span>
  );
}

interface Props {
  detail: OwnerDetail;
  token: string;
  onHoursSaved: (hours: OwnerHours) => void;
  /** Exceção criada/removida: o status ao vivo pode ter mudado. */
  onOverridesChanged: () => void;
}

export function HoursTab({ detail, token, onHoursSaved, onOverridesChanged }: Props) {
  const locked = !detail.manageable;
  return (
    <div className="space-y-5">
      <WeeklyEditor detail={detail} token={token} locked={locked} onSaved={onHoursSaved} />
      <OverridesEditor detail={detail} token={token} locked={locked} onChanged={onOverridesChanged} />
    </div>
  );
}

function WeeklyEditor({ detail, token, locked, onSaved }: { detail: OwnerDetail; token: string; locked: boolean; onSaved: (h: OwnerHours) => void }) {
  const [days, setDays] = useState(() => toDrafts(detail.regularHours));
  const [errors, setErrors] = useState<Record<number, string>>({});
  const [save, setSave] = useState<SaveState>({ kind: "idle" });

  const edit = (dow: number, patch: Partial<DayDraft>) => {
    setDays((d) => ({ ...d, [dow]: { ...(d[dow] ?? EMPTY_DAY), ...patch } }));
    setErrors((e) => ({ ...e, [dow]: "" }));
    setSave({ kind: "idle" });
  };

  function copyMondayToAll() {
    const monday = days[1] ?? EMPTY_DAY;
    setDays((d) => Object.fromEntries(Object.keys(d).map((k) => [k, { ...monday }])));
    setSave({ kind: "idle" });
  }

  async function submit(e: FormEvent) {
    e.preventDefault();
    const found: Record<number, string> = {};
    for (const dow of ORDER) {
      const d = days[dow] ?? EMPTY_DAY;
      if (!d.closed && (!d.open || !d.close)) found[dow] = "Informe abertura e fechamento.";
    }
    setErrors(found);
    if (Object.keys(found).length > 0) return setSave({ kind: "error", message: "Corrija os dias destacados." });
    setSave({ kind: "saving" });
    try {
      const saved = await ownerApi.replaceHours(detail.id, ORDER.map((dow) => {
        const d = days[dow] ?? EMPTY_DAY;
        return d.closed ? { dayOfWeek: dow, closed: true } : { dayOfWeek: dow, closed: false, openTime: d.open, closeTime: d.close };
      }), token);
      onSaved(saved);
      setDays(toDrafts(saved.regularHours));
      setSave({ kind: "saved", message: saved.status.open ? "Horários salvos. O local está aberto agora." : "Horários salvos." });
    } catch (err) {
      setSave({ kind: "error", message: ownerErrorMessage(err) });
    }
  }

  return (
    <form onSubmit={submit} noValidate className="space-y-4 rounded-2xl border border-line bg-card p-5 shadow-soft">
      <div>
        <h2 className="text-base font-bold tracking-tight text-ink">Horário padrão da semana</h2>
        <p className="mt-0.5 text-xs text-muted">
          Horários no fuso do local ({detail.timezone}). Fechar depois da meia-noite? Basta um horário menor que a abertura.
        </p>
      </div>
      <fieldset disabled={locked || save.kind === "saving"} className="space-y-3">
        {ORDER.map((dow) => {
          const d = days[dow] ?? EMPTY_DAY;
          const err = errors[dow];
          return (
            <div key={dow} className="rounded-2xl border border-hair bg-canvas p-3.5">
              <div className="flex items-center justify-between gap-3">
                <div>
                  <span className="font-semibold text-ink">{DAY_NAME[dow]}</span>
                  <span className={`ml-2 text-xs font-semibold ${d.closed ? "text-muted" : "text-ok"}`}>{d.closed ? "Fechado" : "Aberto"}</span>
                </div>
                <Switch
                  checked={!d.closed}
                  label={`${DAY_NAME[dow]}: ${d.closed ? "fechado" : "aberto"}`}
                  onChange={(open) => edit(dow, open ? { closed: false, open: d.open || "18:00", close: d.close || "23:00" } : { closed: true })}
                />
              </div>
              <div className={`mt-3 grid grid-cols-2 gap-3 transition-opacity ${d.closed ? "pointer-events-none opacity-40" : ""}`} aria-hidden={d.closed || undefined}>
                <TextField label="Abre" type="time" disabled={d.closed} value={d.open} error={err && !d.open ? " " : undefined} onChange={(e) => edit(dow, { open: e.target.value })} />
                <TextField label="Fecha" type="time" disabled={d.closed} value={d.close} error={err && !d.close ? " " : undefined} onChange={(e) => edit(dow, { close: e.target.value })} />
              </div>
              {err && <p className="mt-1.5 text-sm text-danger">{err}</p>}
              {hint(d) && (
                <p className="mt-2 flex items-center gap-1.5 text-xs font-medium text-muted">
                  <Moon size={14} strokeWidth={1.8} aria-hidden className="text-hot" />
                  {hint(d)}
                </p>
              )}
            </div>
          );
        })}
        <button type="button" onClick={copyMondayToAll} className="inline-flex min-h-10 items-center gap-1.5 text-sm font-semibold text-hot hover:underline disabled:opacity-50">
          <Copy size={14} strokeWidth={1.8} aria-hidden />
          Copiar o horário de segunda para todos os dias
        </button>
      </fieldset>
      <SaveFeedback state={save} />
      <PrimaryButton type="submit" saving={save.kind === "saving"} disabled={locked}>Salvar horários</PrimaryButton>
    </form>
  );
}

function OverridesEditor({ detail, token, locked, onChanged }: { detail: OwnerDetail; token: string; locked: boolean; onChanged: () => void }) {
  const [items, setItems] = useState<TonightOverride[] | null>(null);
  const [loadError, setLoadError] = useState(false);
  const minDate = todayIn(detail.timezone);
  const [date, setDate] = useState(minDate);
  const [closed, setClosed] = useState(true);
  const [open, setOpen] = useState("22:00");
  const [close, setClose] = useState("05:00");
  const [reason, setReason] = useState("");
  const [errors, setErrors] = useState<{ date?: string; open?: string; close?: string }>({});
  const [save, setSave] = useState<SaveState>({ kind: "idle" });
  const [removing, setRemoving] = useState<string | null>(null);
  const [removeError, setRemoveError] = useState<string | null>(null);

  const reload = useCallback(async () => {
    try {
      setItems((await ownerApi.overrides(detail.id, token)).items);
      setLoadError(false);
    } catch {
      setLoadError(true);
    }
  }, [detail.id, token]);
  useEffect(() => void reload(), [reload]);

  async function submit(e: FormEvent) {
    e.preventDefault();
    const found: typeof errors = {};
    if (!date) found.date = "Escolha a data.";
    else if (date < minDate) found.date = "Escolha hoje ou uma data futura.";
    if (!closed && !open) found.open = "Informe a abertura.";
    if (!closed && !close) found.close = "Informe o fechamento.";
    setErrors(found);
    if (Object.keys(found).length > 0) return setSave({ kind: "error", message: "Corrija os campos destacados." });
    setSave({ kind: "saving" });
    try {
      await ownerApi.upsertOverride(detail.id, closed ? { date, closed: true, reason: reason.trim() } : { date, closed: false, openTime: open, closeTime: close, reason: reason.trim() }, token);
      setSave({ kind: "saved", message: `Exceção de ${formatDateOnly(date)} salva. Já vale no chat e na página pública.` });
      setReason("");
      await reload();
      onChanged();
    } catch (err) {
      setSave({ kind: "error", message: ownerErrorMessage(err) });
    }
  }

  async function remove(o: TonightOverride) {
    setRemoving(o.date);
    setRemoveError(null);
    try {
      await ownerApi.deleteOverride(detail.id, o.date, token);
      await reload();
      onChanged();
    } catch (err) {
      setRemoveError(ownerErrorMessage(err));
    } finally {
      setRemoving(null);
    }
  }

  return (
    <section aria-labelledby="overrides-title" className="space-y-4 rounded-2xl border border-line bg-card p-5 shadow-soft">
      <div>
        <h2 id="overrides-title" className="text-base font-bold tracking-tight text-ink">Exceções por data</h2>
        <p className="mt-0.5 text-xs text-muted">Têm prioridade sobre o horário padrão: feche por um evento privado ou estenda a madrugada.</p>
      </div>

      {items === null && !loadError && <div aria-busy className="skeleton h-16" />}
      {loadError && (
        <p role="alert" className="text-sm text-danger">
          Não deu para carregar as exceções.{" "}
          <button type="button" onClick={() => void reload()} className="font-semibold underline">Tentar de novo</button>
        </p>
      )}
      {items && items.length === 0 && <p className="text-sm text-muted">Nenhuma exceção cadastrada.</p>}
      {items && items.length > 0 && (
        <ul className="space-y-2">
          {items.map((o) => (
            <li key={o.date} className="flex items-center gap-3 rounded-2xl border border-hair bg-canvas p-2.5 pr-3">
              <DateTile date={o.date} />
              <div className="min-w-0 flex-1">
                <p className="text-sm font-semibold text-ink tabular-nums">{rangeLabel(o)}</p>
                {o.reason && <p className="truncate text-xs font-medium text-hot">{o.reason}</p>}
              </div>
              <button type="button" disabled={locked || removing === o.date} onClick={() => void remove(o)}
                aria-label={`Remover exceção de ${formatDateOnly(o.date)}`}
                className="grid size-10 shrink-0 place-items-center rounded-full text-muted transition-colors hover:bg-danger-bg hover:text-danger disabled:opacity-50">
                <Trash2 size={18} strokeWidth={1.8} aria-hidden />
              </button>
            </li>
          ))}
        </ul>
      )}
      {removeError && <p role="alert" className="text-sm text-danger">{removeError}</p>}

      <form onSubmit={submit} noValidate className="space-y-4 border-t border-line pt-4">
        <h3 className="text-sm font-bold">Nova exceção</h3>
        <fieldset disabled={locked || save.kind === "saving"} className="space-y-4">
          <TextField label="Noite (data de início)" type="date" min={minDate} value={date} error={errors.date}
            onChange={(e) => { setDate(e.target.value); setErrors((x) => ({ ...x, date: undefined })); setSave({ kind: "idle" }); }} />
          <p className="-mt-2 text-xs text-muted">A madrugada até as 06:00 faz parte da noite anterior.</p>
          <SegmentedControl
            block
            label="Tipo de exceção"
            value={closed ? "closed" : "special"}
            onChange={(v) => setClosed(v === "closed")}
            options={[{ id: "closed", label: "Fechado o dia todo" }, { id: "special", label: "Horário especial" }]}
          />
          {!closed && (
            <div className="grid grid-cols-2 gap-2">
              <TextField label="Abre" type="time" value={open} error={errors.open} onChange={(e) => setOpen(e.target.value)} />
              <TextField label="Fecha" type="time" value={close} error={errors.close} onChange={(e) => setClose(e.target.value)} />
            </div>
          )}
          <TextAreaField label="Motivo (opcional)" rows={2} maxLength={200} value={reason} placeholder="Ex.: Especial DJ Areia"
            hint="Aparece como banner na página pública." onChange={(e) => setReason(e.target.value)} />
        </fieldset>
        <SaveFeedback state={save} />
        <PrimaryButton type="submit" saving={save.kind === "saving"} disabled={locked}>Salvar exceção</PrimaryButton>
      </form>
    </section>
  );
}
