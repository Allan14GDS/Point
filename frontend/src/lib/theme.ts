import { useSyncExternalStore } from "react";

export type Theme = "dark" | "light";

/** Mantenha chave e cores iguais às do script inline do index.html (que aplica o tema antes do React). */
const KEY = "point:theme";
const THEME_COLOR: Record<Theme, string> = { dark: "#0A0B0F", light: "#FCFAF8" };

const listeners = new Set<() => void>();
const current = (): Theme => (document.documentElement.dataset.theme === "light" ? "light" : "dark");

function apply(theme: Theme) {
  document.documentElement.dataset.theme = theme;
  document.documentElement.style.colorScheme = theme;
  document.querySelector('meta[name="theme-color"]')?.setAttribute("content", THEME_COLOR[theme]);
  listeners.forEach((notify) => notify());
}

export function setTheme(theme: Theme) {
  try {
    localStorage.setItem(KEY, theme);
  } catch {
    // storage bloqueado: vale só nesta aba
  }
  apply(theme);
}

// Outra aba trocou o tema: acompanha.
window.addEventListener("storage", (e) => {
  if (e.key === KEY) apply(e.newValue === "light" ? "light" : "dark");
});

function subscribe(onChange: () => void) {
  listeners.add(onChange);
  return () => void listeners.delete(onChange);
}

export function useTheme() {
  const theme = useSyncExternalStore(subscribe, current);
  return { theme, toggleTheme: () => setTheme(theme === "dark" ? "light" : "dark") };
}
