import { motion } from "framer-motion";
import { useAuth } from "@/features/auth/AuthContext";

export function TonightHero() {
  const { user } = useAuth();
  const firstName = user?.name.trim().split(/\s+/)[0];

  return (
    <motion.section
      aria-labelledby="hero-title"
      initial={{ opacity: 0, y: 14 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.45, ease: "easeOut" }}
      className="px-4 pt-8 pb-5"
    >
      {firstName && <p className="text-sm font-semibold text-hot">Oi, {firstName}!</p>}
      <h1 id="hero-title" className="mt-0.5 text-3xl leading-tight font-extrabold tracking-tight text-ink sm:text-5xl">
        O que temos <span className="text-brand">pra hoje?</span>
      </h1>
      <p className="mt-2 text-base text-muted sm:text-lg">Descubra a sua cidade de um jeito novo.</p>
    </motion.section>
  );
}
