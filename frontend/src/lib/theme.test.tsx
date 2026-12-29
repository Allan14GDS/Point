import { act, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import indexHtml from "../../index.html?raw";
import { ThemeToggle } from "@/components/ThemeToggle";

const KEY = "point:theme";
const root = document.documentElement;

/** O tema salvo é aplicado pelo script inline do index.html, antes do React: roda o script de verdade. */
function boot() {
  const script = new DOMParser().parseFromString(indexHtml, "text/html").querySelector("script:not([src])");
  new Function(script!.textContent!)();
}

const button = () => screen.getByRole("button", { name: /ativar modo/i });

beforeEach(() => {
  delete root.dataset.theme;
  root.style.colorScheme = "";
  document.head.innerHTML = '<meta name="theme-color" content="#0A0B0F">';
});

describe("tema inicial", () => {
  it("é escuro quando não há preferência salva", () => {
    boot();
    render(<ThemeToggle />);

    expect(root.dataset.theme).toBe("dark");
    expect(button()).toHaveAccessibleName("Ativar modo claro");
  });

  it("respeita o claro já salvo", () => {
    localStorage.setItem(KEY, "light");
    boot();
    render(<ThemeToggle />);

    expect(root.dataset.theme).toBe("light");
    expect(button()).toHaveAccessibleName("Ativar modo escuro");
  });

  it("é escuro quando o storage lança erro", () => {
    vi.spyOn(Storage.prototype, "getItem").mockImplementation(() => {
      throw new Error("bloqueado");
    });
    boot();
    expect(root.dataset.theme).toBe("dark");
  });
});

describe.each(["default", "overlay"] as const)("ThemeToggle (%s)", (variant) => {
  it("alterna o tema, persiste e atualiza o rótulo", async () => {
    const user = userEvent.setup();
    boot();
    render(<ThemeToggle variant={variant} />);
    const themeColor = () => document.querySelector('meta[name="theme-color"]')!.getAttribute("content");

    await user.click(button());

    expect(root.dataset.theme).toBe("light");
    expect(localStorage.getItem(KEY)).toBe("light");
    expect(themeColor()).toBe("#FCFAF8");
    expect(button()).toHaveAccessibleName("Ativar modo escuro");

    await user.click(button());

    expect(root.dataset.theme).toBe("dark");
    expect(localStorage.getItem(KEY)).toBe("dark");
    expect(themeColor()).toBe("#0A0B0F");
    expect(button()).toHaveAccessibleName("Ativar modo claro");
  });
});

describe("robustez", () => {
  it("alterna mesmo sem conseguir gravar no storage", async () => {
    vi.spyOn(Storage.prototype, "setItem").mockImplementation(() => {
      throw new Error("bloqueado");
    });
    render(<ThemeToggle />);

    await userEvent.click(button());

    expect(root.dataset.theme).toBe("light");
    expect(button()).toHaveAccessibleName("Ativar modo escuro");
  });

  it("acompanha a troca feita em outra aba e ignora outras chaves", () => {
    render(<ThemeToggle />);
    const fromOtherTab = (key: string, newValue: string | null) =>
      act(() => void window.dispatchEvent(new StorageEvent("storage", { key, newValue })));

    fromOtherTab(KEY, "light");
    expect(root.dataset.theme).toBe("light");
    expect(button()).toHaveAccessibleName("Ativar modo escuro");

    fromOtherTab("outra-chave", "dark");
    expect(root.dataset.theme).toBe("light");

    fromOtherTab(KEY, null); // preferência removida: volta ao padrão
    expect(root.dataset.theme).toBe("dark");
  });
});
