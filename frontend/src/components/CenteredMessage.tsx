import type { ReactNode } from "react";
import { Link } from "react-router";
import { motion } from "framer-motion";
import { Compass, type LucideIcon } from "lucide-react";
import { PointLogo } from "./PointLogo";

/** Tela cheia para estados terminais (não encontrado, indisponível, erro) com saída para o início. */
export function CenteredMessage({
  title,
  description,
  icon: Icon = Compass,
  children,
}: {
  title: string;
  description: string;
  icon?: LucideIcon;
  /** Ações principais (ex.: "Tentar de novo"), acima do link secundário para o início. */
  children?: ReactNode;
}) {
  return (
    <main className="mx-auto flex min-h-dvh max-w-md flex-col items-center justify-center px-5 py-10 pb-24 md:pb-10">
      <Link to="/" aria-label="Point — início" className="mb-6 rounded-lg">
        <PointLogo />
      </Link>
      <motion.div
        initial={{ opacity: 0, y: 12 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.35, ease: "easeOut" }}
        className="w-full rounded-3xl border border-line bg-card p-8 text-center shadow-soft"
      >
        <span aria-hidden className="mx-auto grid size-14 place-items-center rounded-full bg-peach text-hot">
          <Icon size={26} strokeWidth={1.8} />
        </span>
        <h1 className="mt-5 text-lg font-bold tracking-tight text-ink">{title}</h1>
        <p className="mt-1.5 text-sm text-muted">{description}</p>
        {children}
        <Link
          to="/"
          className="mt-5 inline-flex min-h-11 items-center justify-center rounded-full border border-line bg-raised px-5 text-sm font-semibold text-ink transition-colors hover:bg-peach"
        >
          Voltar para o início
        </Link>
      </motion.div>
    </main>
  );
}
