import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { useAuth } from "@/features/auth/AuthContext";
import type { EstablishmentDetail } from "@/features/establishments/types";
import { json, problem, stubApi } from "@/test/http";
import { CheckinPanel } from "./CheckinPanel";

vi.mock("@/features/auth/AuthContext", () => ({ useAuth: vi.fn() }));

const logout = vi.fn();
const onDone = vi.fn();

function auth(token: string | null) {
  vi.mocked(useAuth).mockReturnValue({ token, isAuthenticated: token !== null, logout } as unknown as ReturnType<typeof useAuth>);
}

const place = (overrides: Partial<EstablishmentDetail> = {}) =>
  ({
    id: "p1",
    timezone: "America/Sao_Paulo",
    status: { open: true },
    checkinCount: 0,
    checkedIn: false,
    checkedInAnonymously: false,
    ...overrides,
  }) as EstablishmentDetail;

const renderPanel = (overrides: Partial<EstablishmentDetail> = {}) =>
  render(
    <MemoryRouter>
      <CheckinPanel place={place(overrides)} onDone={onDone} />
    </MemoryRouter>,
  );

const created = () => json({ createdAt: "2026-12-18T21:00:00-03:00" }, 201);
const submit = () => screen.getByRole("button", { name: "Fazer check-in" });
const vibe = (name: string) => screen.getByRole("button", { name });

beforeEach(() => {
  logout.mockClear();
  onDone.mockClear();
  auth("t1");
});

describe("vibes", () => {
  it("permite no máximo 3 e libera ao desmarcar", async () => {
    const calls = stubApi(created);
    const user = userEvent.setup();
    renderPanel();

    for (const name of ["Animado", "Lotado", "DJ"]) await user.click(vibe(name));

    expect(vibe("Fila")).toBeDisabled();
    expect(vibe("DJ")).toBeEnabled();

    await user.click(vibe("Lotado"));
    await user.click(vibe("Fila"));
    await user.click(submit());

    expect(calls[0]?.body).toMatchObject({ vibeTags: ["animado", "dj", "fila"] });
  });
});

describe("envio", () => {
  it.each([
    ["sem digitar nada", ""],
    ["só com espaços", "   "],
  ])("omite a legenda %s", async (_, typed) => {
    const calls = stubApi(created);
    const user = userEvent.setup();
    renderPanel();

    if (typed) await user.type(screen.getByRole("textbox"), typed);
    await user.click(submit());

    expect(calls).toHaveLength(1);
    expect(calls[0]?.body).toEqual({ anonymous: false, vibeTags: [] });
  });

  it("envia identificado, com a legenda aparada e o token", async () => {
    const calls = stubApi(created);
    const user = userEvent.setup();
    renderPanel();

    await user.type(screen.getByRole("textbox"), "  banda começou  ");
    await user.click(submit());

    expect(calls[0]).toMatchObject({ method: "POST", path: "/api/establishments/p1/checkins" });
    expect(calls[0]?.body).toEqual({ anonymous: false, vibeTags: [], caption: "banda começou" });
    expect(calls[0]?.headers.get("Authorization")).toBe("Bearer t1");
    expect(onDone).toHaveBeenCalledOnce();
  });

  it("envia anônimo quando escolhido", async () => {
    const calls = stubApi(created);
    const user = userEvent.setup();
    renderPanel();

    await user.click(screen.getByRole("radio", { name: "Anônimo" }));
    expect(screen.getByText(/Ninguém vê seu nome/)).toBeInTheDocument();
    await user.click(submit());

    expect(calls[0]?.body).toMatchObject({ anonymous: true });
  });
});

describe("estados sem formulário", () => {
  it.each([
    [false, "Você está aqui nesta noite"],
    [true, "Você está aqui nesta noite (anônimo)"],
  ])("já fez check-in (anônimo: %s)", (checkedInAnonymously, text) => {
    renderPanel({ checkedIn: true, checkedInAnonymously });

    expect(screen.getByText(text)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Fazer check-in" })).not.toBeInTheDocument();
  });

  it("visitante é convidado a entrar", () => {
    auth(null);
    renderPanel();

    expect(screen.getByRole("link", { name: "Entrar para fazer check-in" })).toHaveAttribute("href", "/entrar");
  });

  it("local fechado não permite check-in", () => {
    renderPanel({ status: { open: false } as EstablishmentDetail["status"] });

    expect(screen.getByText(/O check-in abre junto com o local/)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Fazer check-in" })).not.toBeInTheDocument();
  });
});

describe("erros da API", () => {
  async function failWith(response: () => Response) {
    stubApi(response);
    renderPanel();
    await userEvent.click(submit());
  }

  it("ALREADY_CHECKED_IN só sincroniza, sem alarme", async () => {
    await failWith(() => problem(409, "ALREADY_CHECKED_IN"));

    await waitFor(() => expect(onDone).toHaveBeenCalledOnce());
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });

  it("ESTABLISHMENT_CLOSED avisa e atualiza a página", async () => {
    await failWith(() => problem(403, "ESTABLISHMENT_CLOSED"));

    expect(await screen.findByRole("alert")).toHaveTextContent("O local acabou de fechar");
    expect(onDone).toHaveBeenCalledOnce();
  });

  it("401 encerra a sessão e explica", async () => {
    await failWith(() => problem(401, "UNAUTHORIZED"));

    expect(await screen.findByRole("alert")).toHaveTextContent("Sua sessão expirou");
    expect(logout).toHaveBeenCalledOnce();
  });

  it.each([
    [() => problem(403, "SUBSCRIPTION_INACTIVE"), "não está disponível"],
    [() => problem(500, "BOOM"), "Não foi possível fazer o check-in"],
  ])("outros erros mantêm o formulário para tentar de novo", async (response, message) => {
    await failWith(response);

    expect(await screen.findByRole("alert")).toHaveTextContent(message);
    expect(submit()).toBeEnabled();
    expect(logout).not.toHaveBeenCalled();
  });
});
