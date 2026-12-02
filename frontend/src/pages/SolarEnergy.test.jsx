import { describe, expect, it } from "vitest";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { server } from "../test/server";
import SolarEnergy from "./SolarEnergy";

const BASE = "/api/solar/installations/solar-system-1";
const NOON = Date.UTC(2026, 10, 22, 12);

const installations = [{ installationId: "solar-system-1", farmId: 1, firstSeenAt: "2026-11-20T10:00:00Z" }];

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

function point(minutesBefore, type, value) {
  return {
    measurementId: `${type}-${minutesBefore}`,
    installationId: "solar-system-1",
    value,
    measurementType: type,
    unit: type === "POWER" ? "W" : "Wh",
    measuredAt: new Date(NOON - minutesBefore * 60_000).toISOString(),
  };
}

const measurements = [
  point(15, "POWER", 3000),
  point(15, "ENERGY", 750),
  point(0, "POWER", 3500),
  point(0, "ENERGY", 875),
];

// Le backend renvoie les mesures de la plus récente à la plus ancienne (sort=measuredAt,desc).
function historyPage(items) {
  return {
    installationId: "solar-system-1",
    measurements: [...items].reverse(),
    totalElements: items.length,
    page: 0,
    size: 200,
    totalPages: items.length ? 1 : 0,
  };
}

function mockSolarApi({
  installationList = installations,
  productionResponse = () => HttpResponse.json(production),
  history = measurements,
  onAvailability,
  onHistory,
} = {}) {
  server.use(
    // La page charge aussi les fermes (pour le formulaire d'enregistrement d'une installation).
    http.get("/api/farms", () => HttpResponse.json([{ id: 1, name: "Ferme Nord", location: "Marrakech" }])),
    http.get("/api/solar/installations", () => HttpResponse.json(installationList)),
    http.get(`${BASE}/production`, productionResponse),
    http.get(`${BASE}/availability`, ({ request }) => {
      onAvailability?.(new URL(request.url).searchParams);
      return HttpResponse.json(availability);
    }),
    http.get(`${BASE}/history`, ({ request }) => {
      onHistory?.(new URL(request.url).searchParams);
      return HttpResponse.json(historyPage(history));
    }),
  );
}

describe("SolarEnergy page", () => {
  it("shows production, availability and history from the APIs", async () => {
    let availabilityParams;
    mockSolarApi({ onAvailability: (params) => (availabilityParams = params) });

    render(<SolarEnergy />);

    expect(await screen.findByText("4,820.5 W")).toBeInTheDocument();
    expect(await screen.findByText("24,000 Wh")).toBeInTheDocument();
    expect(screen.getByText(/Not calculable/)).toBeInTheDocument();
    expect(screen.getByRole("figure", { name: "Solar power over time" })).toBeInTheDocument();
    expect(screen.getByRole("table", { name: "Solar measurement history" })).toBeInTheDocument();
    expect(screen.getByText("3,500 W")).toBeInTheDocument();
    expect(screen.getByText("875 Wh")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "24 h" })).toHaveAttribute("aria-pressed", "true");
    // La période se compte depuis la dernière mesure, pas depuis l'horloge réelle.
    expect(availabilityParams.get("to")).toBe(production.measuredAt); // la date du backend, sans conversion
    expect(availabilityParams.get("from")).toBe("2026-11-21T12:00:00.000Z");
  });

  it("lists the installations returned by the backend", async () => {
    mockSolarApi();

    render(<SolarEnergy />);

    expect(await screen.findByRole("option", { name: "solar-system-1 — farm #1" })).toBeInTheDocument();
  });

  it("explains when no installation is linked to the user's farms", async () => {
    mockSolarApi({ installationList: [] });

    render(<SolarEnergy />);

    expect(await screen.findByRole("heading", { name: "No solar installation yet" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Refresh" })).toBeDisabled();
  });

  it("explains when the installation has no data yet", async () => {
    mockSolarApi({
      productionResponse: () =>
        HttpResponse.json({ status: 404, message: "Solar installation not found" }, { status: 404 }),
    });

    render(<SolarEnergy />);

    expect(await screen.findByRole("heading", { name: "No solar data yet" })).toBeInTheDocument();
  });

  it("tells the user when the period has no measurements", async () => {
    mockSolarApi({ history: [] });

    render(<SolarEnergy />);

    expect(await screen.findByText("No measurements in this period.")).toBeInTheDocument();
    expect(screen.queryByRole("figure")).not.toBeInTheDocument();
  });

  it("shows the API error message", async () => {
    mockSolarApi({
      productionResponse: () =>
        HttpResponse.json({ status: 500, message: "Solar service unavailable" }, { status: 500 }),
    });

    render(<SolarEnergy />);

    expect(await screen.findByRole("alert")).toHaveTextContent("Solar service unavailable");
  });

  it("shows a permission message on 403", async () => {
    mockSolarApi({ productionResponse: () => new HttpResponse(null, { status: 403 }) });

    render(<SolarEnergy />);

    expect(await screen.findByRole("alert")).toHaveTextContent(/do not have permission/);
  });

  it("refreshes the data and reloads the period from the new measurement", async () => {
    let calls = 0;
    const historyCalls = [];
    mockSolarApi({
      productionResponse: () => {
        calls += 1;
        return HttpResponse.json(
          calls === 1
            ? production
            : { ...production, currentPower: 2500, measuredAt: "2026-11-22T12:15:00Z" },
        );
      },
      onHistory: (params) => historyCalls.push(params.get("to")),
    });
    const user = userEvent.setup();

    render(<SolarEnergy />);
    await screen.findByText("4,820.5 W");
    await user.click(screen.getByRole("button", { name: "Refresh" }));

    expect(await screen.findByText("2,500 W")).toBeInTheDocument();
    await waitFor(() => expect(historyCalls).toContain("2026-11-22T12:15:00Z"));
  });

  it("reloads the history when another period is chosen", async () => {
    const fromValues = [];
    mockSolarApi({ onHistory: (params) => fromValues.push(params.get("from")) });
    const user = userEvent.setup();

    render(<SolarEnergy />);
    await screen.findByRole("table", { name: "Solar measurement history" });
    await user.click(screen.getByRole("button", { name: "6 h" }));

    await waitFor(() => expect(fromValues).toContain("2026-11-22T06:00:00.000Z"));
    expect(screen.getByRole("button", { name: "6 h" })).toHaveAttribute("aria-pressed", "true");
  });

  it("keeps the backend precision for the end of the period", async () => {
    let historyParams;
    mockSolarApi({
      productionResponse: () =>
        HttpResponse.json({ ...production, measuredAt: "2026-11-22T12:00:00.345678Z" }),
      onHistory: (params) => (historyParams = params),
    });

    render(<SolarEnergy />);

    // Une conversion en Date JS donnerait ".345Z", soit une borne juste avant la dernière mesure.
    await waitFor(() => expect(historyParams.get("to")).toBe("2026-11-22T12:00:00.345678Z"));
  });
});