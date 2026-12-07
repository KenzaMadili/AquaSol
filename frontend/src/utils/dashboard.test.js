import { describe, expect, it } from "vitest";
import { reasonMessages } from "./dashboard";

describe("reasonMessages", () => {
  it("translates a combined reason part by part", () => {
    expect(reasonMessages("AVAILABILITY_UNREACHABLE_AND_TANK_NOT_FARM_SCOPED")).toEqual([
      "Water availability could not be loaded.",
      "The water tank is not linked to this farm yet.",
    ]);
  });

  it("explains outdated data", () => {
    expect(reasonMessages("OLDER_THAN_15_MINUTES")).toEqual(["Data is older than 15 minutes."]);
  });

  it("never shows an unknown raw code", () => {
    expect(reasonMessages("SOMETHING_NEW")).toEqual(["Some data could not be loaded."]);
    expect(reasonMessages(undefined)).toEqual([]);
  });
});