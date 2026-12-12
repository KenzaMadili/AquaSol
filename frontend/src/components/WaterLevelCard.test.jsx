import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import WaterLevelCard from "./WaterLevelCard";

const NOW = Date.parse("2026-11-12T08:45:00Z");

const LEVEL = {
  tankId: "tank-1",
  timestamp: "2026-11-12T08:45:00Z",
  capacityLiters: 1000,
  levelLiters: 550,
  levelPercent: 55,
  criticalLevelPercent: 20,
  belowCriticalLevel: false,
};

describe("WaterLevelCard", () => {
  it("shows the level with its units and the tank", () => {
    render(<WaterLevelCard level={LEVEL} loadedAt={NOW} />);

    expect(screen.getByText("55%")).toBeInTheDocument();
    expect(screen.getByText("550 L of 1,000 L")).toBeInTheDocument();
    expect(screen.getByText("Tank tank-1")).toBeInTheDocument();
    expect(screen.getByRole("meter", { name: "Tank filling" })).toHaveAttribute("aria-valuenow", "55");
  });

  it("shows the critical alert when the backend flags the level", () => {
    render(
      <WaterLevelCard
        level={{ ...LEVEL, levelLiters: 150, levelPercent: 15, belowCriticalLevel: true }}
        loadedAt={NOW}
      />,
    );

    expect(screen.getByRole("alert")).toHaveTextContent("Critical water level: below 20%");
  });

  it("trusts the backend and shows no alert when the level is not flagged", () => {
    render(<WaterLevelCard level={{ ...LEVEL, levelPercent: 20, belowCriticalLevel: false }} loadedAt={NOW} />);

    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });

  it("flags a measurement that was already old when it was loaded", () => {
    render(<WaterLevelCard level={LEVEL} loadedAt={NOW + 10 * 60 * 1000} />);

    expect(screen.getByText("Data may be outdated")).toBeInTheDocument();
  });

  it("does not flag a recent measurement", () => {
    render(<WaterLevelCard level={LEVEL} loadedAt={NOW + 30 * 1000} />);

    expect(screen.queryByText("Data may be outdated")).not.toBeInTheDocument();
  });

  it("handles missing values", () => {
    render(<WaterLevelCard level={{ tankId: "tank-1", timestamp: null }} loadedAt={NOW} />);

    expect(screen.getByText("—")).toBeInTheDocument();
    expect(screen.getByText("— of —")).toBeInTheDocument();
    expect(screen.queryByRole("meter")).not.toBeInTheDocument();
  });
});