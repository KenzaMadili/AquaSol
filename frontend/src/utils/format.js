/** Formats a surface in hectares, e.g. 12.5 -> "12.5 ha". */
export function formatArea(value) {
  return `${Number(value).toLocaleString("en-GB", { maximumFractionDigits: 2 })} ha`;
}