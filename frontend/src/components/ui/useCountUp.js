import { useEffect, useRef, useState } from "react";
import useMotionOK from "./useMotionOK";

const easeOutQuart = (t) => 1 - (1 - t) ** 4;

/**
 * Animated copy of a number: counts from the value shown before (0 on first display)
 * to `target`, then stays exactly on `target`.
 * Without motion (reduced motion, tests) it returns `target` right away.
 * Visual only: callers keep the real value for aria attributes and logic.
 */
export default function useCountUp(target, { duration = 1300 } = {}) {
  const motionOK = useMotionOK();
  const animate = motionOK && typeof target === "number" && Number.isFinite(target);
  const [shown, setShown] = useState(() => (animate ? 0 : target));
  // Last value painted, written only from animation frames (never during render).
  const shownRef = useRef(animate ? 0 : target);

  useEffect(() => {
    if (!animate) return undefined;
    const from = Number.isFinite(shownRef.current) ? shownRef.current : 0;
    if (from === target) {
      setShown(target);
      return undefined;
    }
    const frame = { id: 0 }; // mutable holder: the next frame's id changes on every tick
    const start = performance.now();
    const tick = (now) => {
      const progress = Math.min(1, (now - start) / duration);
      const value = progress < 1 ? from + (target - from) * easeOutQuart(progress) : target;
      shownRef.current = value;
      setShown(value);
      if (progress < 1) frame.id = requestAnimationFrame(tick);
    };
    frame.id = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(frame.id);
  }, [animate, target, duration]);

  return animate ? shown : target;
}
