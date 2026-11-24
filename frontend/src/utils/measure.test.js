import { describe, expect, it } from "vitest";
import { formatMeasure } from "./measure";

describe("formatMeasure", () => {
  it("shows the value with the unit given by the backend", () => {
    expect(formatMeasure(4820.5, "W")).toBe("4,820.5 W");
    expect(formatMeasure(1205.08, "Wh")).toBe("1,205.1 Wh");
  });

  it("keeps zero as a real value", () => {
    expect(formatMeasure(0, "W")).toBe("0 W");
  });

  it("shows a dash when the value is missing", () => {
    expect(formatMeasure(null, "Wh")).toBe("—");
    expect(formatMeasure(undefined, "W")).toBe("—");
  });

  it("shows the number alone when there is no unit", () => {
    expect(formatMeasure(12000)).toBe("12,000");
  });
});