import { useId } from "react";
import useCountUp from "./useCountUp";
import cx from "./cx";

// Body of the cylinder in a 64 × 88 drawing: from y = 12 (top rim) to y = 82 (bottom).
const TOP = 12;
const BOTTOM = 82;

/**
 * Glass water tank (SVG), filled to `level` percent with a moving surface.
 * The water rises to its level once on display (only when motion is allowed).
 * threshold: optional red line (e.g. the critical level). Purely visual: aria-hidden.
 */
function GlassTank({ level, threshold, critical = false, width = 64, height = 88, className }) {
  const uid = useId().replace(/[^a-zA-Z0-9_-]/g, "");
  const number = Number(level);
  const valid = level !== null && level !== undefined && Number.isFinite(number);
  const shown = useCountUp(valid ? Math.min(100, Math.max(0, number)) : 0);
  const surface = (BOTTOM - (BOTTOM - TOP) * (shown / 100)).toFixed(1);
  const mark = Number(threshold);
  const hasMark = threshold !== null && threshold !== undefined && Number.isFinite(mark);
  const markY = BOTTOM - (BOTTOM - TOP) * (Math.min(100, Math.max(0, mark)) / 100);

  return (
    <svg
      className={cx("glass-tank", critical && "is-critical", className)}
      viewBox="0 0 64 88"
      width={width}
      height={height}
      aria-hidden="true"
      focusable="false"
    >
      <defs>
        <linearGradient id={`${uid}glass`} x1="0" x2="1">
          <stop offset="0" stopColor="#e4f6f8" stopOpacity=".6" />
          <stop offset=".5" stopColor="#ffffff" stopOpacity=".22" />
          <stop offset="1" stopColor="#bfe5ea" stopOpacity=".55" />
        </linearGradient>
        <linearGradient id={`${uid}water`} x1="0" x2="1">
          <stop offset="0" stopColor="#0b6b7b" />
          <stop offset=".55" stopColor="#18afc4" />
          <stop offset="1" stopColor="#0e8396" />
        </linearGradient>
        <clipPath id={`${uid}body`}>
          <path d="M6 12 V74 A26 8 0 0 0 58 74 V12 A26 8 0 0 0 6 12 Z" />
        </clipPath>
      </defs>
      <path className="glass-tank-shell" d="M6 12 V74 A26 8 0 0 0 58 74 V12" fill={`url(#${uid}glass)`} />
      {valid && (
        <g clipPath={`url(#${uid}body)`}>
          <rect x="0" y={surface} width="64" height="88" fill={`url(#${uid}water)`} />
          <g className="glass-tank-wave">
            <path d={`M0 ${surface} q 8.5 -3.5 17 0 t 17 0 t 17 0 t 17 0 t 17 0 t 17 0 V 88 H 0 Z`} fill="#7fdce8" opacity=".5" />
          </g>
        </g>
      )}
      {hasMark && <line className="glass-tank-mark" x1="4" x2="60" y1={markY} y2={markY} />}
      <ellipse className="glass-tank-rim" cx="32" cy="12" rx="26" ry="8" />
      <path className="glass-tank-shine" d="M14 20 V66" />
    </svg>
  );
}

export default GlassTank;
