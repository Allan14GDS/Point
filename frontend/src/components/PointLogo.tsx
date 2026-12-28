/** Marca Point: pin laranja com "P" + wordmark "point" em bold minúsculo. */
export function PointMark({ className = "size-8" }: { className?: string }) {
  return (
    <svg viewBox="0 0 32 32" className={className} aria-hidden focusable="false">
      <path
        d="M16 2C9.4 2 4.5 6.9 4.5 13.2c0 7.6 9 15.3 10.7 16.7.5.4 1.1.4 1.6 0 1.7-1.4 10.7-9.1 10.7-16.7C27.5 6.9 22.6 2 16 2Z"
        fill="#F96316"
      />
      <path
        d="M12.5 8.8h4.3a3.9 3.9 0 0 1 0 7.8h-1.9v3.6a1.1 1.1 0 0 1-2.2 0V9.9c0-.6.5-1.1 1.1-1.1Zm1.1 2.2v3.4h3.2a1.7 1.7 0 0 0 0-3.4h-3.2Z"
        fill="#fff"
      />
    </svg>
  );
}

export function PointLogo({ size = "md", className = "" }: { size?: "sm" | "md" | "lg"; className?: string }) {
  const icon = size === "lg" ? "size-10" : size === "sm" ? "size-6" : "size-8";
  const text = size === "lg" ? "text-4xl" : size === "sm" ? "text-xl" : "text-2xl";
  return (
    <span className={`inline-flex items-center gap-1.5 ${className}`}>
      <PointMark className={icon} />
      <span className={`${text} leading-none font-extrabold tracking-tight text-brand`}>point</span>
      <span className="sr-only">Point</span>
    </span>
  );
}
