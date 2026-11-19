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