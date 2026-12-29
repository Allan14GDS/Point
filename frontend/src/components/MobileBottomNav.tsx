import { useEffect, useRef, useState } from "react";
import { Link, matchPath, useLocation } from "react-router";
import { AnimatePresence, motion } from "framer-motion";
import { CalendarDays, Compass, LayoutDashboard, LogOut, User, X, type LucideIcon } from "lucide-react";
import { useAuth } from "@/features/auth/AuthContext";
import type { UserRole } from "@/features/auth/types";

const ROLE_LABEL: Record<UserRole, string> = {
  USER: "Explorador",
  ESTABLISHMENT_OWNER: "Dono de estabelecimento",
  ADMIN: "Administrador",
};

/** Telas em que a barra some: o chat tem o compositor fixo na base e as de autenticação pedem foco total. */
const HIDDEN_ON = ["/estabelecimentos/:id/chat", "/entrar", "/cadastro"];
export const hidesBottomNav = (pathname: string) => HIDDEN_ON.some((p) => matchPath({ path: p, end: true }, pathname));

const tab = "relative flex min-h-14 min-w-0 flex-1 flex-col items-center justify-center gap-0.5 text-[11px] font-semibold transition active:scale-[0.97]";

function TabBody({ icon: Icon, label, active }: { icon: LucideIcon; label: string; active: boolean }) {
  return (
    <>
      {active && (
        <motion.span
          layoutId="bottom-nav-active"
          aria-hidden
          className="absolute top-0 h-0.5 w-8 rounded-full bg-brand shadow-glow light:bg-night light:shadow-none"
          transition={{ type: "spring", stiffness: 500, damping: 36 }}
        />
      )}
      <Icon size={22} strokeWidth={1.8} aria-hidden />
      <span>{label}</span>
    </>
  );
}

/** Barra de navegação inferior do mobile (< md): Início, Agenda, Painel (dono) e Conta. */
export function MobileBottomNav() {
  const { pathname } = useLocation();
  const { user, logout } = useAuth();
  const [sheet, setSheet] = useState(false);
  const closeRef = useRef<HTMLButtonElement>(null);

  // Fecha o menu ao navegar e com Esc; foca o botão de fechar ao abrir.
  useEffect(() => setSheet(false), [pathname]);
  useEffect(() => {
    if (!sheet) return;
    closeRef.current?.focus();
    const onKey = (e: KeyboardEvent) => e.key === "Escape" && setSheet(false);
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [sheet]);

  if (hidesBottomNav(pathname)) return null;

  const home = pathname === "/" || pathname.startsWith("/estabelecimentos");
  const agenda = pathname.startsWith("/agenda");
  const panel = pathname.startsWith("/painel");
  const cls = (active: boolean) => `${tab} ${active ? "text-ink" : "text-muted"}`;

  return (
    <>
      <nav
        aria-label="Navegação principal"
        className="fixed inset-x-0 bottom-0 z-40 border-t border-line bg-nav/90 backdrop-blur-xl md:hidden"
        style={{ paddingBottom: "env(safe-area-inset-bottom)" }}
      >
        <div className="mx-auto flex max-w-md items-stretch px-2">
          <Link to="/" aria-current={home ? "page" : undefined} className={cls(home)}>
            <TabBody icon={Compass} label="Início" active={home} />
          </Link>
          <Link to="/agenda" aria-current={agenda ? "page" : undefined} className={cls(agenda)}>
            <TabBody icon={CalendarDays} label="Agenda" active={agenda} />
          </Link>
          {user?.role === "ESTABLISHMENT_OWNER" && (
            <Link to="/painel" aria-current={panel ? "page" : undefined} className={cls(panel)}>
              <TabBody icon={LayoutDashboard} label="Painel" active={panel} />
            </Link>
          )}
          {user ? (
            <button type="button" aria-haspopup="dialog" aria-expanded={sheet} onClick={() => setSheet(true)} className={cls(sheet)}>
              <TabBody icon={User} label="Conta" active={sheet} />
            </button>
          ) : (
            <Link to="/entrar" state={{ from: pathname }} className={cls(false)}>
              <TabBody icon={User} label="Entrar" active={false} />
            </Link>
          )}
        </div>
      </nav>

      <AnimatePresence>
        {sheet && user && (
          <div className="fixed inset-0 z-50 md:hidden">
            <motion.button
              type="button"
              aria-label="Fechar menu da conta"
              tabIndex={-1}
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              onClick={() => setSheet(false)}
              className="absolute inset-0 bg-black/60 backdrop-blur-[2px]"
            />
            <motion.div
              role="dialog"
              aria-modal="true"
              aria-label="Minha conta"
              initial={{ y: "100%" }}
              animate={{ y: 0 }}
              exit={{ y: "100%" }}
              transition={{ type: "spring", stiffness: 420, damping: 38 }}
              className="absolute inset-x-0 bottom-0 rounded-t-3xl border-t border-line bg-raised px-5 pt-3 shadow-lift"
              style={{ paddingBottom: "calc(1.25rem + env(safe-area-inset-bottom))" }}
            >
              <span aria-hidden className="mx-auto mb-4 block h-1 w-10 rounded-full bg-line" />
              <div className="flex items-center gap-3">
                <span aria-hidden className="grid size-12 shrink-0 place-items-center rounded-full bg-brand/12 text-lg font-semibold text-hot">
                  {user.name.trim().charAt(0).toUpperCase()}
                </span>
                <div className="min-w-0 flex-1">
                  <p className="truncate text-base font-bold tracking-tight text-ink">{user.name}</p>
                  <p className="truncate text-sm text-muted">{ROLE_LABEL[user.role]}</p>
                </div>
                <button
                  ref={closeRef}
                  type="button"
                  onClick={() => setSheet(false)}
                  aria-label="Fechar"
                  className="grid size-11 shrink-0 place-items-center rounded-full bg-peach text-muted hover:text-ink"
                >
                  <X size={20} strokeWidth={1.8} aria-hidden />
                </button>
              </div>
              <button
                type="button"
                onClick={() => {
                  setSheet(false);
                  logout();
                }}
                className="mt-5 flex min-h-12 w-full items-center justify-center gap-2 rounded-full border border-line bg-card text-sm font-bold text-danger transition-colors hover:bg-danger-bg"
              >
                <LogOut size={18} strokeWidth={1.8} aria-hidden />
                Sair
              </button>
            </motion.div>
          </div>
        )}
      </AnimatePresence>
    </>
  );
}
