import { describe, expect, it } from "vitest";
import { http, HttpResponse } from "msw";
import { server } from "../test/server";
import { getCurrentWeather, getWeatherForecast } from "./weatherApi";

// Tout le code source du front (hors tests), lu comme du texte par Vite.
const sources = import.meta.glob(["../**/*.{js,jsx}", "!../**/*.test.{js,jsx}", "!../test/**"], {
  query: "?raw",
  import: "default",
  eager: true,
});

describe("weatherApi", () => {
  it("asks the backend for the current weather of a farm", async () => {
    let url;
    server.use(
      http.get("/api/weather/current", ({ request }) => {
        url = new URL(request.url);
        return HttpResponse.json({ farmId: 7, temperature: 21.5 });
      }),
    );

    const weather = await getCurrentWeather(7);

    expect(url.pathname).toBe("/api/weather/current");
    expect(url.searchParams.get("farmId")).toBe("7");
    expect(weather.temperature).toBe(21.5);
  });

  it("sends the optional forecast range", async () => {
    let params;
    server.use(
      http.get("/api/weather/forecast", ({ request }) => {
        params = new URL(request.url).searchParams;
        return HttpResponse.json({ farmId: 7, forecastItems: [] });
      }),
    );

    await getWeatherForecast(7, { from: "2026-11-24T00:00:00Z", to: "2026-11-25T00:00:00Z" });

    expect(params.get("from")).toBe("2026-11-24T00:00:00Z");
    expect(params.get("to")).toBe("2026-11-25T00:00:00Z");
  });

  it("never sends a provider key and only talks to the gateway", async () => {
    let request;
    server.use(
      http.get("/api/weather/current", ({ request: received }) => {
        request = received;
        return HttpResponse.json({ farmId: 7 });
      }),
    );

    await getCurrentWeather(7);

    const url = new URL(request.url);
    expect(url.origin).toBe(window.location.origin); // pas d'appel direct au fournisseur
    expect([...url.searchParams.keys()]).toEqual(["farmId"]); // aucun paramètre "key"
    expect(request.headers.get("key")).toBeNull();
  });

  it("contains no provider key or provider URL in the frontend code", () => {
    expect(Object.keys(sources).length).toBeGreaterThan(10); // le scan a bien trouvé les fichiers
    Object.entries(sources).forEach(([file, code]) => {
      expect(code, file).not.toMatch(/weatherapi\.com|api\.weatherapi|WEATHER_API_KEY/i);
    });
  });

  it("exposes no weather key through Vite environment variables", () => {
    const suspicious = Object.keys(import.meta.env).filter((name) => /WEATHER|API_KEY/i.test(name));
    expect(suspicious).toEqual([]);
  });
});