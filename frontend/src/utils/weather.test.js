import { describe, expect, it } from "vitest";
import { isCached, minutesAgo } from "./weather";

const LOADED_AT = Date.parse("2026-11-24T10:00:00Z");

describe("weather utils", () => {
  it("treats a just-retrieved response as fresh", () => {
    expect(isCached("2026-11-24T09:59:50Z", LOADED_AT)).toBe(false);
  });

  it("detects a response served from the backend cache", () => {
    expect(isCached("2026-11-24T09:53:00Z", LOADED_AT)).toBe(true);
    expect(minutesAgo("2026-11-24T09:53:00Z", LOADED_AT)).toBe(7);
  });

  it("does not claim a cache hit when a date is missing", () => {
    expect(isCached(null, LOADED_AT)).toBe(false);
    expect(minutesAgo(undefined, LOADED_AT)).toBe(0);
  });
});