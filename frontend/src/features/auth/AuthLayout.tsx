import type { ReactNode } from "react";
import { Link } from "react-router";
import { motion } from "framer-motion";
import { ArrowLeft, Compass, PartyPopper, Sparkles } from "lucide-react";
import { MapBackdrop } from "@/components/MapBackdrop";
import { GRAIN } from "@/components/PlaceCover";
import { useTheme } from "@/lib/theme";
import { PointLogo } from "@/components/PointLogo";

const STEPS = [
  { icon: Compass, title: "Descubra", text: "Bares, restaurantes e eventos perto de você." },
  { icon: Sparkles, title: "Escolha", text: "Veja o clima de cada lugar antes de sair." },
  { icon: PartyPopper, title: "Aproveite", text: "Chat ao vivo, agenda e promoções da noite." },
];

const SUNSET_MESH = [
  "radial-gradient(60% 55% at 90% 5%, #FFB27Acc, transparent 65%)",
  "radial-gradient(70% 60% at 5% 100%, #C2410Ccc, transparent 68%)",
  "radial-gradient(45% 40% at 55% 50%, #FF8A3D99, transparent 70%)",
  "linear-gradient(150deg, #F96316, #E0520B)",
].join(", ");

/** Painel de marca (desktop): mapa noturno no escuro, laranja Point no claro, com um cartão de vidro decorativo. */
function BrandPanel() {
  const { theme } = useTheme();
  const light = theme === "light";
  return (
    <aside
      aria-hidden
      className="relative isolate hidden overflow-hidden border-l border-line bg-canvas text-white lg:flex lg:flex-col lg:justify-between lg:p-14"
      style={light ? { backgroundImage: SUNSET_MESH } : undefined}
    >
      {light ? (
        <>
          <div className="absolute inset-0 -z-10 opacity-[0.08] mix-blend-multiply" style={{ backgroundImage: GRAIN }} />
          <svg viewBox="0 0 400 400" className="absolute -right-24 -bottom-24 -z-10 size-[520px] opacity-20" focusable="false">
            <circle cx="200" cy="200" r="190" fill="none" stroke="#fff" strokeWidth="1.5" />
            <circle cx="200" cy="200" r="130" fill="none" stroke="#fff" strokeWidth="1.5" />
            <circle cx="200" cy="200" r="70" fill="#fff" opacity="0.25" />
          </svg>
        </>
      ) : (
        <MapBackdrop variant="panel" className="absolute inset-0 -z-10" />
      )}

      <p className="text-sm font-semibold tracking-wide text-white/85">Point</p>

      <div>
        <h2 className="max-w-md text-5xl leading-[1.05] font-extrabold tracking-tight">O que temos pra hoje?</h2>
        <p className="mt-4 text-xl font-medium text-white/90">Descubra. Escolha. Aproveite.</p>

        <div className="mt-10 max-w-sm rounded-3xl border border-white/10 bg-glass/80 p-5 light:border-white/25 light:bg-white/15 shadow-lift backdrop-blur-md">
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

export function AuthLayout({ title, subtitle, children }: { title: string; subtitle: string; children: ReactNode }) {
  return (
    <div className="min-h-dvh lg:grid lg:grid-cols-2">
      <div className="flex min-h-dvh flex-col bg-canvas px-5 py-5">
        <div className="mx-auto flex w-full max-w-md items-center justify-between">
          <Link
            to="/"
            className="inline-flex min-h-10 items-center gap-1.5 rounded-full pr-3 text-sm font-semibold text-muted transition-colors hover:text-ink"
          >
            <ArrowLeft size={18} strokeWidth={1.8} aria-hidden />
            Voltar
          </Link>
          <Link to="/" aria-label="Point — ir para o início" className="rounded-lg lg:hidden">
            <PointLogo size="sm" />
          </Link>
        </div>

        <main className="mx-auto flex w-full max-w-md flex-1 flex-col justify-center py-6">
          <motion.div
            initial={{ opacity: 0, y: 16 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.4, ease: "easeOut" }}
            className="rounded-3xl border border-line bg-card p-6 shadow-soft sm:p-8"
          >
            <Link to="/" aria-label="Point — ir para o início" className="mb-6 hidden rounded-lg lg:inline-block">
              <PointLogo />
            </Link>
            <h1 className="text-2xl leading-tight font-extrabold tracking-tight text-ink sm:text-3xl">{title}</h1>
            <p className="mt-1.5 text-sm text-muted">{subtitle}</p>
            <div className="mt-6">{children}</div>
          </motion.div>
        </main>
      </div>
      <BrandPanel />
    </div>
  );
}
