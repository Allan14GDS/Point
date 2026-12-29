import { useState, type ReactNode } from "react";
import { act, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter, Route, Routes } from "react-router";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { AuthContext, type AuthContextValue } from "@/features/auth/AuthContext";
import { deferred, json, problem, stubApi, type Call } from "@/test/http";
import { ChatPage } from "./ChatPage";
import type { ChatMessage, ChatMessagePage } from "./types";

/** Sexta, 18/12/2026, 21:00 em São Paulo. */
const NOW = new Date("2026-12-18T21:00:00-03:00");
const CLOSES_AT = "2026-12-19T02:00:00-03:00";

const logout = vi.fn();

/** Contexto de verdade com estado: sair re-renderiza a página como no app. */
function Auth({ signedIn, children }: { signedIn: boolean; children: ReactNode }) {
  const [active, setActive] = useState(signedIn);
  const value = {
    token: active ? "t1" : null,
    user: active ? { id: "u1" } : null,
    isAuthenticated: active,
    logout: () => {
      logout();
      setActive(false);
    },
  } as unknown as AuthContextValue;
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

const message = (id: number, content = `mensagem ${id}.`): ChatMessage => ({
  id,
  content,
  author: { id: "u2", name: "Beto", username: "beto" },
  createdAt: "2026-12-18T20:00:00-03:00",
});

/** Como a API: mais recente primeiro. */
const page = (ids: number[], nextCursor: string | null = null, operationalDate = "2026-12-18"): ChatMessagePage => ({
  operationalDate,
  nextCursor,
  items: ids.map((id) => message(id)),
});

/** Backend falso com estado que o teste altera no meio do caminho. */
function backend(initial: Partial<{ open: boolean; latest: ChatMessagePage }> = {}) {
  const server = {
    open: true,
    latest: page([2, 1]),
    older: (_cursor: string): Response => json(page([])),
    send: (content: string): Response | Promise<Response> => json(message(100, content), 201),
    ...initial,
  };
  const calls = stubApi((call: Call) => {
    if (call.method === "POST") return server.send((call.body as { content: string }).content);
    if (call.path.endsWith("/chat/messages")) {
      const cursor = call.query.get("cursor");
      return cursor ? server.older(cursor) : json(server.latest);
    }
    return json({
      id: "p1",
      name: "Bar da Praia",
      timezone: "America/Sao_Paulo",
      status: {
        open: server.open,
        closesAt: server.open ? CLOSES_AT : null,
        nextOpensAt: server.open ? null : "2026-12-19T18:00:00-03:00",
      },
    });
  });
  return Object.assign(server, { calls });
}

async function renderChat({ signedIn = true } = {}) {
  const view = render(
    <Auth signedIn={signedIn}>
      <MemoryRouter initialEntries={["/estabelecimentos/p1/chat"]}>
        <Routes>
          <Route path="/estabelecimentos/:establishmentId/chat" element={<ChatPage />} />
        </Routes>
      </MemoryRouter>
    </Auth>,
  );
  await screen.findByRole("heading", { name: "Bar da Praia" });
  return view;
}

/** Voltar para a aba dispara a mesma atualização do polling, sem esperar 15s. */
const poll = () => act(async () => void document.dispatchEvent(new Event("visibilitychange")));

const field = () => screen.getByRole<HTMLTextAreaElement>("textbox", { name: "Mensagem" });
const sendButton = () => screen.getByRole("button", { name: /enviar mensagem|enviando/i });
const contents = () => screen.queryAllByRole("listitem").map((li) => /mensagem \d+(?=\.)/.exec(li.textContent!)?.[0]);
const posts = (calls: Call[]) => calls.filter((c) => c.method === "POST");

beforeEach(() => {
  // O jsdom não faz layout: nem ResizeObserver nem scrollTo existem. Só o chat precisa deles.
  vi.stubGlobal(
    "ResizeObserver",
    class {
      observe() {}
      disconnect() {}
    },
  );
  Element.prototype.scrollTo = () => {};
  vi.useFakeTimers({ toFake: ["Date"] });
  vi.setSystemTime(NOW);
  logout.mockClear();
});

afterEach(() => {
  delete (Element.prototype as Partial<Element>).scrollTo;
  vi.useRealTimers();
});

describe("envio", () => {
  it("envia o texto aparado, mostra a mensagem e limpa o campo", async () => {
    const server = backend();
    const user = userEvent.setup();
    await renderChat();

    await user.type(field(), "  casa cheia  {Enter}");

    expect(await screen.findByText("casa cheia")).toBeInTheDocument();
    expect(posts(server.calls)[0]?.body).toEqual({ content: "casa cheia" });
    expect(field()).toHaveValue("");
  });

  it("não envia vazio; Shift+Enter quebra linha", async () => {
    const server = backend();
    const user = userEvent.setup();
    await renderChat();

    await user.type(field(), "   {Enter}");
    expect(sendButton()).toBeDisabled();
    await user.clear(field());
    await user.type(field(), "a{Shift>}{Enter}{/Shift}b");

    expect(field()).toHaveValue("a\nb");
    expect(posts(server.calls)).toHaveLength(0);
  });

  it("durante o envio, trava o campo para nada digitado ser apagado depois", async () => {
    const server = backend();
    const reply = deferred<Response>();
    server.send = () => reply.promise;
    const user = userEvent.setup();
    await renderChat();

    await user.type(field(), "primeira{Enter}");
    await user.type(field(), " e mais{Enter}");

    expect.soft(field()).toHaveValue("primeira");
    expect.soft(field()).toHaveAttribute("readonly");
    expect(posts(server.calls)).toHaveLength(1);

    await act(async () => reply.resolve(json(message(100, "primeira"), 201)));

    expect(field()).toHaveValue("");
    expect(field()).not.toHaveAttribute("readonly");
  });

  it("falha de envio mantém o rascunho e o erro some ao editar", async () => {
    const server = backend();
    server.send = () => problem(500, "BOOM");
    const user = userEvent.setup();
    await renderChat();

    await user.type(field(), "oi{Enter}");

    expect(await screen.findByRole("alert")).toHaveTextContent("Não foi possível enviar agora");
    expect(field()).toHaveValue("oi");

    await user.type(field(), "!");
    await waitFor(() => expect(screen.queryByRole("alert")).not.toBeInTheDocument());
  });
});

describe("bloqueios", () => {
  it("local fechado: histórico legível, sem campo, com a próxima abertura", async () => {
    backend({ open: false });
    await renderChat();

    expect(screen.getByText("Chat encerrado")).toBeInTheDocument();
    expect(screen.getByText(/liberadas quando o local abrir, amanhã às 18:00/)).toBeInTheDocument();
    expect(contents()).toEqual(["mensagem 1", "mensagem 2"]);
    expect(screen.queryByRole("textbox")).not.toBeInTheDocument();
  });

  it("CHAT_CLOSED: avisa que não foi enviada e preserva o rascunho até reabrir", async () => {
    const server = backend();
    server.send = () => {
      server.open = false;
      return problem(403, "CHAT_CLOSED");
    };
    const user = userEvent.setup();
    await renderChat();

    await user.type(field(), "última rodada{Enter}");

    expect(await screen.findByText("Chat encerrado")).toBeInTheDocument();
    expect(screen.getByRole("alert")).toHaveTextContent("sua mensagem não foi enviada");
    expect(screen.getAllByRole("alert")).toHaveLength(1);
    expect(field()).toHaveValue("última rodada");
    expect(field()).toHaveAttribute("readonly");
    expect(sendButton()).toBeDisabled();

    server.open = true;
    await poll();

    expect(screen.queryByText("Chat encerrado")).not.toBeInTheDocument();
    expect(field()).toHaveValue("última rodada");
    expect(field()).not.toHaveAttribute("readonly");
    expect(sendButton()).toBeEnabled();
  });

  it("fechamento pelo relógio também não apaga o que estava sendo escrito", async () => {
    const server = backend();
    const user = userEvent.setup();
    await renderChat();
    await user.type(field(), "quase");

    server.open = false;
    await poll();

    expect(screen.getByText("Chat encerrado")).toBeInTheDocument();
    expect(field()).toHaveValue("quase");
    expect(sendButton()).toBeDisabled();
  });

  it("visitante lê, mas é convidado a entrar", async () => {
    backend();
    await renderChat({ signedIn: false });

    expect(contents()).toHaveLength(2);
    expect(screen.queryByRole("textbox")).not.toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Entrar para participar" })).toHaveAttribute("href", "/entrar");
  });

  it("401 no envio encerra a sessão e oferece entrar", async () => {
    const server = backend();
    server.send = () => problem(401, "UNAUTHORIZED");
    const user = userEvent.setup();
    await renderChat();

    await user.type(field(), "oi{Enter}");

    expect(await screen.findByRole("link", { name: "Entrar para participar" })).toBeInTheDocument();
    expect(logout).toHaveBeenCalledOnce();
  });
});

describe("atualização das mensagens", () => {
  it("junta as novas sem duplicar, em ordem cronológica", async () => {
    const server = backend();
    await renderChat();

    server.latest = page([4, 3, 2]);
    await poll();
    await poll();

    expect(contents()).toEqual(["mensagem 1", "mensagem 2", "mensagem 3", "mensagem 4"]);
  });

  it("com um buraco entre páginas, recomeça pela mais recente", async () => {
    const server = backend();
    await renderChat();

    server.latest = page([51, 50], "50");
    await poll();

    expect(contents()).toEqual(["mensagem 50", "mensagem 51"]);
    expect(screen.getByRole("button", { name: "Carregar anteriores" })).toBeInTheDocument();
  });

  it("virando a noite operacional, troca a sala", async () => {
    const server = backend();
    await renderChat();

    server.latest = page([9], null, "2026-12-19");
    await poll();

    expect(contents()).toEqual(["mensagem 9"]);
  });
});

describe("paginação por cursor", () => {
  const older = () => screen.getByRole("button", { name: "Carregar anteriores" });

  it("pede a mesma noite a partir do cursor e junta no topo", async () => {
    const server = backend({ latest: page([4, 3], "3") });
    server.older = () => json(page([3, 2, 1]));
    const user = userEvent.setup();
    await renderChat();

    await user.click(older());

    expect(contents()).toEqual(["mensagem 1", "mensagem 2", "mensagem 3", "mensagem 4"]);
    const query = server.calls.at(-1)!.query;
    expect(Object.fromEntries(query)).toEqual({ cursor: "3", date: "2026-12-18", size: "30" });
    expect(screen.queryByRole("button", { name: "Carregar anteriores" })).not.toBeInTheDocument();
  });

  it("em caso de erro, avisa e deixa tentar de novo", async () => {
    const server = backend({ latest: page([4, 3], "3") });
    server.older = () => problem(500, "BOOM");
    const user = userEvent.setup();
    await renderChat();

    await user.click(older());

    expect(screen.getByRole("alert")).toHaveTextContent("Não deu para carregar");
    expect(older()).toBeEnabled();
    expect(contents()).toEqual(["mensagem 3", "mensagem 4"]);
  });
});

describe("falhas na abertura", () => {
  it.each([
    [() => problem(403, "SUBSCRIPTION_INACTIVE"), "Esse point não está disponível no momento."],
    [() => problem(404, "ESTABLISHMENT_NOT_FOUND"), "Esse point não existe mais."],
    [() => problem(500, "BOOM"), "Não deu para abrir o chat."],
  ])("mostra a tela certa", async (response, title) => {
    stubApi(response);
    render(
      <Auth signedIn>
        <MemoryRouter>
          <ChatPage />
        </MemoryRouter>
      </Auth>,
    );

    expect(await screen.findByRole("heading", { name: title })).toBeInTheDocument();
  });
});
