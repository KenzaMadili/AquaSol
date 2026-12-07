import { afterEach, describe, expect, it, vi } from "vitest";
import { formatIrrigationDateTime, getLocalDateTimeMinimum } from "./dateTime";

afterEach(() => vi.useRealTimers());

describe("irrigation date and time helpers", () => {
  it("converts the UTC API timestamp to the browser's local display time", () => {
    const timestamp = "2030-01-01T12:30:00";
    expect(formatIrrigationDateTime(timestamp)).toBe(new Date(`${timestamp}Z`).toLocaleString());
  });

  it("returns a datetime-local minimum that round trips to the requested instant", () => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date("2030-01-01T12:30:00.000Z"));
    const minimum = getLocalDateTimeMinimum(60_000);
    expect(new Date(minimum).getTime()).toBe(Date.now() + 60_000);
  });
});
