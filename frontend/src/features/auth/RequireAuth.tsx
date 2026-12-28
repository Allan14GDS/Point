import type { ReactNode } from "react";
import { Navigate, useLocation } from "react-router";
import { Lock } from "lucide-react";
import { CenteredMessage } from "@/components/CenteredMessage";
import { useAuth } from "./AuthContext";
import type { UserRole } from "./types";

/**
 * Sem sessão: manda para /entrar lembrando a rota, para voltar a ela depois do login.
 * Com {@code roles}: quem está logado mas não tem uma delas vê uma mensagem clara (o backend também recusa com 403).
 */
export function RequireAuth({ children, roles }: { children: ReactNode; roles?: readonly UserRole[] }) {
  const { isAuthenticated, user } = useAuth();
  const location = useLocation();

  if (!isAuthenticated) {
    return <Navigate to="/entrar" replace state={{ from: location.pathname }} />;
  }
  if (roles && user && !roles.includes(user.role)) {
    return (
      <CenteredMessage icon={Lock}
        title="Área exclusiva para donos de estabelecimento."
        description="Sua conta não tem acesso ao Painel. Se você é dono de um point, fale com a gente para liberar."
      />
    );
  }
  return children;
}

/** Quem acessa o Painel B2B (o backend ainda confere a posse de cada point). */
export const PANEL_ROLES: readonly UserRole[] = ["ESTABLISHMENT_OWNER", "ADMIN"];
