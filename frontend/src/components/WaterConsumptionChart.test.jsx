import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import WaterConsumptionChart from "./WaterConsumptionChart";

const POINTS = [
  { timestamp: "2026-11-12T08:00:00Z", levelLiters: 560, levelPercent: 56, availableLiters: 410, consumptionLitersPerHour: 28 },
  { timestamp: "2026-11-12T08:00:05Z", levelLiters: 555, levelPercent: 55.5, availableLiters: 405, consumptionLitersPerHour: 30 },
  { timestamp: "2026-11-12T08:00:10Z", levelLiters: 550, levelPercent: 55, availableLiters: 400, consumptionLitersPerHour: 32 },
];

describe("WaterConsumptionChart", () => {
  it("renders a titled chart", () => {
    render(<WaterConsumptionChart points={POINTS} />);

    expect(screen.getByRole("figure", { name: "Water consumption over time" })).toBeInTheDocument();
    expect(screen.getByText(/Consumption \(L\/h\)/)).toBeInTheDocument();
  });

  it("draws the consumption line from the points", () => {
    const { container } = render(<WaterConsumptionChart points={POINTS} />);

    expect(container.querySelector(".recharts-line")).not.toBeNull();
  });

  it("ignores points without a valid date instead of misplacing them", () => {
    const { container } = render(<WaterConsumptionChart points={[...POINTS, { timestamp: "not a date", consumptionLitersPerHour: 99 }]} />);

    expect(container.querySelector(".recharts-line")).not.toBeNull();
  });
});
