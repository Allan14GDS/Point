import { afterEach, describe, expect, it, vi } from "vitest";
import { formatDateOnly, formatEventDay, formatEventRange, formatTime, formatUpcoming, todayIn } from "./format";

const SP = "America/Sao_Paulo";
const TOKYO = "Asia/Tokyo";
const HONOLULU = "Pacific/Honolulu";

/** Sexta, 18/12/2026, 23:30 em São Paulo (já sábado em UTC e em Tóquio). */
const FRIDAY_NIGHT = new Date("2026-12-18T23:30:00-03:00");

afterEach(() => {
  vi.useRealTimers();
});

describe("formatTime", () => {
  it("mostra o relógio do fuso informado, não o do aparelho", () => {
    const iso = "2026-12-18T23:30:00-03:00";
    expect(formatTime(iso, SP)).toBe("23:30");
    expect(formatTime(iso, TOKYO)).toBe("11:30");
    expect(formatTime(iso, HONOLULU)).toBe("16:30");
  });
});

describe("hoje e amanhã no fuso do local", () => {
  it.each([
    ["2026-12-18T23:45:00-03:00", "às 23:45", "Hoje"],
    ["2026-12-19T00:00:00-03:00", "amanhã às 00:00", "Amanhã"],
    ["2026-12-19T22:00:00-03:00", "amanhã às 22:00", "Amanhã"],
    ["2026-12-20T22:00:00-03:00", "dom. às 22:00", "dom., 20/12"],
  ])("%s", (iso, upcoming, day) => {
    expect(formatUpcoming(iso, SP, FRIDAY_NIGHT)).toBe(upcoming);
    expect(formatEventDay(iso, SP, FRIDAY_NIGHT)).toBe(day);
  });

  it("o mesmo instante muda de dia conforme o fuso", () => {
    const iso = "2026-12-19T01:00:00-03:00";
    expect(formatEventDay(iso, SP, FRIDAY_NIGHT)).toBe("Amanhã");
    expect(formatEventDay(iso, TOKYO, FRIDAY_NIGHT)).toBe("Hoje");
  });

  it("atravessa a virada do ano", () => {
    const now = new Date("2026-12-31T23:00:00-03:00");
    expect(formatEventDay("2027-01-01T01:00:00-03:00", SP, now)).toBe("Amanhã");
  });

  it("um horário já passado não vira 'amanhã'", () => {
    expect(formatUpcoming("2026-12-17T22:00:00-03:00", SP, FRIDAY_NIGHT)).toBe("às 22:00");
  });
});

describe("intervalo do evento", () => {
  it("com e sem término", () => {
    expect(formatEventRange("2026-12-18T22:00:00-03:00", "2026-12-19T05:00:00-03:00", SP)).toBe("22:00 – 05:00");
    expect(formatEventRange("2026-12-18T22:00:00-03:00", null, SP)).toBe("22:00");
  });
});

describe("data pura", () => {
  it.each([
    ["2026-12-18", "sex., 18/12"],
    ["2027-01-01", "sex., 01/01"],
    ["2028-02-29", "ter., 29/02"],
  ])("%s não desloca o dia", (date, label) => {
    expect(formatDateOnly(date)).toBe(label);
  });
});

describe("todayIn", () => {
  it("devolve o dia do calendário de cada fuso no mesmo instante", () => {
    vi.useFakeTimers();
    vi.setSystemTime(FRIDAY_NIGHT);

    expect(todayIn(SP)).toBe("2026-12-18");
    expect(todayIn(HONOLULU)).toBe("2026-12-18");
    expect(todayIn(TOKYO)).toBe("2026-12-19");
  });

  it("vira à meia-noite do local", () => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date("2026-12-18T23:59:59-03:00"));
    expect(todayIn(SP)).toBe("2026-12-18");

    vi.advanceTimersByTime(1000);
    expect(todayIn(SP)).toBe("2026-12-19");
  });
});
