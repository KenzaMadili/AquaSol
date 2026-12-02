import { describe, expect, it } from "vitest";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import WeatherForecast from "./WeatherForecast";

const LOADED_AT = Date.parse("2026-11-24T10:00:00Z");

// Heures choisies vers midi UTC : le jour reste le même dans tous les fuseaux courants (PC, CI).
function item(isoDateTime, overrides = {}) {
  return {
    forecastDateTime: isoDateTime,
    temperature: 18,
    precipitationProbability: 40,
    precipitationAmount: 2.5,
    windSpeed: 10,
    weatherCondition: "Light rain",
    ...overrides,
  };
}

const forecast = {
  farmId: 1,
  location: "Marrakech, Morocco",
  retrievedAt: "2026-11-24T09:59:30Z",
  source: "WeatherAPI.com",
  forecastHorizon: "2026-11-25T13:00:00Z",
  forecastItems: [
    item("2026-11-24T12:00:00Z"),
    item("2026-11-24T13:00:00Z", { temperature: 19 }),
    item("2026-11-25T12:00:00Z", { temperature: 23, weatherCondition: "Sunny", precipitationProbability: 0 }),
  ],
};

function hours() {
  return within(screen.getByRole("list")).getAllByRole("listitem");
}

describe("WeatherForecast", () => {
  it("shows the hourly forecast of the first day with units", () => {
    render(<WeatherForecast forecast={forecast} loadedAt={LOADED_AT} />);

    expect(screen.getAllByRole("button")).toHaveLength(2); // un bouton par jour
    expect(hours()).toHaveLength(2);
    expect(screen.getByText("18 °C")).toBeInTheDocument();
    expect(screen.getByText("18° / 19°")).toBeInTheDocument(); // min / max du jour
    expect(screen.getAllByText("40 %")).toHaveLength(2);
    expect(screen.getAllByText("2.5 mm")).toHaveLength(2);
    expect(screen.getAllByText("10 km/h")).toHaveLength(2);
  });

  it("switches to another day", async () => {
    const user = userEvent.setup();
    render(<WeatherForecast forecast={forecast} loadedAt={LOADED_AT} />);

    await user.click(screen.getAllByRole("button")[1]);

    expect(hours()).toHaveLength(1);
    expect(screen.getByText("23 °C")).toBeInTheDocument();
    expect(screen.getByText("Sunny")).toBeInTheDocument();
    expect(screen.getAllByRole("button")[1]).toHaveAttribute("aria-pressed", "true");
  });

  it("shows a dash when the chance of rain is missing", () => {
    render(
      <WeatherForecast
        forecast={{ ...forecast, forecastItems: [item("2026-11-24T12:00:00Z", { precipitationProbability: null })] }}
        loadedAt={LOADED_AT}
      />,
    );

    expect(within(screen.getByRole("list")).getByText("—")).toBeInTheDocument();
  });

  it("handles an empty forecast", () => {
    render(<WeatherForecast forecast={{ ...forecast, forecastItems: [] }} loadedAt={LOADED_AT} />);

    expect(screen.getByText("No forecast available right now.")).toBeInTheDocument();
    expect(screen.queryByRole("list")).not.toBeInTheDocument();
  });

  it("shows the source and flags cached forecasts", () => {
    render(
      <WeatherForecast forecast={{ ...forecast, retrievedAt: "2026-11-24T09:15:00Z" }} loadedAt={LOADED_AT} />,
    );

    expect(screen.getByText("WeatherAPI.com")).toBeInTheDocument();
    expect(screen.getByText("Cached · retrieved 45 min ago")).toBeInTheDocument();
  });
});