import { describe, expect, it } from "vitest";
import { render, screen } from "@testing-library/react";
import CurrentWeather from "./CurrentWeather";

const LOADED_AT = Date.parse("2026-11-24T10:00:00Z");

const weather = {
  farmId: 1,
  location: "Marrakech, Morocco",
  latitude: 31.63,
  longitude: -8.0,
  temperature: 21.5,
  humidity: 40,
  windSpeed: 12.2,
  precipitation: 0,
  weatherCondition: "Sunny",
  observedAt: "2026-11-24T09:45:00Z",
  retrievedAt: "2026-11-24T09:59:50Z",
  source: "WeatherAPI.com",
};

describe("CurrentWeather", () => {
  it("shows the location and the current conditions with their units", () => {
    render(<CurrentWeather weather={weather} loadedAt={LOADED_AT} />);

    expect(screen.getByText(/Marrakech, Morocco/)).toBeInTheDocument();
    expect(screen.getByText("21.5 °C")).toBeInTheDocument();
    expect(screen.getByText("Sunny")).toBeInTheDocument();
    expect(screen.getByText("40 %")).toBeInTheDocument();
    expect(screen.getByText("12.2 km/h")).toBeInTheDocument();
    expect(screen.getByText("0 mm")).toBeInTheDocument();
  });

  it("shows a dash for optional fields the provider did not return", () => {
    render(
      <CurrentWeather
        weather={{ ...weather, humidity: null, windSpeed: null, precipitation: null, weatherCondition: null }}
        loadedAt={LOADED_AT}
      />,
    );

    expect(screen.getAllByText("—")).toHaveLength(4);
  });

  it("shows the real source and the retrieval date, without a cache badge when fresh", () => {
    render(<CurrentWeather weather={weather} loadedAt={LOADED_AT} />);

    expect(screen.getByText("WeatherAPI.com")).toBeInTheDocument();
    expect(screen.getByText(/Real data from/)).toBeInTheDocument();
    expect(screen.queryByText(/Cached/)).not.toBeInTheDocument();
  });

  it("says when the data comes from the cache", () => {
    render(
      <CurrentWeather weather={{ ...weather, retrievedAt: "2026-11-24T09:53:00Z" }} loadedAt={LOADED_AT} />,
    );

    expect(screen.getByText("Cached · retrieved 7 min ago")).toBeInTheDocument();
  });
});