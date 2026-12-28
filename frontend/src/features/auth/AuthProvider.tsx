import { useCallback, useEffect, useMemo, useState, type ReactNode } from "react";
import { ApiError } from "@/lib/api";
import { authApi } from "./api";
import { AuthContext, type AuthContextValue } from "./AuthContext";
import { clearSession, loadSession, saveSession, sessionFrom, type Session } from "./session";
import type { RegisterInput } from "./types";

/** Maior atraso aceito por setTimeout (~24,8 dias). */
const MAX_TIMEOUT = 2_147_483_647;

export function AuthProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<Session | null>(loadSession);

  const logout = useCallback(() => {
    clearSession();
    setSession(null);
  }, []);

  const start = useCallback((next: Session) => {
    saveSession(next);
    setSession(next);
    return next.user;
  }, []);

  // Ao abrir o app com sessão salva, atualiza os dados do usuário e descarta token revogado/inválido.
  const token = session?.token;
  useEffect(() => {
    if (!token) return;
    let cancelled = false;
    authApi
      .me(token)
      .then((user) => {
        if (cancelled) return;
        setSession((s) => {
          if (!s || s.token !== token) return s;
          const updated = { ...s, user };
          saveSession(updated);
          return updated;
        });
      })
      .catch((err) => {
        if (!cancelled && err instanceof ApiError && err.status === 401) logout();
      });
    return () => {
      cancelled = true;
    };
  }, [token, logout]);

  // Encerra a sessão quando o token expira com o app aberto.
  const expiresAt = session?.expiresAt;
  useEffect(() => {
    if (!expiresAt) return;
    const ms = new Date(expiresAt).getTime() - Date.now();
    const timer = setTimeout(logout, Math.min(Math.max(ms, 0), MAX_TIMEOUT));
    return () => clearTimeout(timer);
  }, [expiresAt, logout]);

  const value = useMemo<AuthContextValue>(
    () => ({
      user: session?.user ?? null,
      token: session?.token ?? null,
      isAuthenticated: session !== null,
      login: async (email: string, password: string) => start(sessionFrom(await authApi.login(email, password))),
      register: async (input: RegisterInput) => start(sessionFrom(await authApi.register(input))),
      logout,
    }),
    [session, start, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
