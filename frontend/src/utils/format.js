/** Formats a surface in hectares, e.g. 12.5 -> "12.5 ha". */
export function formatArea(value) {
  return `${Number(value).toLocaleString("en-GB", { maximumFractionDigits: 2 })} ha`;
}
/**
 * Formats a date without time, e.g. "2026-07-01" -> "1 Jul 2026".
 * The string is split by hand: new Date("2026-07-01") would read it as UTC midnight,
 * which can show the previous day in time zones behind UTC.
 */
export function formatDay(value) {
  if (!value) return "—";
  const [year, month, day] = value.split("-").map(Number);
  return new Date(year, month - 1, day).toLocaleDateString("en-GB", {
    day: "numeric",
    month: "short",
    year: "numeric",
  });
}

function isMissing(value) {
  return value === null || value === undefined || Number.isNaN(Number(value));
}

/** Volume in liters, e.g. 1234.56 -> "1,234.6 L". Shows "—" when the value is missing. */
export function formatLiters(value) {
  if (isMissing(value)) return "—";
  return `${Number(value).toLocaleString("en-GB", { maximumFractionDigits: 1 })} L`;
}

/** Percentage, e.g. 50.04 -> "50%". */
export function formatPercent(value) {
  if (isMissing(value)) return "—";
  return `${Number(value).toLocaleString("en-GB", { maximumFractionDigits: 0 })}%`;
}

/** Flow in liters per hour, e.g. 30 -> "30 L/h". */
export function formatFlow(value) {
  if (isMissing(value)) return "—";
  return `${Number(value).toLocaleString("en-GB", { maximumFractionDigits: 1 })} L/h`;
}

/** Date and time of a measurement, e.g. "12 Nov, 08:00" (or "12 Nov, 08:00:05" with seconds). */
export function formatDateTime(value, { withSeconds = false } = {}) {
  if (!value) return "—";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return "—";
  return date.toLocaleString("en-GB", {
    day: "numeric",
    month: "short",
    hour: "2-digit",
    minute: "2-digit",
    ...(withSeconds ? { second: "2-digit" } : {}),
  });
}

/** Time only, for chart axes, e.g. "08:05". */
export function formatTime(value) {
  if (!value) return "";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return "";
  return date.toLocaleTimeString("en-GB", { hour: "2-digit", minute: "2-digit" });
}

