export function getLocalDateTimeMinimum(delayMs = 60_000) {
  const value = new Date(Date.now() + delayMs);
  value.setMinutes(value.getMinutes() - value.getTimezoneOffset());
  return value.toISOString().slice(0, 16);
}

// Irrigation history currently serializes PostgreSQL timestamps without an offset.
// They are written by the UTC Docker service, so mark them as UTC before local display.
export function formatIrrigationDateTime(value) {
  if (!value) return "—";
  const text = String(value);
  const hasOffset = /(?:Z|[+-]\d{2}:?\d{2})$/i.test(text);
  const date = new Date(hasOffset ? text : `${text}Z`);
  return Number.isNaN(date.getTime()) ? "—" : date.toLocaleString();
}
