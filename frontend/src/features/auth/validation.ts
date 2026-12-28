import type { RegisterInput } from "./types";

/** Espelha as regras do backend para dar feedback antes do envio. O backend continua sendo a autoridade. */
export type FieldErrors<T> = Partial<Record<keyof T, string>>;

const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const USERNAME = /^[A-Za-z0-9_.]{3,30}$/;
const MAX_PASSWORD_BYTES = 72;

export function validateLogin(input: { email: string; password: string }) {
  const errors: FieldErrors<typeof input> = {};
  if (!EMAIL.test(input.email.trim())) errors.email = "Informe um e-mail válido.";
  if (!input.password) errors.password = "Informe sua senha.";
  return errors;
}

export function validateRegister(input: RegisterInput) {
  const errors: FieldErrors<RegisterInput> = {};
  if (!input.name.trim()) errors.name = "Como podemos te chamar?";
  if (!USERNAME.test(input.username.trim()))
    errors.username = "De 3 a 30 caracteres: letras, números, \"_\" ou \".\".";
  if (!EMAIL.test(input.email.trim())) errors.email = "Informe um e-mail válido.";
  if (input.password.length < 8) errors.password = "Use pelo menos 8 caracteres.";
  else if (new TextEncoder().encode(input.password).length > MAX_PASSWORD_BYTES)
    errors.password = "Senha longa demais.";
  return errors;
}

export const hasErrors = (errors: object) => Object.keys(errors).length > 0;
