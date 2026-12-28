import { apiFetch } from "@/lib/api";
import type { AuthResponse, RegisterInput, User } from "./types";

export const authApi = {
  /** 409 EMAIL_ALREADY_REGISTERED | USERNAME_TAKEN */
  register: (input: RegisterInput) =>
    apiFetch<AuthResponse>("/api/auth/register", { method: "POST", body: JSON.stringify(input) }),

  /** 401 INVALID_CREDENTIALS */
  login: (email: string, password: string) =>
    apiFetch<AuthResponse>("/api/auth/login", { method: "POST", body: JSON.stringify({ email, password }) }),

  me: (token: string) => apiFetch<User>("/api/auth/me", {}, token),
};
