import { useEffect, useState } from "react";
import { motion } from "framer-motion";
import { useAuth } from "@/features/auth/AuthContext";

const OPENINGS = ["O que temos", "Qual a boa"];
const KEY = "point.heroOpening";

/** A outra frase em relação à carga anterior nesta aba; na primeira (ou sem storage), sorteia. */
function nextOpening(): number {
  try {
    const last = sessionStorage.getItem(KEY);
    if (last !== null) return last === "0" ? 1 : 0;
  } catch {
    // storage bloqueado: sorteia abaixo
  }
  return Math.floor(Math.random() * OPENINGS.length);
}

export function TonightHero() {
  const { user } = useAuth();
  const firstName = user?.name.trim().split(/\s+/)[0];
  // Escolhida uma vez por visita: não troca no meio da leitura.
  const [opening] = useState(nextOpening);

  // Grava no efeito (não no inicializador, que o StrictMode executa duas vezes).
  useEffect(() => {
    try {
      sessionStorage.setItem(KEY, String(opening));
    } catch {
      // storage bloqueado: fica o sorteio
    }
  }, [opening]);

  return (
    <motion.section
      aria-labelledby="hero-title"
      initial={{ opacity: 0, y: 14 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.45, ease: "easeOut" }}
      className="relative px-4 pt-6 pb-5 text-center max-md:pt-2 max-md:pb-2"
    >
      {/* Halo claro (só no tema claro): mantém o texto legível sobre o céu alaranjado. */}
      <div aria-hidden className="absolute inset-0 -z-10 hidden bg-[radial-gradient(closest-side,rgb(255_255_255/0.9)_0%,rgb(255_255_255/0.65)_55%,transparent_100%)] light:block" />
      {firstName && <p className="text-sm font-semibold text-night">Oi, {firstName}!</p>}
      <h1 id="hero-title" className="mt-0.5 text-3xl leading-tight font-extrabold tracking-tight text-balance text-night sm:text-5xl">
        {OPENINGS[opening]} <span className="bg-gradient-to-r from-[#FF5500] via-[#FF7A00] to-[#FFA21A] bg-clip-text text-transparent light:bg-none light:text-hot">para hoje?</span>
      </h1>
      <p className="mx-auto mt-2 w-fit text-base font-medium text-muted max-md:mt-1 light:rounded-full light:text-neutral-800 light:max-sm:text-night light:max-sm:[text-shadow:0_0_6px_rgb(255_255_255),0_0_14px_rgb(255_255_255/0.9)] max-[359px]:text-sm sm:text-lg light:sm:text-neutral-700/90">Descubra a sua cidade de um jeito novo.</p>
    </motion.section>
  );
}
