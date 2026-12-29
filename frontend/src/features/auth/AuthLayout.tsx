import type { ReactNode } from "react";
import { Link } from "react-router";
import { motion } from "framer-motion";
import { ArrowLeft, Compass, PartyPopper, Sparkles } from "lucide-react";
import { MapBackdrop } from "@/components/MapBackdrop";
import { useTheme } from "@/lib/theme";
import { PointLogo } from "@/components/PointLogo";
import { ThemeToggle } from "@/components/ThemeToggle";

const STEPS = [
  { icon: Compass, title: "Descubra", text: "Bares, restaurantes e eventos perto de você." },
  { icon: Sparkles, title: "Escolha", text: "Veja o clima de cada lugar antes de sair." },
  { icon: PartyPopper, title: "Aproveite", text: "Chat ao vivo, agenda e promoções da noite." },
];

/** Painel de marca (desktop): mapa noturno no escuro, pôr do sol no claro, com um cartão de vidro decorativo. */
function BrandPanel() {
  const { theme } = useTheme();
  const light = theme === "light";
  return (
    <aside
      aria-hidden
      className="relative isolate hidden overflow-hidden border-l border-line bg-canvas text-white lg:flex lg:flex-col lg:justify-between lg:p-14"
    >
      {light ? (
        <>
          <img src="/images/sunset-bg.webp" alt="" draggable={false} className="absolute inset-0 -z-10 h-full w-full object-cover object-[90%_center]" />
          {/* Véu editorial: leve no topo (o céu e os coqueiros aparecem), mais fechado atrás do texto e na base. */}
          <div className="absolute inset-0 -z-10 bg-[linear-gradient(to_bottom,rgb(24_14_10/0.12)_0%,rgb(24_14_10/0.36)_26%,rgb(24_14_10/0.42)_62%,rgb(24_14_10/0.62)_100%)]" />
          <div className="absolute inset-0 -z-10 bg-[radial-gradient(ellipse_72%_34%_at_28%_38%,rgb(60_22_4/0.64),transparent_100%)]" />
        </>
      ) : (
        <MapBackdrop variant="panel" className="absolute inset-0 -z-10" />
      )}

      <p className="inline-flex items-center gap-2 self-start rounded-full border border-white/15 bg-black/40 px-3.5 py-1.5 text-sm font-semibold text-white backdrop-blur-md">
        <span className="radar relative size-2 shrink-0 rounded-full bg-brand text-brand" />
        Ao vivo na sua cidade
      </p>

      <div>
        <h2 className="max-w-md text-5xl leading-[1.05] font-extrabold tracking-tight">O que temos para hoje?</h2>
        <p className="mt-4 text-xl font-medium text-white/90">Descubra. Escolha. Aproveite.</p>

        <div className="mt-10 max-w-sm rounded-3xl border border-white/[0.10] bg-[#12151E]/75 p-5 shadow-lift backdrop-blur-xl light:border-white/20 light:bg-[#180e0a]/50">
          <ul className="space-y-4">
            {STEPS.map(({ icon: Icon, title, text }) => (
              <li key={title} className="flex items-start gap-3">
                <span className="grid size-10 shrink-0 place-items-center rounded-2xl bg-peach text-hot light:bg-white/90">
                  <Icon size={20} strokeWidth={1.8} />
                </span>
                <span>
                  <span className="block text-base leading-tight font-bold">{title}</span>
                  <span className="block text-sm text-white/85">{text}</span>
                </span>
              </li>
            ))}
          </ul>
        </div>
      </div>
      <span />
    </aside>
  );
}

/** Fundo da coluna do formulário abaixo de `lg`: mapa noturno no escuro, pôr do sol no claro. */
function MobileBackdrop() {
  const { theme } = useTheme();
  if (theme === "dark") {
    return (
      <>
        <MapBackdrop variant="auth" className="absolute inset-0 -z-10 lg:hidden" />
        <div aria-hidden className="pointer-events-none absolute inset-x-0 top-0 -z-10 h-72 bg-[radial-gradient(ellipse_70%_100%_at_50%_0%,rgb(255_138_0/0.16),transparent_100%)] lg:hidden" />
      </>
    );
  }
  return (
    <div aria-hidden className="pointer-events-none absolute inset-0 -z-10 bg-[linear-gradient(to_bottom,#FDF0E4_0%,#FDF0E4_45%,#FCFAF8_100%)] lg:hidden">
      {/* Imagem como background: em `lg:hidden` o navegador nem a baixa no desktop. */}
      <div className="h-[55%] bg-[url(/images/sunset-bg.webp)] bg-cover bg-[position:18%_top] opacity-85 [mask-image:linear-gradient(to_bottom,#000_55%,transparent_100%)]" />
    </div>
  );
}

export function AuthLayout({ title, subtitle, children }: { title: string; subtitle: string; children: ReactNode }) {
  return (
    <div className="min-h-dvh lg:grid lg:grid-cols-2">
      <div className="relative isolate flex min-h-dvh flex-col bg-canvas px-5 py-5">
        <MobileBackdrop />
        {/* Halo discreto atrás do card, para a coluna não ficar chapada ao lado do painel. */}
        <div aria-hidden className="pointer-events-none absolute inset-0 -z-10 hidden bg-[radial-gradient(ellipse_62%_55%_at_50%_52%,rgb(255_138_0/0.09),transparent_100%)] lg:block light:bg-[radial-gradient(ellipse_62%_55%_at_50%_52%,rgb(249_99_22/0.09),transparent_100%)]" />
        <div className="mx-auto flex w-full max-w-md items-center justify-between">
          <Link
            to="/"
            className="inline-flex min-h-10 items-center gap-1.5 rounded-full pr-3 text-sm font-semibold text-muted transition-colors hover:text-ink max-lg:border max-lg:border-glass-line max-lg:bg-glass/80 max-lg:pr-4 max-lg:pl-3 max-lg:text-ink max-lg:backdrop-blur-md"
          >
            <ArrowLeft size={18} strokeWidth={1.8} aria-hidden />
            Voltar
          </Link>
          <ThemeToggle />
        </div>

        <main className="mx-auto flex w-full max-w-md flex-1 flex-col justify-center py-6 max-lg:pt-4 max-lg:pb-0">
          <Link to="/" aria-label="Point — ir para o início" className="mb-4 flex items-center gap-2.5 self-center rounded-lg lg:hidden">
            <img
              src="/images/point-icon.webp"
              alt=""
              width={256}
              height={256}
              className="size-11 rounded-[24%] shadow-[0_0_24px_rgba(255,106,0,0.28)] ring-1 ring-white/10 light:ring-black/5"
            />
            <span aria-hidden className="text-3xl leading-none font-bold tracking-tight text-ink">point</span>
          </Link>
          <motion.div
            initial={{ opacity: 0, y: 16 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.4, ease: "easeOut" }}
            className="rounded-3xl border border-line bg-card p-6 shadow-soft sm:p-8 max-lg:border-white/[0.10] max-lg:bg-[#12151E]/82 max-lg:shadow-[0_20px_50px_rgba(0,0,0,0.55),inset_0_1px_0_rgba(255,255,255,0.08)] max-lg:backdrop-blur-xl max-lg:light:border-black/[0.08] max-lg:light:bg-white/88 max-lg:light:shadow-[0_16px_40px_rgba(24,24,27,0.10)] max-lg:[&_button[type=submit]]:shadow-[0_8px_24px_-4px_rgba(255,106,0,0.45)] lg:border-white/[0.10] lg:shadow-[0_24px_60px_-12px_rgba(0,0,0,0.6),inset_0_1px_0_rgba(255,255,255,0.08)] lg:light:border-black/[0.07] lg:light:shadow-[0_18px_48px_-12px_rgba(24,24,27,0.14)] lg:[&_button[type=submit]]:shadow-[0_8px_24px_-6px_rgba(255,106,0,0.45)]"
          >
            <Link to="/" aria-label="Point — ir para o início" className="mb-6 hidden rounded-lg lg:inline-block">
              <PointLogo />
            </Link>
            <h1 className="text-2xl leading-tight font-extrabold tracking-tight text-ink sm:text-3xl">{title}</h1>
            <p className="mt-1.5 text-sm text-muted">{subtitle}</p>
            <div className="mt-6">{children}</div>
          </motion.div>

          {/* Os três pilares do painel de desktop, em versão enxuta. */}
          <ul className="mt-4 grid grid-cols-3 gap-2 lg:hidden">
            {STEPS.map(({ icon: Icon, title }) => (
              <li key={title} className="flex min-h-9 items-center justify-center gap-1.5 rounded-full border border-glass-line bg-glass/80 text-xs font-semibold text-ink backdrop-blur-md">
                <Icon size={14} strokeWidth={1.8} aria-hidden className="shrink-0 text-hot" />
                {title}
              </li>
            ))}
          </ul>
        </main>
      </div>
      <BrandPanel />
    </div>
  );
}
