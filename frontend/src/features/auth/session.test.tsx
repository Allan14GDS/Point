import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { json, stubApi } from "@/test/http";
import { useAuth } from "./AuthContext";
import { AuthProvider } from "./AuthProvider";
import { clearSession, isExpired, loadSession, saveSession, type Session } from "./session";
import { hasErrors, validateLogin, validateRegister } from "./validation";

const KEY = "point.session";

const user = {
  id: "u1",
  name: "Ana Souza",
  username: "ana",
  email: "ana@point.local",
  role: "USER" as const,
  instagramHandle: null,
  createdAt: "2026-01-01T00:00:00Z",
};

const session = (expiresAt = "2999-01-01T00:00:00Z"): Session => ({ token: "t1", expiresAt, user });

const blocked = () => {
  throw new Error("bloqueado");
};

describe("sessão salva", () => {
  it("volta igual quando ainda vale", () => {
    saveSession(session());
    expect(loadSession()).toEqual(session());
  });

  it("expirada é descartada e apagada", () => {
    saveSession(session("2000-01-01T00:00:00Z"));

    expect(loadSession()).toBeNull();
    expect(localStorage.getItem(KEY)).toBeNull();
  });

  it("expira no instante exato", () => {
    const s = session("2026-12-18T21:00:00Z");
    const at = Date.parse(s.expiresAt);

    expect(isExpired(s, at - 1)).toBe(false);
    expect(isExpired(s, at)).toBe(true);
  });

  it.each(["{ isso não é json", "null", "{}", JSON.stringify({ token: "t1" })])("corrompida (%s) é ignorada", (raw) => {
    localStorage.setItem(KEY, raw);
    expect(loadSession()).toBeNull();
  });

  it("com data de expiração inválida não é aceita", () => {
    saveSession(session("amanhã cedo"));

    expect(loadSession()).toBeNull();
    expect(localStorage.getItem(KEY)).toBeNull();
  });

  it("storage bloqueado não derruba ler, gravar nem apagar", () => {
    vi.spyOn(Storage.prototype, "getItem").mockImplementation(blocked);
    vi.spyOn(Storage.prototype, "setItem").mockImplementation(blocked);
    vi.spyOn(Storage.prototype, "removeItem").mockImplementation(blocked);

    expect(loadSession()).toBeNull();
    expect(() => saveSession(session())).not.toThrow();
    expect(() => clearSession()).not.toThrow();
  });
});

describe("login com storage bloqueado", () => {
  function Probe() {
    const { user: current, login, logout } = useAuth();
    return current ? (
      <button onClick={logout}>Sair de {current.name}</button>
    ) : (
      <button onClick={() => void login("ana@point.local", "point-local-123").catch(() => {})}>Entrar</button>
    );
  }

  it("mantém a sessão em memória e permite sair", async () => {
    vi.spyOn(Storage.prototype, "setItem").mockImplementation(blocked);
    vi.spyOn(Storage.prototype, "removeItem").mockImplementation(blocked);
    stubApi((call) =>
      call.path === "/api/auth/login"
        ? json({ accessToken: "t1", expiresAt: "2999-01-01T00:00:00Z", user })
        : json(user),
    );
    const actor = userEvent.setup();
    render(
      <AuthProvider>
        <Probe />
      </AuthProvider>,
    );

    await actor.click(screen.getByRole("button", { name: "Entrar" }));
    await actor.click(await screen.findByRole("button", { name: "Sair de Ana Souza" }));

    expect(screen.getByRole("button", { name: "Entrar" })).toBeInTheDocument();
  });
});

describe("validação do cadastro", () => {
  const valid = { name: "Ana", username: "ana.souza_1", email: "ana@point.local", password: "12345678" };

  it("aceita um cadastro completo", () => {
    expect(hasErrors(validateRegister(valid))).toBe(false);
  });

  it("aponta todos os campos obrigatórios", () => {
    const errors = validateRegister({ name: "  ", username: "", email: "", password: "" });
    expect(Object.keys(errors).sort()).toEqual(["email", "name", "password", "username"]);
  });

  it.each(["ab", "a".repeat(31), "ana souza", "ana-souza", "joão", "@ana"])("recusa o username %j", (username) => {
    expect(validateRegister({ ...valid, username }).username).toBeDefined();
  });

  it.each(["abc", "a".repeat(30), " ana "])("aceita o username %j", (username) => {
    expect(validateRegister({ ...valid, username }).username).toBeUndefined();
  });

  it.each(["ana", "ana@point", "ana @point.local"])("recusa o e-mail %j", (email) => {
    expect(validateRegister({ ...valid, email }).email).toBeDefined();
  });

  it.each([
    ["7 caracteres", "1234567", "Use pelo menos 8 caracteres."],
    ["72 bytes ASCII", "a".repeat(72), undefined],
    ["73 bytes ASCII", "a".repeat(73), "Senha longa demais."],
    ["36 acentuados = 72 bytes", "é".repeat(36), undefined],
    ["37 acentuados = 74 bytes", "é".repeat(37), "Senha longa demais."],
    ["19 emojis = 76 bytes", "🎉".repeat(19), "Senha longa demais."],
  ])("senha com %s", (_, password, message) => {
    expect(validateRegister({ ...valid, password }).password).toBe(message);
  });
});

describe("validação do login", () => {
  it("exige e-mail válido e senha", () => {
    expect(Object.keys(validateLogin({ email: "ana", password: "" }))).toEqual(["email", "password"]);
    expect(validateLogin({ email: " ana@point.local ", password: "x" })).toEqual({});
  });
});
