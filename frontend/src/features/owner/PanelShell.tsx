import type { ReactNode } from "react";
import { Link } from "react-router";
import { motion } from "framer-motion";
import { ArrowLeft, Store, type LucideIcon } from "lucide-react";
import { PointLogo } from "@/components/PointLogo";
import { ThemeToggle } from "@/components/ThemeToggle";
import { UserMenu } from "@/features/auth/UserMenu";

export interface PanelTab {
  id: string;
  label: string;
  icon: LucideIcon;
}

interface Props {
  children: ReactNode;
  /** Abas do point aberto (somem na lista "Meus locais"). */
  tabs?: readonly PanelTab[];
  activeTab?: string;
  onTab?: (id: string) => void;
}

const item = "relative flex min-h-11 items-center gap-2.5 rounded-full px-4 text-sm font-semibold transition-colors";

/** Indicador ativo que desliza entre os itens (um layoutId por lista). */
function ActiveBg({ id, className }: { id: string; className: string }) {
  return (
    <motion.span
      layoutId={id}
      aria-hidden
      className={`absolute inset-0 rounded-full bg-brand shadow-soft ${className}`}
      transition={{ type: "spring", stiffness: 500, damping: 38 }}
    />
  );
}

/**
 * Casca do Painel B2B: no desktop, sidebar fixa em superfície escura com a marca e a navegação;
 * no mobile, barra superior + abas horizontais. A área principal usa o canvas e é espaçada.
 */
export function PanelShell({ children, tabs, activeTab, onTab }: Props) {
  const listOn = !tabs;
  return (
    <div className="min-h-dvh md:flex">
      <aside className="hidden w-64 shrink-0 flex-col border-r border-line bg-card p-5 md:sticky md:top-0 md:flex md:h-dvh">
        <Link to="/painel" aria-label="Point — Meu Painel" className="mb-8 rounded-lg px-1">
          <PointLogo />
        </Link>
        <nav aria-label="Painel" className="flex flex-1 flex-col gap-1">
          <Link to="/painel" aria-current={listOn ? "page" : undefined} className={`${item} ${listOn ? "text-on-brand" : "text-ink hover:bg-peach-strong"}`}>
            {listOn && <ActiveBg id="panel-side-active" className="" />}
            <Store size={18} strokeWidth={1.8} aria-hidden className="relative" />
            <span className="relative">Meus locais</span>
          </Link>
          {tabs && (
            <div role="tablist" aria-label="Seções do point (menu lateral)" aria-orientation="vertical" className="flex flex-col gap-1">
              {tabs.map((t) => {
                const on = activeTab === t.id;
                return (
                  <button
                    key={t.id}
                    id={`side-tab-${t.id}`}
                    role="tab"
                    type="button"
                    aria-selected={on}
                    aria-controls={`panel-${t.id}`}
                    onClick={() => onTab?.(t.id)}
                    className={`${item} ${on ? "text-on-brand" : "text-ink hover:bg-peach-strong"}`}
                  >
                    {on && <ActiveBg id="panel-side-active" className="" />}
                    <t.icon size={18} strokeWidth={1.8} aria-hidden className="relative" />
                    <span className="relative">{t.label}</span>
                  </button>
                );
              })}
            </div>
          )}
        </nav>
        <div className="space-y-3 border-t border-line pt-4">
          <Link to="/" className="flex min-h-10 items-center gap-2 rounded-full px-4 text-sm font-semibold text-muted transition-colors hover:text-ink">
            <ArrowLeft size={16} strokeWidth={1.8} aria-hidden />
            Voltar ao Point
          </Link>
          <div className="flex items-center justify-between gap-2">
            <UserMenu />
            <ThemeToggle />
          </div>
        </div>
      </aside>

      <div className="min-w-0 flex-1 bg-canvas">
        <div className="sticky top-0 z-20 border-b border-line bg-card/90 backdrop-blur-xl md:hidden">
          <div className="flex h-14 items-center justify-between px-4">
            <Link to="/painel" aria-label="Point — Meu Painel" className="rounded-lg">
              <PointLogo size="sm" />
            </Link>
            <div className="flex items-center gap-2">
              <ThemeToggle />
              <UserMenu />
            </div>
          </div>
          <nav aria-label="Painel" className="chip-row flex gap-2 overflow-x-auto px-4 pb-3">
            <Link
              to="/painel"
              aria-current={listOn ? "page" : undefined}
              className={`${item} min-h-10 shrink-0 ${listOn ? "text-on-brand" : "bg-track text-ink"}`}
            >
              {listOn && <ActiveBg id="panel-top-active" className="" />}
              <span className="relative">Meus locais</span>
            </Link>
            {tabs && (
              <div role="tablist" aria-label="Seções do point" className="flex gap-2">
                {tabs.map((t) => {
                  const on = activeTab === t.id;
                  return (
                    <button
                      key={t.id}
                      id={`tab-${t.id}`}
                      role="tab"
                      type="button"
                      aria-selected={on}
                      aria-controls={`panel-${t.id}`}
                      onClick={() => onTab?.(t.id)}
                      className={`${item} min-h-10 shrink-0 whitespace-nowrap ${on ? "text-on-brand" : "bg-track text-ink"}`}
                    >
                      {on && <ActiveBg id="panel-top-active" className="" />}
                      <span className="relative">{t.label}</span>
                    </button>
                  );
                })}
              </div>
            )}
          </nav>
        </div>
        <main className="mx-auto max-w-3xl px-4 py-6 pb-24 md:px-8 md:py-10 md:pb-12">{children}</main>
      </div>
    </div>
  );
}
