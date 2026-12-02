import { describe, expect, it } from "vitest";
import { render, screen } from "@testing-library/react";
import SolarProductionChart from "./SolarProductionChart";

// Une matinée simulée : 0 W au lever du soleil, puis production croissante.
const points = [0, 1200, 2600, 3900].map((value, index) => ({
  measurementId: `POWER-${index}`,
  value,
  unit: "W",
  measuredAt: new Date(Date.UTC(2026, 10, 22, 6, 15 * index)).toISOString(),
}));

describe("SolarProductionChart", () => {
  it("draws the power curve", () => {
    const { container } = render(<SolarProductionChart points={points} unit="W" />);

    expect(screen.getByRole("figure", { name: "Solar power over time" })).toBeInTheDocument();
    expect(container.querySelector(".recharts-line-curve")).not.toBeNull();
  });

  it("labels the chart with the unit returned by the backend", () => {
    render(<SolarProductionChart points={points} unit="kW" />);

    expect(screen.getByText(/Power \(kW\)/)).toBeInTheDocument(); // la légende ajoute aussi le fuseau du navigateur
  });
});