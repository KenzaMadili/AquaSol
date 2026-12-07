import useCountUp from "./useCountUp";

// Decimals of the final value: intermediate frames never show more digits than the result.
function decimalsOf(number) {
  const text = String(number);
  const dot = text.indexOf(".");
  return dot === -1 || text.includes("e") ? 0 : Math.min(3, text.length - dot - 1);
}

function toNumber(value) {
  if (value === null || value === undefined || value === "") return Number.NaN;
  return Number(value);
}

/**
 * Counts up to `value`, then shows exactly format(value) — the same text as without animation.
 * Renders text only (no wrapper element), so layout and text queries do not change.
 * A missing value is passed straight to format (which shows "—").
 */
function AnimatedNumber({ value, format = String, duration }) {
  const number = toNumber(value);
  const animated = useCountUp(number, { duration });
  if (!Number.isFinite(number) || animated === number) return format(value);
  const factor = 10 ** decimalsOf(number);
  return format(Math.round(animated * factor) / factor);
}

export default AnimatedNumber;
