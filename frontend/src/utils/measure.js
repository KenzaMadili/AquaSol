/**
 * Formats a measurement with the unit returned by the backend,
 * e.g. (4820.5, "W") -> "4,820.5 W", (1205.08, "Wh") -> "1,205.1 Wh".
 * 0 is a real value (no sun at night) and is shown as "0 W";
 * only a missing value is shown as "—".
 */
export function formatMeasure(value, unit) {
  if (value === null || value === undefined || !Number.isFinite(Number(value))) return "—";
  const number = Number(value).toLocaleString("en-GB", { maximumFractionDigits: 1 });
  return unit ? `${number} ${unit}` : number;
}