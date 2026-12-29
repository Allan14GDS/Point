/**
 * Fundo atmosférico do tema escuro, inspirado na base da logo: malha urbana em perspectiva, rotas laranja
 * luminosas, hotspots pulsando nos cruzamentos e um halo âmbar. Só CSS/SVG, sem imagens.
 */
const STREETS_X = [-520, -330, -170, -40, 90, 210, 320, 410, 500, 590, 680, 790, 910, 1040, 1170, 1330, 1520];
const STREETS_Y = [8, 34, 66, 106, 156, 218, 296, 392];

/** Cruzamento entre a rua `street` (que converge ao horizonte) e a transversal `row`, para os hotspots caírem nele. */
function crossing(street: number, row: number) {
  const bottom = STREETS_X[street]!;
  const top = 500 + (bottom - 500) * 0.32;
  const y = STREETS_Y[row]!;
  const [y0, yc, y1] = [y + (row % 2 ? 6 : 0), y - 10, y + (row % 3) * 5];
  let cy = y;
  let cx = top;
  for (let i = 0; i < 4; i++) {
    cx = top + ((bottom - top) * cy) / 400;
    const t = (cx + 20) / 1040;
    cy = (1 - t) ** 2 * y0 + 2 * t * (1 - t) * yc + t ** 2 * y1;
  }
  return { x: cx, y: cy };
}

/** Poucos e afastados do centro (onde ficam título e busca). `delay` dessincroniza os pulsos. */
const HOTSPOTS = [
  { ...crossing(2, 4), delay: 0 },
  { ...crossing(4, 5), delay: 1.6 },
  { ...crossing(12, 4), delay: 3.1 },
  { ...crossing(14, 2), delay: 2.3 },
  { ...crossing(10, 5), delay: 0.9 },
];

const ROUTES = [
  "M-20 244C150 226 250 180 410 174S600 110 640 0",
  "M1020 252C870 238 790 184 660 174S560 90 585 0",
  "M236 400C300 306 470 300 500 232S420 140 300 130S120 96 60 20",
  "M1020 344C900 300 800 330 720 270S700 170 790 130S900 60 960 24",
];

export function MapBackdrop({ className = "" }: { className?: string }) {
  return (
    <div aria-hidden className={`pointer-events-none overflow-hidden ${className}`}>
      {/* Halo atrás do título e da busca: núcleo concentrado, para não virar um véu marrom. */}
      <div className="absolute inset-0 bg-[radial-gradient(ellipse_34%_28%_at_50%_30%,rgb(255_122_0/0.3),transparent_100%),radial-gradient(ellipse_70%_52%_at_50%_24%,rgb(255_90_0/0.15),transparent_100%)]" />
      {/* Máscara externa dissolve no canvas; a interna realça o centro e esmaece as laterais. */}
      <div className="absolute inset-0 [mask-image:linear-gradient(to_bottom,transparent_2%,#000_24%,#000_68%,transparent_100%)]">
        <svg
          focusable="false"
          viewBox="0 0 1000 400"
          preserveAspectRatio="xMidYMid slice"
          className="absolute inset-0 size-full [mask-image:radial-gradient(ellipse_80%_90%_at_50%_45%,#000_50%,transparent_100%)]"
        >
          <g fill="none" stroke="rgb(255 255 255 / 0.11)" strokeWidth="1">
            {STREETS_X.map((x) => (
              <path key={x} d={`M${500 + (x - 500) * 0.32} 0L${x} 400`} />
            ))}
            {STREETS_Y.map((y, i) => (
              <path key={y} d={`M-20 ${y + (i % 2 ? 6 : 0)}Q500 ${y - 10} 1020 ${y + (i % 3) * 5}`} />
            ))}
          </g>
          <g fill="none" stroke="#ff7a14" strokeLinecap="round" strokeWidth="1.6" opacity="0.6" className="[filter:drop-shadow(0_0_5px_rgb(255_106_0/0.9))]">
            {ROUTES.map((d) => (
              <path key={d} d={d} />
            ))}
          </g>
        </svg>
        {/* Camada própria: a animação não obriga o navegador a repintar o drop-shadow das rotas. */}
        <svg focusable="false" viewBox="0 0 1000 400" preserveAspectRatio="xMidYMid slice" className="absolute inset-0 size-full">
          {HOTSPOTS.map(({ x, y, delay }) => (
            <g key={delay} fill="none" stroke="#ff8a1f">
              <ellipse className="hotspot-ring" style={{ animationDelay: `${delay}s` }} cx={x} cy={y} rx="12" ry="4.5" strokeWidth="1.2" />
              <ellipse cx={x} cy={y} rx="9" ry="3.4" strokeWidth="1.2" opacity="0.75" />
              <circle cx={x} cy={y} r="1.8" fill="#ffd29a" stroke="none" />
            </g>
          ))}
        </svg>
      </div>
    </div>
  );
}
