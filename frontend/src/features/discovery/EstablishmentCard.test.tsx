import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { EstablishmentSummary, FeaturedEvent } from "@/features/establishments/types";
import { EstablishmentCard } from "./EstablishmentCard";

/** Sexta, 18/12/2026, 21:00 em São Paulo. */
const NOW = new Date("2026-12-18T21:00:00-03:00");

const OPEN: EstablishmentSummary["status"] = {
  open: true,
  operationalDate: "2026-12-18",
  opensAt: "2026-12-18T18:00:00-03:00",
  closesAt: "2026-12-19T02:00:00-03:00",
  nextOpensAt: null,
  nextClosesAt: null,
  source: "REGULAR",
  reason: null,
};

const CLOSED: EstablishmentSummary["status"] = {
  ...OPEN,
  open: false,
  opensAt: null,
  closesAt: null,
  nextOpensAt: "2026-12-19T09:00:00-03:00",
};

const place = (overrides: Partial<EstablishmentSummary> = {}): EstablishmentSummary => ({
  id: "p1",
  name: "Bar da Praia",
  slug: "bar-da-praia",
  category: "BAR",
  priceTier: 2,
  neighborhood: "Praia do Morro",
  city: "Guarapari",
  state: "ES",
  timezone: "America/Sao_Paulo",
  ambienceTags: [],
  status: OPEN,
  checkinCount: 0,
  checkedIn: false,
  checkedInAnonymously: false,
  featuredEvent: null,
  ...overrides,
});

const event = (startsAt: string): FeaturedEvent => ({
  id: "e1",
  title: "DJ Areia",
  type: "LINEUP",
  startsAt,
  endsAt: null,
});

const renderCard = (overrides: Partial<EstablishmentSummary> = {}) =>
  render(
    <MemoryRouter>
      <ul>
        <EstablishmentCard place={place(overrides)} trending={false} index={0} />
      </ul>
    </MemoryRouter>,
  );

/** A frase é quebrada em vários nós: compara o texto do parágrafo inteiro. */
const paragraph = (text: string | RegExp) =>
  screen.queryByText((_, el) => {
    if (el?.tagName !== "P") return false;
    const content = el.textContent ?? "";
    return typeof text === "string" ? content === text : text.test(content);
  });

beforeEach(() => {
  vi.useFakeTimers({ toFake: ["Date"] });
  vi.setSystemTime(NOW);
});

afterEach(() => {
  vi.useRealTimers();
});

describe("check-ins de hoje", () => {
  it.each([
    [0, "Seja o primeiro a fazer check-in hoje"],
    [1, "1 pessoa fez check-in aqui hoje!"],
    [9, "9 pessoas fizeram check-in aqui hoje!"],
  ])("com %i", (checkinCount, phrase) => {
    renderCard({ checkinCount });
    expect(paragraph(phrase)).toBeInTheDocument();
  });

  it("marca que o usuário está no local sem esconder a contagem", () => {
    renderCard({ checkinCount: 9, checkedIn: true });

    expect(screen.getByText("Você está aqui")).toBeInTheDocument();
    expect(paragraph("9 pessoas fizeram check-in aqui hoje!")).toBeInTheDocument();
  });

  it("não marca presença de quem não fez check-in", () => {
    renderCard({ checkinCount: 9 });
    expect(screen.queryByText("Você está aqui")).not.toBeInTheDocument();
  });
});

describe("local fechado", () => {
  it("mostra quando abre e nenhum sinal de movimento", () => {
    renderCard({ status: CLOSED, checkinCount: 9 });

    expect(screen.getByText("Abre amanhã às 09:00")).toBeInTheDocument();
    expect(screen.queryByText(/movimento|tranquilo agora|sem dados/i)).not.toBeInTheDocument();
    expect(paragraph(/check-in/)).not.toBeInTheDocument();
  });

  it("sem próxima abertura, só avisa que está fechado", () => {
    renderCard({ status: { ...CLOSED, nextOpensAt: null } });
    expect(screen.getByText("Fechado no momento")).toBeInTheDocument();
  });
});

describe("evento em destaque", () => {
  it("em andamento: 'Rolando agora' com a atração", () => {
    renderCard({ featuredEvent: event("2026-12-18T20:00:00-03:00") });

    expect(screen.getByText("Rolando agora")).toBeInTheDocument();
    expect(screen.getByText("DJ Areia")).toBeInTheDocument();
  });

  it("mais tarde hoje: horário no fuso do local", () => {
    renderCard({ featuredEvent: event("2026-12-18T23:30:00-03:00") });

    expect(screen.getByText("Hoje às 23:30")).toBeInTheDocument();
    expect(screen.queryByText("Rolando agora")).not.toBeInTheDocument();
  });

  it("em outro dia: não aparece no card", () => {
    renderCard({ featuredEvent: event("2026-12-19T20:00:00-03:00") });
    expect(screen.queryByText("DJ Areia")).not.toBeInTheDocument();
  });
});

describe("faixa de preço", () => {
  it.each([
    [1, "$", "$$"],
    [2, "$$", "$"],
    [3, "$$$", ""],
  ] as const)("nível %i", (priceTier, filled, rest) => {
    renderCard({ priceTier });

    const label = screen.getByText(`Faixa de preço ${priceTier} de 3`);
    const [active, dimmed] = [...label.parentElement!.querySelectorAll("[aria-hidden]")];
    expect(active?.textContent).toBe(filled);
    expect(dimmed?.textContent).toBe(rest);
  });
});

it("o card leva à página do point", () => {
  renderCard();
  expect(screen.getByRole("link")).toHaveAttribute("href", "/estabelecimentos/p1");
});
