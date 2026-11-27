import { describe, expect, it } from "vitest";
import { render, screen } from "@testing-library/react";
import SolarProductionCard from "./SolarProductionCard";
import SolarAvailabilityCard from "./SolarAvailabilityCard";

const production = {
  installationId: "solar-system-1",
  currentPower: 4820.5,
  energyProduced: 1205.1,
  powerUnit: "W",
  energyUnit: "Wh",
  measuredAt: "2026-11-22T12:00:00Z",
};

const availability = {
  installationId: "solar-system-1",
  producedEnergy: 24000,
  consumedEnergy: null,
  storedEnergy: null,
  availableEnergy: null,
  unit: "Wh",
  periodStart: "2026-11-21T12:00:00Z",
  periodEnd: "2026-11-22T12:00:00Z",
  calculationStatus: "NET_UNAVAILABLE_NO_CONSUMPTION_OR_STORAGE_DATA",
};

describe("SolarProductionCard", () => {
  it("shows power and energy separately, with their units", () => {
    render(<SolarProductionCard production={production} />);

    expect(screen.getByText("4,820.5 W")).toBeInTheDocument();
    expect(screen.getByText("1,205.1 Wh")).toBeInTheDocument();
    expect(screen.getByText("Instantaneous output of the panels")).toBeInTheDocument();
    expect(screen.getByText("Over the last measurement interval")).toBeInTheDocument();
  });

  it("treats 0 W as a real measurement at night", () => {
    render(<SolarProductionCard production={{ ...production, currentPower: 0, energyProduced: 0 }} />);

    expect(screen.getByText("0 W")).toBeInTheDocument();
    expect(screen.getByText(/No production right now/)).toBeInTheDocument();
  });

  it("shows a dash when a value is missing", () => {
    render(<SolarProductionCard production={{ ...production, energyProduced: null }} />);

    expect(screen.getByText("—")).toBeInTheDocument();
    expect(screen.queryByText(/No production right now/)).not.toBeInTheDocument();
  });
});

describe("SolarAvailabilityCard", () => {
  it("shows the produced energy and never invents a net value", () => {
    render(<SolarAvailabilityCard availability={availability} />);

    expect(screen.getByText("24,000 Wh")).toBeInTheDocument();
    expect(screen.getAllByText("Not available")).toHaveLength(2);
    expect(screen.getByText(/Not calculable: no consumption or storage data/)).toBeInTheDocument();
  });

  it("shows the net energy when the backend provides it", () => {
    render(
      <SolarAvailabilityCard
        availability={{ ...availability, consumedEnergy: 9000, storedEnergy: 3000, availableEnergy: 12000 }}
      />,
    );

    expect(screen.getByText("12,000 Wh")).toBeInTheDocument();
    expect(screen.queryByText(/Not calculable/)).not.toBeInTheDocument();
  });
});