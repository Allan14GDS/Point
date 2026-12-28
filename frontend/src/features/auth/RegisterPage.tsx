import { useState, type FormEvent } from "react";
import { Link, Navigate, useLocation, useNavigate } from "react-router";
import { ApiError } from "@/lib/api";
import { Button } from "@/components/Button";
import { PasswordField } from "@/components/PasswordField";
import { TextField } from "@/components/TextField";
import { useAuth } from "./AuthContext";
import { AuthLayout } from "./AuthLayout";
import { FormAlert } from "./FormAlert";
import { redirectTarget } from "./LoginPage";
import { authErrorMessage } from "./messages";
import type { RegisterInput } from "./types";
import { useShake } from "./useShake";
import { hasErrors, validateRegister, type FieldErrors } from "./validation";

export function RegisterPage() {
  const { register, isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [form, setForm] = useState<RegisterInput>({ name: "", username: "", email: "", password: "" });
  const [errors, setErrors] = useState<FieldErrors<RegisterInput>>({});
  const [alert, setAlert] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [formRef, shake] = useShake<HTMLFormElement>();

  if (isAuthenticated && !submitting) return <Navigate to={redirectTarget(location.state)} replace />;

  const update = (field: keyof RegisterInput) => (e: React.ChangeEvent<HTMLInputElement>) => {
    setForm((f) => ({ ...f, [field]: e.target.value }));
    if (errors[field]) setErrors((er) => ({ ...er, [field]: undefined }));
  };

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setAlert(null);
    const found = validateRegister(form);
    setErrors(found);
    if (hasErrors(found)) return shake();

    setSubmitting(true);
    try {
      await register({
        name: form.name.trim(),
        username: form.username.trim().toLowerCase(),
        email: form.email.trim(),
        password: form.password,
      });
      navigate(redirectTarget(location.state), { replace: true });
    } catch (err) {
      // Conflitos apontam para o campo; o resto vira alerta geral.
      if (err instanceof ApiError && err.code === "USERNAME_TAKEN") {
        setErrors({ username: authErrorMessage(err) });
      } else if (err instanceof ApiError && err.code === "EMAIL_ALREADY_REGISTERED") {
        setErrors({ email: authErrorMessage(err) });
      } else {
        setAlert(authErrorMessage(err));
      }
      shake();
      setSubmitting(false);
    }
  }

  return (
    <AuthLayout title="Crie sua conta" subtitle="Descubra o que está rolando hoje perto de você.">
      <form ref={formRef} onSubmit={handleSubmit} noValidate className="space-y-5">
        <FormAlert message={alert} />
        <TextField
          label="Nome"
          autoComplete="name"
          placeholder="Como te chamam"
          value={form.name}
          onChange={update("name")}
          error={errors.name}
          autoFocus
        />
        <TextField
          label="Nome de usuário"
          autoComplete="username"
          autoCapitalize="none"
          spellCheck={false}
          placeholder="ex.: ana.souza"
          value={form.username}
          onChange={update("username")}
          error={errors.username}
        />
        <TextField
          label="E-mail"
          type="email"
          inputMode="email"
          autoComplete="email"
          autoCapitalize="none"
          spellCheck={false}
          placeholder="voce@exemplo.com"
          value={form.email}
          onChange={update("email")}
          error={errors.email}
        />
        <PasswordField
          label="Senha"
          autoComplete="new-password"
          placeholder="Mínimo de 8 caracteres"
          value={form.password}
          onChange={update("password")}
          error={errors.password}
        />
        <Button type="submit" loading={submitting} className="mt-2">
          {submitting ? "Criando conta…" : "Criar conta"}
        </Button>
      </form>

      <p className="mt-6 text-center text-sm text-muted">
        Já tem conta?{" "}
        <Link to="/entrar" state={location.state} className="font-semibold text-hot hover:underline">
          Entrar
        </Link>
      </p>
    </AuthLayout>
  );
}
