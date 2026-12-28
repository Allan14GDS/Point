import { ApiError, NETWORK_ERROR } from "@/lib/api";

/** Traduz erros da API para mensagens de tela. */
export function authErrorMessage(err: unknown): string {
  if (err instanceof ApiError) {
    switch (err.code) {
      case "INVALID_CREDENTIALS":
        return "E-mail ou senha incorretos.";
      case "EMAIL_ALREADY_REGISTERED":
        return "Este e-mail já tem conta. Que tal entrar?";
      case "USERNAME_TAKEN":
        return "Esse nome de usuário já está em uso.";
      case NETWORK_ERROR:
        return "Sem conexão com o Point. Verifique sua internet e tente de novo.";
    }
    if (err.status === 400) return "Confira os dados informados.";
  }
  return "Algo deu errado. Tente novamente em instantes.";
}
