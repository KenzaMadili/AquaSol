import { describe, expect, it } from "vitest";
import { render, screen, within } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import WaterSummaryCard from "./WaterSummaryCard";
import SolarSummaryCard from "./SolarSummaryCard";
import WeatherSummaryCard from "./WeatherSummaryCard";
import IrrigationSummaryCard from "./IrrigationSummaryCard";
import AlertsCard from "./AlertsCard";

const inRouter = (ui) => render(<MemoryRouter>{ui}</MemoryRouter>);

describe("Dashboard cards", () => {
  it("highlights a critical water level and explains the partial section", () => {
    inRouter(
      <WaterSummaryCard
        section={{
          status: "PARTIAL",
          reason: "TANK_NOT_FARM_SCOPED",
          data: { levelPercent: 12, levelLiters: 1200, capacityLiters: 10000, belowCriticalLevel: true },
        }}
      />,
    );

    expect(screen.getByRole("alert")).toHaveTextContent("Critical water level");
    expect(screen.getByText("12 %")).toBeInTheDocument();
    expect(screen.getByRole("meter", { name: "Tank filling" })).toHaveAttribute("aria-valuenow", "12");
    expect(screen.getByText("The water tank is not linked to this farm yet.")).toBeInTheDocument();
    expect(screen.getAllByText("—")).toHaveLength(2); // disponible et consommation absents
  });

  it("shows solar power and energy with the backend units", () => {
    inRouter(
      <SolarSummaryCard
        section={{
          status: "AVAILABLE",
          data: { installationCount: 1, currentPower: 4200, powerUnit: "W", lastIntervalEnergy: 70, energyUnit: "Wh" },
        }}
      />,
    );

    expect(screen.getByText("4,200 W")).toBeInTheDocument();
    expect(screen.getByText("70 Wh")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /Open solar energy/ })).toHaveAttribute("href", "/solar");
  });

  it("shows the weather with its real source and dashes for missing fields", () => {
    inRouter(
      <WeatherSummaryCard
        section={{
          status: "AVAILABLE",
          data: {
            location: "Marrakech, Morocco",
            temperature: 18.1,
            humidity: null,
            windSpeed: null,
            precipitation: 0,
            weatherCondition: "Partly cloudy",
            observedAt: "2026-11-25T09:00:00Z",
            source: "WeatherAPI.com",
          },
        }}
      />,
    );

    expect(screen.getByText("18.1 °C")).toBeInTheDocument();
    expect(screen.getByText(/Real data from WeatherAPI.com/)).toBeInTheDocument();
    expect(screen.getAllByText("—")).toHaveLength(2);
  });

  it("shows irrigation counts and an empty list of operations", () => {
    inRouter(
      <IrrigationSummaryCard section={{ status: "AVAILABLE", data: { runningCount: 1, scheduledCount: 2, recentOperations: [] } }} />,
    );

    expect(screen.getByText("1")).toBeInTheDocument();
    expect(screen.getByText("2")).toBeInTheDocument();
    expect(screen.getByText("No recent irrigation.")).toBeInTheDocument();
  });

  it("treats an empty alert list as a normal state", () => {
    inRouter(<AlertsCard section={{ status: "AVAILABLE", data: [] }} />);

    expect(screen.getByText("No recent alerts.")).toBeInTheDocument();
    expect(screen.getByText("Up to date")).toBeInTheDocument();
  });

  it("puts critical alerts forward", () => {
    inRouter(
      <AlertsCard
        section={{
          status: "AVAILABLE",
          data: [
            { id: 1, severity: "CRITICAL", message: "Water level below 20%", createdAt: "2026-11-25T08:00:00Z" },
            { id: 2, severity: "INFO", message: "Irrigation finished", createdAt: "2026-11-25T07:00:00Z" },
          ],
        }}
      />,
    );

    expect(screen.getByText("1 critical alert")).toBeInTheDocument();
    const items = within(screen.getByRole("list", { name: "Recent alerts" })).getAllByRole("listitem");
    expect(items[0]).toHaveClass("is-critical");
    expect(items[1]).not.toHaveClass("is-critical");
  });

  it("no longer highlights a critical alert once it has been read", () => {
    inRouter(
      <AlertsCard
        section={{
          status: "AVAILABLE",
          data: [{ id: 1, severity: "CRITICAL", message: "Water level below 30%", createdAt: "2026-11-25T08:00:00Z", status: "READ" }],
        }}
      />,
    );

    expect(screen.queryByText(/critical alert/)).not.toBeInTheDocument();
    expect(within(screen.getByRole("list", { name: "Recent alerts" })).getByRole("listitem")).not.toHaveClass("is-critical");
  });

  it("shows an unread critical alert even when it is older than the three latest", () => {
    inRouter(
      <AlertsCard
        section={{
          status: "AVAILABLE",
          data: [
            { id: 1, severity: "INFO", message: "a", createdAt: "2026-11-25T09:00:00Z", status: "NEW" },
            { id: 2, severity: "INFO", message: "b", createdAt: "2026-11-25T08:00:00Z", status: "NEW" },
            { id: 3, severity: "INFO", message: "c", createdAt: "2026-11-25T07:00:00Z", status: "NEW" },
            { id: 4, severity: "CRITICAL", message: "Tank critical", createdAt: "2026-11-25T06:00:00Z", status: "NEW" },
          ],
        }}
      />,
    );

    const items = within(screen.getByRole("list", { name: "Recent alerts" })).getAllByRole("listitem");
    expect(items[0]).toHaveTextContent("Tank critical");
  });
});
