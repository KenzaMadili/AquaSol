import { describe, expect, it } from "vitest";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { server } from "../test/server";
import Weather from "./Weather";

const farms = [
  { id: 1, name: "North farm", location: "Marrakech, Morocco" },
  { id: 2, name: "South farm", location: "Agadir, Morocco" },
];

function currentFor(farmId, overrides = {}) {
  return {
    farmId,
    location: farmId === 1 ? "Marrakech, Morocco" : "Agadir, Morocco",
    latitude: 31.63,
    longitude: -8.0,
    temperature: farmId === 1 ? 21.5 : 24,
    humidity: 40,
    windSpeed: 12.2,
    precipitation: 0,
    weatherCondition: "Sunny",
    observedAt: new Date().toISOString(),
    retrievedAt: new Date().toISOString(),
    source: "WeatherAPI.com",
    ...overrides,
  };
}

function forecastFor(farmId) {
  return {
    farmId,
    location: "Marrakech, Morocco",
    retrievedAt: new Date().toISOString(),
    source: "WeatherAPI.com",
    forecastHorizon: "2026-11-26T23:00:00Z",
    forecastItems: [
      {
        forecastDateTime: "2026-11-25T12:00:00Z",
        temperature: 17,
        precipitationProbability: 70,
        precipitationAmount: 3.2,
        windSpeed: 15,
        weatherCondition: "Moderate rain",
      },
    ],
  };
}

const errorBody = (status, message) => HttpResponse.json({ status, message }, { status });

// Faux backend : on peut remplacer chaque réponse, et on garde les requêtes météo reçues.
function mockApi({ farmList = farms, current, forecast } = {}) {
  const requests = [];
  server.use(
    http.get("/api/farms", () => HttpResponse.json(farmList)),
    http.get("/api/weather/current", ({ request }) => {
      const url = new URL(request.url);
      requests.push(url);
      const farmId = Number(url.searchParams.get("farmId"));
      return current ? current(farmId) : HttpResponse.json(currentFor(farmId));
    }),
    http.get("/api/weather/forecast", ({ request }) => {
      const url = new URL(request.url);
      requests.push(url);
      const farmId = Number(url.searchParams.get("farmId"));
      return forecast ? forecast(farmId) : HttpResponse.json(forecastFor(farmId));
    }),
  );
  return requests;
}

describe("Weather page", () => {
  it("loads the current weather and the forecast of the first farm through the gateway", async () => {
    const requests = mockApi();

    render(<Weather />);

    expect(await screen.findByText("21.5 °C")).toBeInTheDocument();
    expect(await screen.findByText("Moderate rain")).toBeInTheDocument();
    expect(screen.getByText("70 %")).toBeInTheDocument();
    expect(screen.getByText("Marrakech, Morocco")).toBeInTheDocument();
    // Toutes les requêtes passent par le gateway, avec farmId pour seul paramètre (aucune clé).
    requests.forEach((url) => {
      expect(url.origin).toBe(window.location.origin);
      expect(url.pathname.startsWith("/api/weather/")).toBe(true);
      expect([...url.searchParams.keys()]).toEqual(["farmId"]);
      expect(url.searchParams.get("farmId")).toBe("1");
    });
  });

  it("loads the weather of another farm when it is selected", async () => {
    const requests = mockApi();
    const user = userEvent.setup();

    render(<Weather />);
    await screen.findByText("21.5 °C");
    await user.selectOptions(screen.getByLabelText("Farm"), "2");

    expect(await screen.findByText("24 °C")).toBeInTheDocument();
    expect(requests.some((url) => url.searchParams.get("farmId") === "2")).toBe(true);
  });

  it("shows the backend message on a 500 error", async () => {
    mockApi({
      current: () => errorBody(500, "Unexpected weather error"),
      forecast: () => errorBody(500, "Unexpected weather error"),
    });

    render(<Weather />);

    expect(await screen.findByRole("alert")).toHaveTextContent("Unexpected weather error");
  });

  it("explains when the weather provider is unavailable", async () => {
    mockApi({
      current: () => errorBody(503, "Weather provider unavailable"),
      forecast: () => errorBody(503, "Weather provider unavailable"),
    });

    render(<Weather />);

    // Une seule alerte même si les deux appels échouent pour la même raison.
    expect(await screen.findByRole("alert")).toHaveTextContent(/weather provider is unavailable/);
    expect(screen.getAllByRole("alert")).toHaveLength(1);
  });

  it("does not blame the provider when the gateway cannot reach the weather service", async () => {
    mockApi({
      current: () => errorBody(503, "Le service demande est indisponible"),
      forecast: () => errorBody(503, "Le service demande est indisponible"),
    });

    render(<Weather />);

    expect(await screen.findByRole("alert")).toHaveTextContent("Le service demande est indisponible");
    expect(screen.queryByText(/weather provider/)).not.toBeInTheDocument();
  });

  it("keeps the current weather when only the forecast fails", async () => {
    mockApi({ forecast: () => errorBody(429, "Weather request limit reached") });

    render(<Weather />);

    expect(await screen.findByText("21.5 °C")).toBeInTheDocument();
    expect(await screen.findByRole("alert")).toHaveTextContent(/daily weather request limit/);
  });

  it("asks for a location when the farm has none", async () => {
    mockApi({
      current: () => errorBody(422, "Farm location is unavailable"),
      forecast: () => errorBody(422, "Farm location is unavailable"),
    });

    render(<Weather />);

    expect(await screen.findByRole("alert")).toHaveTextContent(/has no location yet/);
  });

  it("explains that a farm is needed when the user has none", async () => {
    mockApi({ farmList: [] });

    render(<Weather />);

    expect(await screen.findByRole("heading", { name: "No farm yet" })).toBeInTheDocument();
  });

  it("refreshes the weather", async () => {
    let calls = 0;
    mockApi({
      current: (farmId) => {
        calls += 1;
        return HttpResponse.json(currentFor(farmId, { temperature: calls === 1 ? 21.5 : 22.8 }));
      },
    });
    const user = userEvent.setup();

    render(<Weather />);
    await screen.findByText("21.5 °C");
    await user.click(screen.getByRole("button", { name: "Refresh" }));

    expect(await screen.findByText("22.8 °C")).toBeInTheDocument();
    await waitFor(() => expect(calls).toBe(2));
  });
});