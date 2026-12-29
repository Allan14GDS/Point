import { StrictMode } from "react";
import { render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { useAuth } from "@/features/auth/AuthContext";
import { TonightHero } from "./TonightHero";

vi.mock("@/features/auth/AuthContext", () => ({ useAuth: vi.fn() }));

const WE_HAVE = "O que temos para hoje?";
const WHAT_IS_GOOD = "Qual a boa para hoje?";

/** Uma visita: monta, lê a headline e desmonta. StrictMode como no app. */
function visit(): string {
  const view = render(
    <StrictMode>
      <TonightHero />
    </StrictMode>,
  );
  const headline = screen.getByRole("heading", { level: 1 }).textContent!;
  view.unmount();
  return headline;
}

beforeEach(() => {
  vi.mocked(useAuth).mockReturnValue({ user: null } as ReturnType<typeof useAuth>);
  vi.spyOn(Math, "random").mockReturnValue(0);
});

describe("TonightHero", () => {
  it("mostra a headline e o subtítulo", () => {
    render(<TonightHero />);

    expect(screen.getByRole("heading", { level: 1 })).toHaveTextContent(WE_HAVE);
    expect(screen.getByText("Descubra a sua cidade de um jeito novo.")).toBeInTheDocument();
  });

  it("sorteia a segunda frase na primeira visita, conforme o acaso", () => {
    vi.mocked(Math.random).mockReturnValue(0.99);
    expect(visit()).toBe(WHAT_IS_GOOD);
  });

  it("alterna a frase em visitas consecutivas", () => {
    expect([visit(), visit(), visit()]).toEqual([WE_HAVE, WHAT_IS_GOOD, WE_HAVE]);
  });

  it("continua funcionando quando o sessionStorage lança erro", () => {
    const blocked = () => {
      throw new Error("bloqueado");
    };
    vi.spyOn(Storage.prototype, "getItem").mockImplementation(blocked);
    vi.spyOn(Storage.prototype, "setItem").mockImplementation(blocked);

    expect([visit(), visit()]).toEqual([WE_HAVE, WE_HAVE]);
  });

  it("cumprimenta o usuário logado pelo primeiro nome", () => {
    vi.mocked(useAuth).mockReturnValue({ user: { name: "  Ana Souza " } } as ReturnType<typeof useAuth>);
    render(<TonightHero />);

    expect(screen.getByText("Oi, Ana!")).toBeInTheDocument();
  });
});
