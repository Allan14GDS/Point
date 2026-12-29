import "@testing-library/jest-dom/vitest";
import { cleanup } from "@testing-library/react";
import { MotionGlobalConfig } from "framer-motion";
import { afterEach, beforeEach, vi } from "vitest";

// Animações terminam na hora: saídas do AnimatePresence não dependem de tempo real.
MotionGlobalConfig.skipAnimations = true;

// Ausente no jsdom; o SearchPill consulta já na carga do módulo.
window.matchMedia ??= (query: string): MediaQueryList => ({
  matches: false,
  media: query,
  onchange: null,
  addEventListener: () => {},
  removeEventListener: () => {},
  addListener: () => {},
  removeListener: () => {},
  dispatchEvent: () => false,
});

beforeEach(() => {
  // Teste unitário não toca a rede: qualquer fetch acidental falha alto.
  vi.stubGlobal("fetch", () => Promise.reject(new Error("fetch não permitido em teste unitário")));
});

afterEach(() => {
  cleanup();
  localStorage.clear();
  sessionStorage.clear();
});
