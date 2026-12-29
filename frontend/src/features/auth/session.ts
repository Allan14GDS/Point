import type { AuthResponse, User } from "./types";

/**
 * Sessão persistida no localStorage para sobreviver a recarregamentos e ao app instalado (PWA).
 * Trade-off conhecido: um XSS conseguiria ler o token. Mitigações: token de vida curta, sem HTML
 * injetado (React escapa por padrão) e, no futuro, refresh token em cookie httpOnly.
 */
export interface Session {
  token: string;
  expiresAt: string;
  user: User;
}

const KEY = "point.session";

export function sessionFrom(response: AuthResponse): Session {
  return { token: response.accessToken, expiresAt: response.expiresAt, user: response.user };
}

export function isExpired(session: Session, now = Date.now()): boolean {
  // Negado de propósito: data ilegível (NaN) conta como expirada.
  return !(new Date(session.expiresAt).getTime() > now);
}

export function loadSession(): Session | null {
  try {
    const raw = localStorage.getItem(KEY);
    if (!raw) return null;
    const session = JSON.parse(raw) as Session;
    if (!session.token || !session.expiresAt || isExpired(session)) {
      localStorage.removeItem(KEY);
      return null;
    }
    return session;
  } catch {
    return null;
  }
}

export function saveSession(session: Session): void {
  try {
    localStorage.setItem(KEY, JSON.stringify(session));
  } catch {
    // storage bloqueado ou cheio: a sessão vale só em memória
  }
}

export function clearSession(): void {
  try {
    localStorage.removeItem(KEY);
  } catch {
    // storage bloqueado: a sessão em memória é encerrada mesmo assim
  }
}
