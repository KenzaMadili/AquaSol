import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { render, screen, waitFor, within } from "@testing-library/react";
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
  energyProduced: 80.3,
  powerUnit: "W",
  energyUnit: "Wh",
  measuredAt: "2026-11-22T12:00:00Z",
  dataStatus: "AVAILABLE",
};

const availability = {
  installationId: "solar-system-1",
  producedEnergy: 24000,
  consumedEnergy: 150,
  storedEnergy: 18000,
  availableEnergy: 18000,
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

const measurements = [point(1, "POWER", 3000), point(0, "POWER", 3500)];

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
  // Seule l'horloge est figée (à midi) : les promesses et MSW restent réels.
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ["Date"] });
    vi.setSystemTime(NOON);
  });
  afterEach(() => vi.useRealTimers());

  it("shows the figures and the power curve of the last 24 hours", async () => {
    let availabilityParams;
    let historyParams;
    mockSolarApi({
      onAvailability: (params) => (availabilityParams = params),
      onHistory: (params) => { if (params.get("type")) historyParams = params; },
    });

    render(<SolarEnergy />);

    expect(await screen.findByText("4,820.5 W")).toBeInTheDocument();
    expect(await screen.findByText("24 kWh")).toBeInTheDocument();
    expect(screen.getByText("18 kWh")).toBeInTheDocument();
    expect(screen.getByText("150 Wh")).toBeInTheDocument();
    expect(screen.getByText("Live")).toBeInTheDocument();
    expect(await screen.findByRole("figure", { name: "Solar power over time" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "24 h" })).toHaveAttribute("aria-pressed", "true");
    // Temps réel : la période se compte depuis maintenant, et seules les mesures de puissance sont chargées.
    expect(availabilityParams.get("to")).toBe("2026-11-22T12:00:00.000Z");
    expect(availabilityParams.get("from")).toBe("2026-11-21T12:00:00.000Z");
    expect(historyParams.get("type")).toBe("POWER");
  });

  it("lists the readings of the period, newest first, one row per time", async () => {
    const tableParams = [];
    mockSolarApi({
      history: [point(1, "POWER", 3000), point(1, "STORAGE", 900), point(0, "POWER", 3500), point(0, "ENERGY", 58.3)],
      onHistory: (params) => { if (!params.get("type")) tableParams.push(params); },
    });

    render(<SolarEnergy />);

    const table = await screen.findByRole("table", { name: "Solar readings" });
    // Le tableau s'affiche avant ses lignes : on attend que les relevés soient chargés
    await within(table).findByText("3,500 W");
    const rows = within(table).getAllByRole("row");
    expect(rows).toHaveLength(3); // en-tête + 2 relevés
    expect(rows[1]).toHaveTextContent("3,500 W");
    expect(rows[1]).toHaveTextContent("58.3 Wh");
    expect(rows[2]).toHaveTextContent("900 Wh");
    expect(tableParams[0].get("size")).toBe("40");
    expect(tableParams[0].get("sort")).toBe("measuredAt,desc");
  });

  it("warns when the last reading is old", async () => {
    mockSolarApi({ productionResponse: () => HttpResponse.json({ ...production, dataStatus: "STALE" }) });

    render(<SolarEnergy />);

    expect(await screen.findByText(/No reading since/)).toBeInTheDocument();
  });

  it("says when there is no sun", async () => {
    mockSolarApi({ productionResponse: () => HttpResponse.json({ ...production, currentPower: 0 }) });

    render(<SolarEnergy />);

    expect(await screen.findByText("No sun right now")).toBeInTheDocument();
  });

  it("shows the installation selector only when there are several installations", async () => {
    mockSolarApi({ installationList: [...installations, { installationId: "solar-system-2", farmId: 1 }] });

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

  it("refreshes the latest reading and the period", async () => {
    let calls = 0;
    const historyCalls = [];
    mockSolarApi({
      productionResponse: () => {
        calls += 1;
        return HttpResponse.json(calls === 1 ? production : { ...production, currentPower: 2500 });
      },
      onHistory: (params) => { if (params.get("type")) historyCalls.push(calls); },
    });
    const user = userEvent.setup();

    render(<SolarEnergy />);
    await screen.findByText("4,820.5 W");
    await waitFor(() => expect(historyCalls).toHaveLength(1));
    await user.click(screen.getByRole("button", { name: "Refresh" }));

    expect(await screen.findByText("2,500 W")).toBeInTheDocument();
    await waitFor(() => expect(historyCalls).toHaveLength(2));
  });

  it("reloads the curve when another period is chosen", async () => {
    const fromValues = [];
    mockSolarApi({ onHistory: (params) => fromValues.push(params.get("from")) });
    const user = userEvent.setup();

    render(<SolarEnergy />);
    await screen.findByRole("figure", { name: "Solar power over time" });
    await user.click(screen.getByRole("button", { name: "6 h" }));

    await waitFor(() => expect(fromValues).toContain("2026-11-22T06:00:00.000Z"));
    expect(screen.getByRole("button", { name: "6 h" })).toHaveAttribute("aria-pressed", "true");
    expect(screen.getByText("Produced · 6 h")).toBeInTheDocument();
  });
});
