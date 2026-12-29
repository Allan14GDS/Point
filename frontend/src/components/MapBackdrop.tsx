import { useId, useLayoutEffect, useMemo, useRef, useState } from "react";

/**
 * Fundo do tema escuro: um recorte de cidade isométrica (ruas, quarteirões, prédios e Points) em SVG puro.
 *
 * A cena é gerada em pixels a partir do tamanho do contêiner, e não de um viewBox fixo: assim os prédios altos
 * e os Points ficam nas bordas em qualquer largura (um viewBox "slice" cortaria as laterais no celular).
 * Tudo é determinístico: a mesma largura/altura sempre desenha a mesma cidade.
 */

const ANGLE = (28 * Math.PI) / 180;
const COS = Math.cos(ANGLE);
const SIN = Math.sin(ANGLE);

/** Padrão que se repete na malha; a rua de 34 é a avenida principal. */
const BLOCKS = [136, 112, 152, 122];
const STREETS = [15, 34, 15, 18];
const GRID_RANGE = 16;

const ROOF = ["#1e2330", "#252c3b", "#2e374a"] as const;
const LEFT = ["#181d28", "#1c2230", "#1f2534"] as const;
const RIGHT = ["#11151e", "#131722", "#151924"] as const;

/** hero: Home. panel: lateral do login no desktop. auth: tela inteira de login/cadastro no celular e tablet. */
type Variant = "hero" | "panel" | "auth";

/** Abaixo disso as margens ao lado do conteúdo são estreitas demais para "encaixar no cruzamento mais próximo". */
const COMPACT = 1100;

/** Onde a cidade fica baixa e escurecida (atrás do texto) e onde os Points tentam pousar; frações de largura/altura. */
function layoutFor(variant: Variant, width: number) {
  if (variant === "panel") {
    return {
      calm: { cx: 0.38, cy: 0.52, rx: 0.5, ry: 0.34 },
      points: [[0.8, 0.12], [0.9, 0.36], [0.2, 0.14], [0.86, 0.66], [0.72, 0.86], [0.22, 0.87]],
    };
  }
  if (variant === "auth") {
    // O par de cima é calculado em `buildCity`; estes dois aparecem abaixo do card em telas altas.
    return { calm: { cx: 0.5, cy: 0.55, rx: 0.5, ry: 0.3 }, points: [[0.12, 0.94], [0.88, 0.92]] };
  }
  if (width < COMPACT) {
    // Em telas estreitas os dois Points são calculados em `buildCity`: só há espaço livre nas margens.
    return { calm: { cx: 0.5, cy: 0.46, rx: 0.4, ry: 0.36 }, points: [] };
  }
  return {
    calm: { cx: 0.5, cy: 0.42, rx: 0.33, ry: 0.46 },
    points: [[0.08, 0.3], [0.13, 0.5], [0.09, 0.69], [0.92, 0.28], [0.87, 0.5], [0.93, 0.68], [0.22, 0.2], [0.79, 0.19]],
  };
}

/** Pseudoaleatório estável por quarteirão. */
function hash(i: number, j: number, n: number) {
  const v = Math.sin(i * 127.1 + j * 311.7 + n * 74.7) * 43758.5453;
  return v - Math.floor(v);
}

/** Faixa `index` da malha: onde a rua começa, sua largura e o quarteirão que vem depois dela. */
function lane(index: number, k: number) {
  const n = BLOCKS.length;
  const period = BLOCKS.reduce((sum, b, i) => sum + b + STREETS[i]!, 0);
  const rest = ((index % n) + n) % n;
  let offset = Math.floor(index / n) * period;
  for (let i = 0; i < rest; i++) offset += BLOCKS[i]! + STREETS[i]!;
  const street = STREETS[rest]!;
  return { streetMid: (offset + street / 2) * k, start: (offset + street) * k, size: BLOCKS[rest]! * k };
}

interface Box {
  x: number;
  y: number;
  w: number;
  d: number;
  h: number;
}

type Pt = readonly [number, number];

function buildCity(width: number, height: number, variant: Variant) {
  const compact = variant === "auth" || (variant === "hero" && width < COMPACT);
  const mobile = variant === "hero" && width < 768;
  // Em telas estreitas, a escala e a origem da malha são escolhidas para que dois cruzamentos espelhados caiam
  // exatamente nas margens livres, a `inset` pixels das bordas.
  const inset = variant === "auth" ? Math.max(30, width * 0.11) : mobile ? width * 0.08 : Math.max(26, (width - 672) / 4);
  const near = lane(0, 1).streetMid;
  let far = near;
  let k = variant === "panel" ? 0.85 : 1;
  if (compact) {
    // Quantos quarteirões separam os dois: o menor número que não amplie a cidade além de 1x.
    for (let n = 2; n <= 8; n++) {
      far = lane(n, 1).streetMid;
      k = (width - inset * 2) / (2 * COS * (far - near));
      if (k <= 1) break;
    }
  }
  const sides = compact ? [{ x: near * k, y: far * k }, { x: far * k, y: near * k }] : [];
  const { calm, points: targets } = layoutFor(variant, width);
  const originX = width / 2;
  // No login o par fica em pixels, ao lado da marca, logo abaixo do header.
  const sideY = variant === "auth" ? 116 : height * (width < 360 ? 0.64 : mobile ? 0.6 : 0.55);
  const originY = compact ? sideY - (near + far) * k * SIN : height * 0.5;

  const iso = (x: number, y: number, z = 0): Pt => [originX + (x - y) * COS, originY + (x + y) * SIN - z];
  const path = (pts: Pt[]) => pts.map(([x, y], i) => `${i ? "L" : "M"}${x.toFixed(1)} ${y.toFixed(1)}`).join("");
  const polygon = (pts: Pt[]) => `${path(pts)}Z`;
  const visible = ([x, y]: Pt, margin: number) => x > -margin && x < width + margin && y > -margin && y < height + margin;
  /** 0 no miolo calmo, 1 nas bordas. */
  const edge = ([x, y]: Pt) => {
    const d = Math.hypot((x - calm.cx * width) / (calm.rx * width), (y - calm.cy * height) / (calm.ry * height));
    return Math.min(1, Math.max(0, (d - 0.8) / 0.5));
  };

  // Avenida curva que quebra a grade (em coordenadas de tela).
  const bezier = [
    [-60, height * 0.9],
    [width * 0.28, height * 0.6],
    [width * 0.56, height * 1.04],
    [width + 60, height * 0.46],
  ] as const;
  const onAvenue = Array.from({ length: 90 }, (_, n): Pt => {
    const t = n / 89;
    const c = [(1 - t) ** 3, 3 * t * (1 - t) ** 2, 3 * t ** 2 * (1 - t), t ** 3];
    return [
      bezier.reduce((s, p, i) => s + p[0] * c[i]!, 0),
      bezier.reduce((s, p, i) => s + p[1] * c[i]!, 0),
    ];
  });
  const avenue = `M${bezier[0]}C${bezier[1]} ${bezier[2]} ${bezier[3]}`;
  const hitsAvenue = ({ x, y, w, d }: Box) =>
    [iso(x, y), iso(x + w, y), iso(x, y + d), iso(x + w, y + d), iso(x + w / 2, y + d / 2)].some(([px, py]) =>
      onAvenue.some(([ax, ay]) => Math.hypot(px - ax, py - ay) < 24 * k),
    );

  const blocks: string[] = [];
  const boxes: Box[] = [];
  for (let i = -GRID_RANGE; i < GRID_RANGE; i++) {
    for (let j = -GRID_RANGE; j < GRID_RANGE; j++) {
      const u = lane(i, k);
      const v = lane(j, k);
      const center = iso(u.start + u.size / 2, v.start + v.size / 2);
      if (!visible(center, 130)) continue;
      const [x0, y0, w, d] = [u.start, v.start, u.size, v.size];
      blocks.push(polygon([iso(x0, y0), iso(x0 + w, y0), iso(x0 + w, y0 + d), iso(x0, y0 + d)]));

      const side = edge(center);
      const gap = 9 * k;
      const [x, y, iw, id] = [x0 + gap, y0 + gap, w - gap * 2, d - gap * 2];
      /** Altura: casinhas no miolo, torres só nas bordas. */
      const tall = (min: number, max: number, n: number) => (7 + (min + hash(i, j, n) * (max - min) - 7) * side) * k;
      const add = (bx: number, by: number, bw: number, bd: number, h: number) => boxes.push({ x: bx, y: by, w: bw, d: bd, h });
      const kind = hash(i, j, 1);

      if (side < 0.35) {
        // Miolo: poucas construções baixas.
        if (kind < 0.35) add(x + iw * 0.08, y + id * 0.1, iw * 0.4, id * 0.36, (5 + hash(i, j, 2) * 6) * k);
        else if (kind < 0.6) add(x + iw * 0.55, y + id * 0.52, iw * 0.34, id * 0.4, (5 + hash(i, j, 3) * 6) * k);
      } else if (kind < 0.3) {
        add(x + iw * 0.16, y + id * 0.14, iw * 0.62, id * 0.62, tall(62, 112, 2)); // torre
      } else if (kind < 0.55) {
        const h = tall(30, 62, 3);
        add(x, y, iw, id * 0.38, h); // construção em L
        add(x, y + id * 0.38, iw * 0.4, id * 0.62, h * 0.72);
      } else if (kind < 0.84) {
        add(x, y + id * 0.08, iw * 0.46, id * 0.8, tall(30, 66, 4)); // dois prédios
        add(x + iw * 0.56, y + id * 0.2, iw * 0.44, id * 0.64, tall(20, 46, 5));
      } else {
        for (const [a, b, n] of [[0, 0, 6], [0.54, 0.04, 7], [0.04, 0.56, 8], [0.55, 0.55, 9]] as const) {
          add(x + iw * a, y + id * b, iw * 0.4, id * 0.4, tall(10, 24, n)); // casas e bares de esquina
        }
      }
    }
  }

  // Points pousam no cruzamento mais próximo de cada alvo.
  const crossings: { x: number; y: number; screen: Pt }[] = [];
  for (let i = -GRID_RANGE; i < GRID_RANGE; i++) {
    for (let j = -GRID_RANGE; j < GRID_RANGE; j++) {
      const at = { x: lane(i, k).streetMid, y: lane(j, k).streetMid };
      const screen = iso(at.x, at.y);
      if (visible(screen, -14)) crossings.push({ ...at, screen });
    }
  }
  const fixed = sides.map((at) => ({ ...at, screen: iso(at.x, at.y) }));
  const used = new Set<(typeof crossings)[number]>();
  const snapped = targets.flatMap(([tx, ty]) => {
    let best: (typeof crossings)[number] | undefined;
    let bestDistance = Infinity;
    for (const c of crossings) {
      // A altura pesa mais: é ela que decide se o Point fica atrás de um controle.
      const distance = Math.hypot(c.screen[0] - tx! * width, (c.screen[1] - ty! * height) * 3);
      if (distance < bestDistance && !used.has(c)) [best, bestDistance] = [c, distance];
    }
    if (!best) return [];
    used.add(best);
    return [best];
  });
  const points = [...fixed, ...snapped];

  // Rotas andam só pelas ruas, ligam os Points de um mesmo lado e saem pela borda (nunca cruzam o miolo).
  const routes = [-1, 1].flatMap((side) => {
    const stops = points.filter((p) => Math.sign(p.screen[0] - originX) === side && p.screen[1] > height * (variant === "auth" ? 0.5 : 0.24));
    stops.sort((a, b) => a.screen[1] - b.screen[1]);
    if (!stops.length) return [];
    const reach = 700 * k;
    const first = stops[0]!;
    const last = stops[stops.length - 1]!;
    const way: Pt[] = [side < 0 ? iso(first.x - reach, first.y) : iso(first.x, first.y - reach)];
    stops.forEach((stop, n) => {
      if (n) {
        const from = stops[n - 1]!;
        // Das duas esquinas possíveis, a mais afastada do centro.
        const a = iso(stop.x, from.y);
        const b = iso(from.x, stop.y);
        way.push((a[0] - b[0]) * side > 0 ? a : b);
      }
      way.push(stop.screen);
    });
    way.push(side < 0 ? iso(last.x, last.y + reach) : iso(last.x + reach, last.y));
    return [path(way)];
  });

  // Alguns prédios ao lado de um Point ganham a luz quente.
  const lit = new Set<Box>();
  const solid = boxes.filter((b) => !hitsAvenue(b) && visible(iso(b.x + b.w / 2, b.y + b.d / 2, b.h / 2), 30));
  // Contorno laranja só fora da coluna do conteúdo (nunca atrás de texto ou ícones); no celular não há essa folga.
  const outsideContent = (b: Box) =>
    variant === "panel" || Math.abs(iso(b.x + b.w / 2, b.y + b.d / 2)[0] - originX) > 440;
  for (const point of points.slice(0, mobile ? 0 : 4)) {
    let best: Box | undefined;
    let bestDistance = Infinity;
    for (const b of solid) {
      const distance = Math.hypot(b.x + b.w / 2 - point.x, b.y + b.d / 2 - point.y);
      if (distance < bestDistance && !lit.has(b) && outsideContent(b)) [best, bestDistance] = [b, distance];
    }
    if (best) lit.add(best);
  }

  // Painter's algorithm: do fundo (x + y menor) para a frente.
  const buildings = solid
    .sort((a, b) => a.x + a.y + (a.w + a.d) / 2 - (b.x + b.y + (b.w + b.d) / 2))
    .map((box) => {
      const { x, y, w, d, h } = box;
      const tier = h < 26 * k ? 0 : h < 54 * k ? 1 : 2;
      return {
        tier,
        lit: lit.has(box),
        left: polygon([iso(x, y + d, h), iso(x + w, y + d, h), iso(x + w, y + d), iso(x, y + d)]),
        right: polygon([iso(x + w, y, h), iso(x + w, y + d, h), iso(x + w, y + d), iso(x + w, y)]),
        roof: polygon([iso(x, y, h), iso(x + w, y, h), iso(x + w, y + d, h), iso(x, y + d, h)]),
        base: path([iso(x, y + d), iso(x + w, y + d), iso(x + w, y)]),
      };
    });

  return { k, blocks, avenue, routes, buildings, points: points.map((p) => p.screen) };
}

export function MapBackdrop({ className = "", variant = "hero" }: { className?: string; variant?: Variant }) {
  const ref = useRef<HTMLDivElement>(null);
  const [size, setSize] = useState({ width: 0, height: 0 });
  const id = useId();

  useLayoutEffect(() => {
    const el = ref.current!;
    const measure = () => {
      const [width, height] = [el.clientWidth, el.clientHeight];
      setSize((s) => (s.width === width && s.height === height ? s : { width, height }));
    };
    measure();
    const observer = new ResizeObserver(measure);
    observer.observe(el);
    return () => observer.disconnect();
  }, []);

  const city = useMemo(
    () => (size.width && size.height ? buildCity(size.width, size.height, variant) : null),
    [size, variant],
  );
  const calm = variant === "panel" ? "at_34%_52%" : variant === "auth" ? "at_50%_55%" : "at_50%_40%";
  // Na tela de login o mapa ocupa tudo: o fade do topo é curto para não apagar os Points ao lado da marca.
  const fade =
    variant === "auth"
      ? "[mask-image:linear-gradient(to_bottom,transparent_0%,#000_7%,#000_86%,transparent_100%)]"
      : "[mask-image:linear-gradient(to_bottom,transparent_0%,#000_16%,#000_66%,transparent_99%)]";

  return (
    <div ref={ref} aria-hidden className={`pointer-events-none overflow-hidden ${className}`}>
      {/* Duas máscaras aninhadas dissolvem topo/base e laterais no canvas. */}
      <div className={`absolute inset-0 ${fade}`}>
        <div className="absolute inset-0 [mask-image:linear-gradient(to_right,transparent_0%,#000_4%,#000_96%,transparent_100%)]">
          {city && (
            <svg focusable="false" width={size.width} height={size.height} className="absolute inset-0 bg-[#0a0c11]">
              <defs>
                <linearGradient id={`${id}pin`} x1="0" y1="1" x2="0" y2="0">
                  <stop offset="0" stopColor="#ff4d00" />
                  <stop offset="1" stopColor="#ffa21a" />
                </linearGradient>
                <radialGradient id={`${id}glow`}>
                  <stop offset="0" stopColor="#ff6a00" stopOpacity="0.55" />
                  <stop offset="1" stopColor="#ff6a00" stopOpacity="0" />
                </radialGradient>
              </defs>

              <g fill="#10131b" stroke="rgb(255 255 255 / 0.045)">
                {city.blocks.map((d) => (
                  <path key={d} d={d} />
                ))}
              </g>
              <path d={city.avenue} fill="none" stroke="rgb(255 255 255 / 0.07)" strokeWidth={36 * city.k} />
              <path d={city.avenue} fill="none" stroke="#0c0e14" strokeWidth={36 * city.k - 2} />

              <g fill="none" strokeLinecap="round" strokeLinejoin="round">
                {city.routes.map((d) => (
                  <g key={d}>
                    <path d={d} stroke="#ff6a00" strokeWidth={8 * city.k} opacity="0.14" />
                    <path d={d} stroke="#ff8a1a" strokeWidth={2 * city.k} opacity="0.7" />
                  </g>
                ))}
              </g>

              <g strokeLinejoin="round">
                {city.buildings.map((b) => (
                  <g key={b.roof}>
                    <path d={b.left} fill={LEFT[b.tier]} />
                    <path d={b.right} fill={RIGHT[b.tier]} />
                    <path d={b.roof} fill={ROOF[b.tier]} stroke={b.lit ? "rgb(255 138 26 / 0.8)" : "rgb(255 255 255 / 0.1)"} />
                    {b.lit && <path d={b.base} fill="none" stroke="#ff6a00" strokeWidth="1.5" opacity="0.55" />}
                  </g>
                ))}
              </g>

              {city.points.map(([x, y], n) => (
                <g key={`${x} ${y}`} transform={`translate(${x} ${y}) scale(${city.k < 1 ? 0.8 : 1})`}>
                  <ellipse rx="34" ry="18" fill={`url(#${id}glow)`} />
                  <ellipse className="point-wave" style={{ animationDelay: `${n * 0.8}s` }} rx="16" ry="8.5" fill="none" stroke="#ff8a1a" strokeWidth="1.2" />
                  <ellipse rx="11" ry="5.8" fill="none" stroke="#ff6a00" strokeWidth="2" className="[filter:drop-shadow(0_0_4px_rgb(255_106_0/0.9))]" />
                  <path
                    d="M0 -4C-3 -9 -10 -15 -10 -22a10 10 0 1 1 20 0C10 -15 3 -9 0 -4Z"
                    fill={`url(#${id}pin)`}
                    className="[filter:drop-shadow(0_0_6px_rgb(255_106_0/0.75))]"
                  />
                  <circle cy="-22" r="3.6" fill="#fff7ee" />
                </g>
              ))}
            </svg>
          )}
          {/* Vinheta atrás do texto. */}
          <div className={`absolute inset-0 bg-[radial-gradient(ellipse_36%_42%_${calm},rgb(10_11_15/0.82),rgb(10_11_15/0.55)_60%,transparent_100%)]`} />
        </div>
      </div>
      <div className="absolute inset-0 bg-[radial-gradient(ellipse_40%_30%_at_50%_20%,rgb(255_106_0/0.1),transparent_100%)]" />
    </div>
  );
}
