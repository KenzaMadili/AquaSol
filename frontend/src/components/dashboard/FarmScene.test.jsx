import { describe, expect, it } from "vitest";
import { render } from "@testing-library/react";
import FarmScene from "./FarmScene";

const dashboard = {
  farmSummary: { id: 1, name: "Ferme Nord", parcels: { status: "AVAILABLE", data: [{ id: 1, name: "P1" }, { id: 2, name: "P2" }] } },
  waterSummary: { status: "AVAILABLE", data: { levelPercent: 77, belowCriticalLevel: false } },
  solarSummary: { status: "AVAILABLE", data: { currentPower: 4200, powerUnit: "W", installationCount: 1 } },
  weatherSummary: { status: "AVAILABLE", data: { weatherCondition: "Partly cloudy", precipitation: 0 } },
  irrigationSummary: { status: "AVAILABLE", data: { recentOperations: [{ irrigationId: 9, parcelId: 2, status: "RUNNING" }] } },
};
const soil = {
  loaded: true,
  error: false,
  parcels: [
    { parcelId: 1, parcelName: "P1", moisturePercent: 18.5, thresholdPercent: 35, status: "DRY" },
    { parcelId: 2, parcelName: "P2", moisturePercent: 41, thresholdPercent: 35, status: "OK" },
  ],
};

describe("FarmScene", () => {
  it("is decorative for screen readers", () => {
    const { container } = render(<FarmScene dashboard={dashboard} soil={soil} />);
    expect(container.firstChild).toHaveAttribute("aria-hidden", "true");
  });

  it("draws one plot per parcel, the tank, the panels and the running irrigation from loaded data", () => {
    const { container } = render(<FarmScene dashboard={dashboard} soil={soil} />);

    expect(container.querySelectorAll(".scene-parcel")).toHaveLength(2);
    expect(container.querySelector(".scene-parcel.is-dry")).not.toBeNull();
    expect(container.querySelector(".scene-parcel.is-wet")).not.toBeNull();
    expect(container.querySelector(".scene-tank")).not.toBeNull();
    expect(container.querySelector(".scene-panel.is-producing")).not.toBeNull();
    expect(container.querySelector(".scene-canal.is-flowing")).not.toBeNull();
  });

  it("splits numbers and units, so the cards keep the only full copy of each reading", () => {
    const { container } = render(<FarmScene dashboard={dashboard} soil={soil} />);
    const labels = [...container.querySelectorAll(".scene-label")].map((label) => [...label.children].map((part) => part.textContent));

    expect(labels).toContainEqual(["77", "%"]);
    expect(labels).toContainEqual(["P1", "·", "18.5", "%"]);
  });

  it("leaves out what the dashboard did not return", () => {
    const { container } = render(
      <FarmScene dashboard={{ farmSummary: dashboard.farmSummary }} soil={{ loaded: true, error: true, parcels: [] }} />,
    );

    expect(container.querySelectorAll(".scene-parcel.is-bare")).toHaveLength(2);
    expect(container.querySelector(".scene-tank")).toBeNull();
    expect(container.querySelector(".scene-panel")).toBeNull();
    expect(container.querySelector(".scene-label")).toBeNull();
  });
});
