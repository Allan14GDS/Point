import { useEffect, useState } from "react";
import { Link, useLocation } from "react-router";
import { motion } from "framer-motion";
import { CalendarDays, Compass, LayoutDashboard, MapPin } from "lucide-react";
import { useAuth } from "@/features/auth/AuthContext";
import { UserMenu } from "@/features/auth/UserMenu";
import { PointLogo } from "./PointLogo";

/** Cidade da demonstração, usada quando a página não informa a sua. */
export const DEFAULT_CITY = "Guarapari, ES";

const NAV = [
  { to: "/", label: "Início", icon: Compass, match: (p: string) => p === "/" || p.startsWith("/estabelecimentos") },
  { to: "/agenda", label: "Agenda", icon: CalendarDays, match: (p: string) => p.startsWith("/agenda") },
] as const;

/**
 * Header translúcido: marca, cidade (informativa), navegação Início/Agenda (md+), "Meu Painel" (só dono) e conta.
 * No mobile a navegação e a conta ficam na barra inferior (MobileBottomNav), então o header fica enxuto.
 */
export function AppHeader({
  city = DEFAULT_CITY,
  desktopOnly = false,
  onCityClick,
}: {
  city?: string | null;
  desktopOnly?: boolean;
  /** Na Home o selo da cidade abre o seletor; nas demais telas é só informativo. */
  onCityClick?: () => void;
}) {
  const { user } = useAuth();
  const { pathname } = useLocation();
  const [scrolled, setScrolled] = useState(() => window.scrollY > 8);
  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 8);
    onScroll();
    window.addEventListener("scroll", onScroll, { passive: true });
    return () => window.removeEventListener("scroll", onScroll);
  }, []);
  const CityTag = onCityClick ? "button" : "span";
  return (
    <header
      className={`sticky top-0 z-30 border-b transition-colors duration-300 ${
        scrolled ? "border-black/[0.04] bg-white/70 backdrop-blur-xl" : "border-transparent"
      } ${desktopOnly ? "hidden md:block" : ""}`}
    >
      <div className="mx-auto flex h-[68px] max-w-6xl items-center justify-between gap-3 px-4">
        <div className="flex min-w-0 items-center gap-3">
          <Link to="/" aria-label="Point — início" className="shrink-0 rounded-lg">
            <PointLogo />
          </Link>
          {city && (
            <CityTag
              {...(onCityClick && { type: "button" as const, onClick: onCityClick, "data-city-trigger": true })}
              className={`inline-flex min-h-8 min-w-0 items-center gap-1 rounded-full border border-line bg-white/70 px-2.5 text-xs font-semibold text-ink ${
                onCityClick ? "transition hover:bg-white active:scale-[0.97]" : ""
              }`}
            >
              <MapPin size={13} strokeWidth={2} aria-hidden className="shrink-0" />
              <span className="sr-only">{onCityClick ? "Trocar cidade, atual: " : "Cidade: "}</span>
              <span className="truncate">{city}</span>
            </CityTag>
          )}
        </div>

        <nav aria-label="Principal" className="hidden items-center gap-1 rounded-full bg-track p-1 md:flex">
          {NAV.map(({ to, label, icon: Icon, match }) => {
            const active = match(pathname);
            return (
              <Link
                key={to}
                to={to}
                aria-current={active ? "page" : undefined}
                className={`relative flex min-h-9 items-center gap-1.5 rounded-full px-4 text-sm font-semibold transition active:scale-[0.97] ${
                  active ? "text-ink" : "text-muted hover:text-ink"
                }`}
              >
                {active && (
                  <motion.span
                    layoutId="header-nav-active"
                    aria-hidden
                    className="absolute inset-0 rounded-full bg-white shadow-[0_1px_4px_rgba(28,25,23,0.12)]"
                    transition={{ type: "spring", stiffness: 500, damping: 36 }}
                  />
                )}
                <Icon size={16} strokeWidth={1.8} aria-hidden className="relative" />
                <span className="relative">{label}</span>
              </Link>
            );
          })}
        </nav>

        <div aria-label="Conta" role="group" className="hidden items-center gap-2 md:flex">
          {user?.role === "ESTABLISHMENT_OWNER" && (
            <Link
              to="/painel"
              className="inline-flex min-h-10 items-center gap-1.5 rounded-full border border-line bg-white px-3.5 text-sm font-semibold text-ink transition hover:bg-track active:scale-[0.97]"
            >
              <LayoutDashboard size={16} strokeWidth={1.8} aria-hidden />
              Meu Painel
            </Link>
          )}
          <UserMenu />
        </div>
      </div>
    </header>
  );
}
