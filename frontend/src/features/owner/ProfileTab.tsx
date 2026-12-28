import { useState, type FormEvent } from "react";
import { Link } from "react-router";
import { MessageCircle } from "lucide-react";
import { Chip } from "@/components/Chip";
import { TextField } from "@/components/TextField";
import { ChatStatusBadge } from "@/features/chat/ChatStatusBadge";
import { CATEGORY_LABEL, ambienceLabel, AMBIENCE_LABEL, type EstablishmentCategory } from "@/features/establishments/types";
import { ApiError } from "@/lib/api";
import { ownerApi, ownerErrorMessage, SUBSCRIPTION_LABEL, type OwnerDetail, type ProfileInput } from "./api";
import { PrimaryButton, SaveFeedback, Section, SelectField, TextAreaField, type SaveState } from "./fields";

const TIMEZONES: [string, string][] = [
  ["America/Sao_Paulo", "Brasília / São Paulo (UTC−3)"],
  ["America/Recife", "Recife (UTC−3)"],
  ["America/Fortaleza", "Fortaleza (UTC−3)"],
  ["America/Bahia", "Salvador (UTC−3)"],
  ["America/Belem", "Belém (UTC−3)"],
  ["America/Cuiaba", "Cuiabá (UTC−4)"],
  ["America/Campo_Grande", "Campo Grande (UTC−4)"],
  ["America/Manaus", "Manaus (UTC−4)"],
  ["America/Porto_Velho", "Porto Velho (UTC−4)"],
  ["America/Rio_Branco", "Rio Branco (UTC−5)"],
  ["America/Noronha", "Fernando de Noronha (UTC−2)"],
];
const CATEGORIES = Object.keys(CATEGORY_LABEL) as EstablishmentCategory[];
const INSTAGRAM = /^[A-Za-z0-9._]{1,30}$/;
type Errors = Partial<Record<keyof ProfileInput, string>>;

/** Código de erro da API → campo do formulário. */
const FIELD_OF_CODE: Record<string, keyof ProfileInput> = {
  INVALID_NAME: "name", INVALID_ADDRESS: "address", INVALID_URL: "menuUrl", INVALID_INSTAGRAM: "instagramHandle",
  INVALID_TIMEZONE: "timezone", INVALID_CATEGORY: "category", INVALID_AMBIENCE_TAG: "ambienceTags",
};

const fromDetail = (d: OwnerDetail): ProfileInput => ({
  name: d.name, description: d.description ?? "", neighborhood: d.neighborhood ?? "", address: d.address,
  menuUrl: d.menuUrl ?? "", instagramHandle: d.instagramHandle ?? "", ambienceTags: d.ambienceTags,
  category: d.category, timezone: d.timezone,
});

function validate(f: ProfileInput): Errors {
  const e: Errors = {};
  if (!f.name.trim()) e.name = "Informe o nome do point.";
  else if (f.name.trim().length > 120) e.name = "Use até 120 caracteres.";
  if (!f.address.trim()) e.address = "Informe o endereço.";
  if (f.description.length > 2000) e.description = "Use até 2000 caracteres.";
  if (f.menuUrl.trim() && !/^https?:\/\/\S+\.\S+/i.test(f.menuUrl.trim())) e.menuUrl = "Use um link começando com http:// ou https://.";
  const ig = f.instagramHandle.trim().replace(/^@/, "");
  if (ig && !INSTAGRAM.test(ig)) e.instagramHandle = "Use letras, números, '.' ou '_' (até 30).";
  return e;
}

/** Resumo ao vivo + formulário dos dados básicos do point. */
export function ProfileTab({ detail, token, onSaved }: { detail: OwnerDetail; token: string; onSaved: (d: OwnerDetail) => void }) {
  const [form, setForm] = useState<ProfileInput>(() => fromDetail(detail));
  const [errors, setErrors] = useState<Errors>({});
  const [save, setSave] = useState<SaveState>({ kind: "idle" });
  const set = <K extends keyof ProfileInput>(key: K, value: ProfileInput[K]) => {
    setForm((f) => ({ ...f, [key]: value }));
    setErrors((e) => ({ ...e, [key]: undefined }));
    if (save.kind !== "saving") setSave({ kind: "idle" });
  };
  const locked = !detail.manageable;
  const zones = TIMEZONES.some(([z]) => z === form.timezone) ? TIMEZONES : [[form.timezone, form.timezone] as [string, string], ...TIMEZONES];

  async function submit(e: FormEvent) {
    e.preventDefault();
    const found = validate(form);
    setErrors(found);
    if (Object.keys(found).length > 0) {
      setSave({ kind: "error", message: "Corrija os campos destacados." });
      return;
    }
    setSave({ kind: "saving" });
    try {
      const updated = await ownerApi.update(detail.id, {
        ...form, name: form.name.trim(), address: form.address.trim(), instagramHandle: form.instagramHandle.trim().replace(/^@/, ""),
      }, token);
      onSaved(updated);
      setForm(fromDetail(updated));
      setSave({ kind: "saved", message: "Perfil salvo. Já vale na página pública." });
    } catch (err) {
      const field = err instanceof ApiError && err.code ? FIELD_OF_CODE[err.code] : undefined;
      if (field) setErrors({ [field]: ownerErrorMessage(err) });
      setSave({ kind: "error", message: ownerErrorMessage(err) });
    }
  }

  return (
    <div className="space-y-5">
      <section aria-label="Situação agora" className="rounded-2xl border border-line bg-card p-5 shadow-soft">
        <p className="text-xs font-semibold tracking-wide text-muted uppercase">Agora</p>
        <div className="mt-2">
          <ChatStatusBadge status={detail.status} timeZone={detail.timezone} />
        </div>
        <p className="mt-2 text-sm text-muted">
          {SUBSCRIPTION_LABEL[detail.subscriptionStatus]} · fuso {detail.timezone}
        </p>
        <Link
          to={`/estabelecimentos/${detail.id}/chat`}
          className="mt-3 inline-flex min-h-11 items-center gap-2 rounded-full bg-peach px-4 text-sm font-semibold text-hot transition-colors hover:bg-peach-strong"
        >
          <MessageCircle size={16} strokeWidth={1.8} aria-hidden />
          Abrir o chat
        </Link>
      </section>

      <form onSubmit={submit} noValidate className="space-y-5">
        <fieldset disabled={locked || save.kind === "saving"} className="min-w-0 space-y-5">
          <Section title="Identidade">
            <TextField label="Nome" value={form.name} maxLength={120} error={errors.name} onChange={(e) => set("name", e.target.value)} />
            <SelectField label="Categoria" value={form.category} error={errors.category} onChange={(e) => set("category", e.target.value as EstablishmentCategory)}>
              {CATEGORIES.map((c) => (<option key={c} value={c}>{CATEGORY_LABEL[c]}</option>))}
            </SelectField>
            <TextAreaField label="Descrição" rows={3} value={form.description} maxLength={2000} error={errors.description}
              hint="Aparece na página pública." onChange={(e) => set("description", e.target.value)} />
          </Section>

          <Section title="Localização">
            <TextField label="Endereço" value={form.address} maxLength={255} error={errors.address} onChange={(e) => set("address", e.target.value)} />
            <TextField label="Bairro" value={form.neighborhood} maxLength={100} onChange={(e) => set("neighborhood", e.target.value)} />
            <SelectField label="Fuso horário do local" value={form.timezone} error={errors.timezone}
              hint="Define quando o chat abre e fecha." onChange={(e) => set("timezone", e.target.value)}>
              {zones.map(([z, label]) => (<option key={z} value={z}>{label}</option>))}
            </SelectField>
          </Section>

          <Section title="Canais e Cardápio">
            <TextField label="Link do cardápio" type="url" inputMode="url" placeholder="https://" value={form.menuUrl} maxLength={500}
              error={errors.menuUrl} onChange={(e) => set("menuUrl", e.target.value)} />
            <TextField label="Instagram" placeholder="@seubar" value={form.instagramHandle} maxLength={31}
              error={errors.instagramHandle} onChange={(e) => set("instagramHandle", e.target.value)} />
          </Section>

          <Section title="Clima do ambiente" hint="Opcional. Ajuda o público a escolher o point certo.">
            <div className="flex flex-wrap gap-2">
              {Object.keys(AMBIENCE_LABEL).map((tag) => {
                const on = form.ambienceTags.includes(tag);
                return (
                  <Chip key={tag} active={on}
                    onClick={() => set("ambienceTags", on ? form.ambienceTags.filter((t) => t !== tag) : [...form.ambienceTags, tag])}>
                    {ambienceLabel(tag)}
                  </Chip>
                );
              })}
            </div>
            {errors.ambienceTags && <p className="text-sm text-danger">{errors.ambienceTags}</p>}
          </Section>
        </fieldset>
        <SaveFeedback state={save} />
        <PrimaryButton type="submit" saving={save.kind === "saving"} disabled={locked}>Salvar perfil</PrimaryButton>
      </form>
    </div>
  );
}
