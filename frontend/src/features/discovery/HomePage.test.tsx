import { act, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router";
import { beforeEach, describe, expect, it, vi, type MockInstance } from "vitest";
import { AuthContext, type AuthContextValue } from "@/features/auth/AuthContext";
import { establishmentsApi } from "@/features/establishments/api";
import type { EstablishmentSummary, Page } from "@/features/establishments/types";
import { DEFAULT, setCity } from "./city";
import { HomePage } from "./HomePage";

// O fundo decorativo depende de ResizeObserver, ausente no jsdom.
vi.mock("@/components/MapBackdrop", () => ({ MapBackdrop: () => null }));

const VITORIA = { name: "Vitória", state: "ES" };

const AUTH: AuthContextValue = {
  user: null,
  token: null,
  isAuthenticated: false,
  login: vi.fn(),
  register: vi.fn(),
  logout: vi.fn(),
};

const place = (name: string, city: string): EstablishmentSummary => ({
  id: name,
  name,
  slug: name,
  category: "BAR",
  priceTier: 2,
  neighborhood: null,
  city,
  state: "ES",
  timezone: "America/Sao_Paulo",
  ambienceTags: [],
  status: {
    open: false,
    operationalDate: "2026-12-18",
    opensAt: null,
    closesAt: null,
    nextOpensAt: null,
    nextClosesAt: null,
    source: "REGULAR",
    reason: null,
  },
  checkinCount: 0,
  checkedIn: false,
  checkedInAnonymously: false,
  featuredEvent: null,
});

const page = (items: EstablishmentSummary[], hasNext = false, index = 0): Page<EstablishmentSummary> => ({
  items,
  page: index,
  size: 20,
  hasNext,
});

/** Resposta que o teste libera quando quiser. */
function deferred() {
  let resolve!: (p: Page<EstablishmentSummary>) => void;
  const promise = new Promise<Page<EstablishmentSummary>>((r) => (resolve = r));
  return { promise, resolve };
}

let list: MockInstance<typeof establishmentsApi.list>;

const renderHome = () =>
  render(
    <AuthContext.Provider value={AUTH}>
      <MemoryRouter>
        <HomePage />
      </MemoryRouter>
    </AuthContext.Provider>,
  );

/** Página pedida, cidade e UF de cada chamada. */
const requests = () => list.mock.calls.map(([p, , , f]) => [p, f?.city, f?.state]);

const card = (name: string) => screen.queryByText(name);
const moreButton = () => screen.queryByRole("button", { name: /ver mais points|carregando/i });

describe("HomePage: cidade", () => {
  beforeEach(() => {
    list = vi.spyOn(establishmentsApi, "list"); // restoreMocks desfaz a cada teste
    act(() => setCity(DEFAULT));
  });

  it("pede a lista com cidade e UF", async () => {
    list.mockResolvedValue(page([place("Bar da Praia", "Guarapari")]));
    renderHome();

    await screen.findByText("Bar da Praia");

    expect(requests()).toEqual([[0, "Guarapari", "ES"]]);
  });

  it("não envia UF quando a cidade não tem", async () => {
    act(() => setCity({ name: "Vila Velha" }));
    list.mockResolvedValue(page([]));
    renderHome();

    await screen.findByText("Ainda não há points em Vila Velha.");

    expect(list.mock.calls[0]![3]).not.toHaveProperty("state", expect.anything());
    expect(screen.getByRole("button", { name: "Voltar para Guarapari" })).toBeInTheDocument();
  });

  it("mantém a cidade no Ver mais", async () => {
    list.mockResolvedValueOnce(page([place("Um", "Guarapari")], true));
    list.mockResolvedValueOnce(page([place("Dois", "Guarapari")], false, 1));
    renderHome();

    await userEvent.click(await screen.findByRole("button", { name: "Ver mais points" }));
    await screen.findByText("Dois");

    expect(requests()).toEqual([
      [0, "Guarapari", "ES"],
      [1, "Guarapari", "ES"],
    ]);
  });

  it("ao trocar de cidade volta à página 0 e não mostra os cards da anterior", async () => {
    const next = deferred();
    list.mockResolvedValueOnce(page([place("Um", "Guarapari")], true));
    list.mockResolvedValueOnce(page([place("Dois", "Guarapari")], true, 1));
    list.mockReturnValueOnce(next.promise);
    renderHome();
    await userEvent.click(await screen.findByRole("button", { name: "Ver mais points" }));
    await screen.findByText("Dois");

    act(() => setCity(VITORIA));

    expect(card("Um")).not.toBeInTheDocument();
    expect(card("Dois")).not.toBeInTheDocument();
    expect(moreButton()).not.toBeInTheDocument();
    expect(screen.getByRole("region", { name: "Estabelecimentos" })).toHaveAttribute("aria-busy", "true");
    expect(requests().at(-1)).toEqual([0, "Vitória", "ES"]);

    await act(async () => next.resolve(page([place("Três", "Vitória")])));
    expect(card("Três")).toBeInTheDocument();
  });

  it("ignora a resposta atrasada da cidade anterior", async () => {
    const late = deferred();
    list.mockReturnValueOnce(late.promise);
    list.mockResolvedValueOnce(page([place("Novo", "Vitória")]));
    renderHome();

    act(() => setCity(VITORIA));
    await screen.findByText("Novo");
    await act(async () => late.resolve(page([place("Antigo", "Guarapari")], true)));

    expect(card("Antigo")).not.toBeInTheDocument();
    expect(card("Novo")).toBeInTheDocument();
    expect(moreButton()).not.toBeInTheDocument();
  });

  it("ignora o Ver mais atrasado da cidade anterior", async () => {
    const late = deferred();
    list.mockResolvedValueOnce(page([place("Um", "Guarapari")], true));
    list.mockReturnValueOnce(late.promise);
    list.mockResolvedValueOnce(page([place("Novo", "Vitória")]));
    renderHome();
    await userEvent.click(await screen.findByRole("button", { name: "Ver mais points" }));

    act(() => setCity(VITORIA));
    await screen.findByText("Novo");
    await act(async () => late.resolve(page([place("Antigo", "Guarapari")], true, 1)));

    expect(card("Antigo")).not.toBeInTheDocument();
    expect(moreButton()).not.toBeInTheDocument();
  });

  it("desabilita o Ver mais enquanto a primeira página recarrega", async () => {
    const reload = deferred();
    list.mockResolvedValueOnce(page([place("Um", "Guarapari")], true));
    list.mockReturnValueOnce(reload.promise);
    renderHome();
    await screen.findByText("Um");

    await userEvent.click(screen.getByRole("switch", { name: /abertos agora/i }));

    await waitFor(() => expect(list).toHaveBeenCalledTimes(2));
    expect(moreButton()).toBeDisabled();
  });
});
