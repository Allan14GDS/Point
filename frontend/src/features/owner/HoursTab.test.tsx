import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { RegularHours } from "@/features/establishments/types";
import { json, problem, stubApi, type Call } from "@/test/http";
import type { OwnerDetail } from "./api";
import { HoursTab } from "./HoursTab";

const DAYS = ["Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado", "Domingo"];

const closedWeek: RegularHours[] = [0, 1, 2, 3, 4, 5, 6].map((dayOfWeek) => ({
  dayOfWeek,
  closed: true,
  openTime: null,
  closeTime: null,
  closesNextDay: false,
}));

const onHoursSaved = vi.fn();
const onOverridesChanged = vi.fn();

const renderTab = (detail: Partial<OwnerDetail> = {}) =>
  render(
    <HoursTab
      detail={{ id: "p1", timezone: "America/Sao_Paulo", manageable: true, regularHours: closedWeek, ...detail } as OwnerDetail}
      token="t1"
      onHoursSaved={onHoursSaved}
      onOverridesChanged={onOverridesChanged}
    />,
  );

/** Backend falso: a grade salva volta como foi enviada. */
function api(override?: (call: Call) => Response | undefined) {
  return stubApi((call) => {
    const custom = override?.(call);
    if (custom) return custom;
    if (call.method === "PUT") {
      const { days } = call.body as { days: { dayOfWeek: number; closed: boolean; openTime?: string; closeTime?: string }[] };
      return json({
        regularHours: days.map((d) => ({ ...d, openTime: d.openTime ?? null, closeTime: d.closeTime ?? null, closesNextDay: false })),
        status: { open: false },
      });
    }
    if (call.method === "POST") return json(call.body, 201);
    return json({ items: [] });
  });
}

const toggle = (day: string) => screen.getByRole("switch", { name: new RegExp(`^${day}:`) });
const card = (day: string) => within(toggle(day).parentElement!.parentElement!);
const opens = (day: string) => card(day).getByLabelText<HTMLInputElement>("Abre");
const closes = (day: string) => card(day).getByLabelText<HTMLInputElement>("Fecha");
const setTime = (input: HTMLElement, value: string) => fireEvent.change(input, { target: { value } });
const saveHours = () => userEvent.click(screen.getByRole("button", { name: "Salvar horários" }));
const saveOverride = () => userEvent.click(screen.getByRole("button", { name: "Salvar exceção" }));
const puts = (calls: Call[]) => calls.filter((c) => c.method === "PUT");
const posts = (calls: Call[]) => calls.filter((c) => c.method === "POST");

beforeEach(() => {
  onHoursSaved.mockClear();
  onOverridesChanged.mockClear();
  // Só a data é falsa: 18/12/2026, 22:00 em São Paulo (já dia 19 em UTC).
  vi.useFakeTimers({ toFake: ["Date"] });
  vi.setSystemTime(new Date("2026-12-18T22:00:00-03:00"));
});

afterEach(() => {
  vi.useRealTimers();
});

describe("grade semanal", () => {
  it("não salva dia aberto sem horário", async () => {
    const calls = api();
    renderTab();

    await userEvent.click(toggle("Sexta"));
    setTime(closes("Sexta"), "");
    await saveHours();

    expect(card("Sexta").getByText("Informe abertura e fechamento.")).toBeInTheDocument();
    expect(screen.getByRole("alert")).toHaveTextContent("Corrija os dias destacados.");
    expect(puts(calls)).toHaveLength(0);
  });

  it("envia os 7 dias, de segunda a domingo", async () => {
    const calls = api();
    renderTab();

    await userEvent.click(toggle("Sexta"));
    setTime(opens("Sexta"), "20:00");
    setTime(closes("Sexta"), "03:00");
    await saveHours();

    expect(puts(calls)[0]?.body).toEqual({
      days: [1, 2, 3, 4, 5, 6, 0].map((dayOfWeek) =>
        dayOfWeek === 5 ? { dayOfWeek, closed: false, openTime: "20:00", closeTime: "03:00" } : { dayOfWeek, closed: true },
      ),
    });
    await waitFor(() => expect(onHoursSaved).toHaveBeenCalledOnce());
    expect(await screen.findByText("Horários salvos.")).toBeInTheDocument();
  });

  it.each([
    ["18:00", "23:00", null],
    ["22:00", "05:00", "fecha 05:00 do dia seguinte"],
    ["18:00", "00:00", "fecha 00:00 do dia seguinte"],
    ["06:00", "06:00", "24 horas (até 06:00 do dia seguinte)"],
  ])("de %s a %s avisa: %s", async (from, to, hint) => {
    api();
    renderTab();

    await userEvent.click(toggle("Sábado"));
    setTime(opens("Sábado"), from);
    setTime(closes("Sábado"), to);

    if (hint) expect(card("Sábado").getByText(hint)).toBeInTheDocument();
    else expect(card("Sábado").queryByText(/dia seguinte/)).not.toBeInTheDocument();
  });

  it("copia segunda para todos os dias", async () => {
    const calls = api();
    renderTab();

    await userEvent.click(toggle("Segunda"));
    setTime(opens("Segunda"), "19:00");
    setTime(closes("Segunda"), "02:00");
    await userEvent.click(screen.getByRole("button", { name: /Copiar o horário de segunda/ }));

    for (const day of DAYS) {
      expect(toggle(day)).toBeChecked();
      expect(opens(day)).toHaveValue("19:00");
      expect(closes(day)).toHaveValue("02:00");
    }
    await saveHours();
    expect((puts(calls)[0]?.body as { days: unknown[] }).days).toHaveLength(7);
  });
});

describe("exceções por data", () => {
  const date = () => screen.getByLabelText("Noite (data de início)");

  it("começa em hoje no fuso do local", () => {
    api();
    renderTab();

    expect(date()).toHaveValue("2026-12-18");
    expect(date()).toHaveAttribute("min", "2026-12-18");
  });

  it.each([
    ["2026-12-17", "Escolha hoje ou uma data futura."],
    ["", "Escolha a data."],
  ])("recusa a data %j", async (value, message) => {
    const calls = api();
    renderTab();

    setTime(date(), value);
    await saveOverride();

    expect(screen.getByText(message)).toBeInTheDocument();
    expect(posts(calls)).toHaveLength(0);
  });

  it("salva um dia fechado sem horários", async () => {
    const calls = api();
    renderTab();

    await userEvent.type(screen.getByLabelText("Motivo (opcional)"), " Evento privado ");
    await saveOverride();

    expect(posts(calls)[0]?.body).toEqual({ date: "2026-12-18", closed: true, reason: "Evento privado" });
    await waitFor(() => expect(onOverridesChanged).toHaveBeenCalledOnce());
  });

  it("salva um horário especial", async () => {
    const calls = api();
    renderTab();

    await userEvent.click(screen.getByRole("radio", { name: "Horário especial" }));
    await saveOverride();

    expect(posts(calls)[0]?.body).toMatchObject({ closed: false, openTime: "22:00", closeTime: "05:00" });
  });

  it("mostra o erro da API", async () => {
    api((c) => (c.method === "POST" ? problem(400, "INVALID_DATE", "Data fora do intervalo.") : undefined));
    renderTab();

    await saveOverride();

    expect(await screen.findByRole("alert")).toHaveTextContent("Data fora do intervalo.");
    expect(onOverridesChanged).not.toHaveBeenCalled();
  });
});

describe("somente leitura (assinatura inativa)", () => {
  it("bloqueia edição, gravação e remoção", async () => {
    const calls = api((c) =>
      c.method === "GET"
        ? json({ items: [{ date: "2026-12-20", closed: true, openTime: null, closeTime: null, closesNextDay: false, reason: null }] })
        : undefined,
    );
    renderTab({ manageable: false });

    expect(await screen.findByRole("button", { name: /Remover exceção/ })).toBeDisabled();
    for (const day of DAYS) expect(toggle(day)).toBeDisabled();
    expect(screen.getByLabelText("Noite (data de início)")).toBeDisabled();
    expect(screen.getByRole("button", { name: "Salvar horários" })).toBeDisabled();
    expect(screen.getByRole("button", { name: "Salvar exceção" })).toBeDisabled();
    expect(calls.every((c) => c.method === "GET")).toBe(true);
  });
});
