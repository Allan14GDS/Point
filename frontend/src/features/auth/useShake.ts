import { useAnimate, useReducedMotion } from "framer-motion";

/** "Balança" o formulário quando o envio falha (desligado com prefers-reduced-motion). */
export function useShake<T extends Element>() {
  const [scope, animate] = useAnimate<T>();
  const reduce = useReducedMotion();
  const shake = () => {
    if (!reduce && scope.current) animate(scope.current, { x: [0, -10, 10, -6, 6, 0] }, { duration: 0.4 });
  };
  return [scope, shake] as const;
}
