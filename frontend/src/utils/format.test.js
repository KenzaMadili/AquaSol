import { describe, expect, it } from "vitest";
import { formatDateTime, formatFlow, formatLiters, formatPercent } from "./format";

describe("water formatters", () => {
  it("shows liters with the unit", () => {
    expect(formatLiters(1234.56)).toBe("1,234.6 L");
  });

  it("shows a rounded percentage", () => {
    expect(formatPercent(50.04)).toBe("50%");
  });

  it("shows a flow in liters per hour", () => {
    expect(formatFlow(30)).toBe("30 L/h");
  });

  it("shows a dash for missing or invalid values", () => {
    expect(formatLiters(null)).toBe("—");
    expect(formatPercent(undefined)).toBe("—");
    expect(formatFlow("not a number")).toBe("—");
    expect(formatDateTime(null)).toBe("—");
    expect(formatDateTime("not a date")).toBe("—");
  });

  it("can show the seconds of a measurement", () => {
    expect(formatDateTime("2026-11-12T08:00:05Z", { withSeconds: true })).toMatch(/:05$/);
  });
});