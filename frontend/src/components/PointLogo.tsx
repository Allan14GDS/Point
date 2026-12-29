/** Marca Point: ícone oficial (pin "P" sobre o mapa) + wordmark "point" em bold minúsculo. */
export function PointLogo({ size = "md", className = "" }: { size?: "sm" | "md" | "lg"; className?: string }) {
  const icon = size === "lg" ? "size-10" : size === "sm" ? "size-7" : "size-8";
  const text = size === "lg" ? "text-4xl" : size === "sm" ? "text-xl" : "text-2xl";
  return (
    <span className={`inline-flex items-center gap-2 ${className}`}>
      <img
        src="/images/point-icon.webp"
        alt=""
        width={256}
        height={256}
        draggable={false}
        className={`${icon} shrink-0 rounded-[24%] ring-1 ring-white/10 light:ring-black/5 shadow-[0_0_16px_rgba(255,106,0,0.22)]`}
      />
      <span aria-hidden className={`${text} leading-none font-bold tracking-tight text-ink`}>point</span>
      <span className="sr-only">Point</span>
    </span>
  );
}
