import { Link } from "react-router";
import { motion } from "framer-motion";
import { LogIn, LogOut } from "lucide-react";
import { useAuth } from "./AuthContext";

/** Conta: "Entrar" para visitantes; pill com avatar + nome curto + sair para quem está logado. */
export function UserMenu() {
  const { user, logout } = useAuth();

  if (!user) {
    return (
      <Link
        to="/entrar"
        className="inline-flex min-h-10 items-center gap-1.5 rounded-full border border-white/20 bg-glass/90 px-4 text-sm font-bold text-ink shadow-glass backdrop-blur-md transition hover:border-brand/60 hover:shadow-glow light:border-transparent light:bg-night light:text-white light:hover:bg-night-hover light:hover:shadow-none active:scale-[0.97]"
      >
        <LogIn size={16} strokeWidth={1.8} aria-hidden />
        Entrar
      </Link>
    );
  }

  const shortName = user.name.trim().split(/\s+/)[0];
  return (
    <motion.div
      initial={{ opacity: 0 }}
      animate={{ opacity: 1 }}
      className="flex items-center gap-1 rounded-full border border-line bg-card py-1 pr-1 pl-1 shadow-soft"
    >
      <span aria-hidden className="grid size-8 place-items-center rounded-full bg-track text-sm font-semibold text-ink">
        {user.name.trim().charAt(0).toUpperCase()}
      </span>
      <span className="sr-only">Conectado como {user.name}</span>
      <span aria-hidden className="hidden max-w-24 truncate pr-1 pl-1 text-sm font-semibold text-ink min-[420px]:block">
        {shortName}
      </span>
      <button
        type="button"
        onClick={logout}
        aria-label="Sair"
        title="Sair"
        className="grid size-8 place-items-center rounded-full text-muted transition-colors hover:bg-track hover:text-ink"
      >
        <LogOut size={16} strokeWidth={1.8} aria-hidden />
      </button>
    </motion.div>
  );
}
