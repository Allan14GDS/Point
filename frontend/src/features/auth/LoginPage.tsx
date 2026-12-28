import { useState, type FormEvent } from "react";
import { Link, Navigate, useLocation, useNavigate } from "react-router";
import { Button } from "@/components/Button";
import { PasswordField } from "@/components/PasswordField";
import { TextField } from "@/components/TextField";
import { useAuth } from "./AuthContext";
import { AuthLayout } from "./AuthLayout";
import { FormAlert } from "./FormAlert";
import { authErrorMessage } from "./messages";
import { useShake } from "./useShake";
import { hasErrors, validateLogin, type FieldErrors } from "./validation";

type LoginForm = { email: string; password: string };

/** Para onde voltar depois do login (ex.: o chat que pediu autenticação). */
export function redirectTarget(state: unknown): string {
  const from = (state as { from?: unknown } | null)?.from;
  return typeof from === "string" && from.startsWith("/") && !from.startsWith("//") ? from : "/";
}

export function LoginPage() {
  const { login, isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [form, setForm] = useState<LoginForm>({ email: "", password: "" });
  const [errors, setErrors] = useState<FieldErrors<LoginForm>>({});
  const [alert, setAlert] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [formRef, shake] = useShake<HTMLFormElement>();

  if (isAuthenticated && !submitting) return <Navigate to={redirectTarget(location.state)} replace />;

  const update = (field: keyof LoginForm) => (e: React.ChangeEvent<HTMLInputElement>) => {
    setForm((f) => ({ ...f, [field]: e.target.value }));
    if (errors[field]) setErrors((er) => ({ ...er, [field]: undefined }));
  };

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setAlert(null);
    const found = validateLogin(form);
    setErrors(found);
    if (hasErrors(found)) return shake();

    setSubmitting(true);
    try {
      await login(form.email.trim(), form.password);
      navigate(redirectTarget(location.state), { replace: true });
    } catch (err) {
      setAlert(authErrorMessage(err));
      setForm((f) => ({ ...f, password: "" }));
      shake();
      setSubmitting(false);
    }
  }

  return (
    <AuthLayout title="Bora sair hoje?" subtitle="Entre para fazer check-in e conversar no chat ao vivo dos points.">
      <form ref={formRef} onSubmit={handleSubmit} noValidate className="space-y-5">
        <FormAlert message={alert} />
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
          autoFocus
        />
        <PasswordField
          label="Senha"
          autoComplete="current-password"
          placeholder="Sua senha"
          value={form.password}
          onChange={update("password")}
          error={errors.password}
        />
        <Button type="submit" loading={submitting} className="mt-2">
          {submitting ? "Entrando…" : "Entrar"}
        </Button>
      </form>

      <p className="mt-6 text-center text-sm text-muted">
        Ainda não tem conta?{" "}
        <Link to="/cadastro" state={location.state} className="font-semibold text-hot hover:underline">
          Criar conta grátis
        </Link>
      </p>
    </AuthLayout>
  );
}
