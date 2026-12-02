import { describe, expect, it } from "vitest";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router";
import { http, HttpResponse } from "msw";
import { server } from "../test/server";
import Dashboard from "./Dashboard";

const fullDashboard = {
  generatedAt: "2026-11-25T09:00:00Z",
  farmSummary: {
    id: 1,
    name: "Ferme Nord",
    location: "Marrakech",
    areaHectares: 12.5,
    parcels: { status: "AVAILABLE", data: [{ id: 1, name: "P1", areaHectares: 4 }] },
  },
  waterSummary: {
    status: "PARTIAL",
    reason: "TANK_NOT_FARM_SCOPED",
    asOf: "2026-11-25T08:59:55Z",
    data: {
      tankId: "tank-1",
      levelPercent: 77,
      levelLiters: 7700,
      capacityLiters: 10000,
      criticalLevelPercent: 20,
      belowCriticalLevel: false,
      availableLiters: 6700,
      consumptionLitersPerHour: 120,
    },
  },
  solarSummary: {
    status: "AVAILABLE",
    asOf: "2026-11-25T09:00:00Z",
    data: { installationCount: 1, currentPower: 4200, powerUnit: "W", lastIntervalEnergy: 70, energyUnit: "Wh" },
  },
  weatherSummary: {
    status: "AVAILABLE",
    asOf: "2026-11-25T08:45:00Z",
    data: {
      location: "Marrakech, Morocco",
      temperature: 18.1,
      humidity: 57,
      windSpeed: 3.6,
      precipitation: 0,
      weatherCondition: "Partly cloudy",
      observedAt: "2026-11-25T08:45:00Z",
      source: "WeatherAPI.com",
    },
  },
  irrigationSummary: { status: "AVAILABLE", data: { runningCount: 0, scheduledCount: 1, recentOperations: [] } },
  recentAlerts: { status: "AVAILABLE", data: [] },
  dataAvailability: {
    parcels: "AVAILABLE",
    waterSummary: "PARTIAL",
    solarSummary: "AVAILABLE",
    weatherSummary: "AVAILABLE",
    irrigationSummary: "AVAILABLE",
    recentAlerts: "AVAILABLE",
  },
};

const farms = [{ id: 1, name: "Ferme Nord" }];

// Faux backend : fermes + tableau de bord ; on garde les farmId demandés.
function mockApi({ dashboard = () => HttpResponse.json(fullDashboard), farmList = farms, soil = () => HttpResponse.json([]) } = {}) {
  const requestedFarmIds = [];
  server.use(
    http.get("/api/farms", () => HttpResponse.json(farmList)),
    http.get("/api/irrigation/soil", soil),
    http.get("/api/dashboard", ({ request }) => {
      requestedFarmIds.push(new URL(request.url).searchParams.get("farmId"));
      return dashboard();
    }),
  );
  return requestedFarmIds;
}

const renderPage = () =>
  render(
    <MemoryRouter>
      <Dashboard />
    </MemoryRouter>,
  );

describe("Dashboard page", () => {
  it("shows a loading state first", () => {
    mockApi();
    renderPage();

    expect(screen.getByText("Loading...")).toBeInTheDocument();
  });

  it("calls the dashboard API and renders every section", async () => {
    mockApi();
    renderPage();

    expect(await screen.findByRole("heading", { level: 1, name: "Ferme Nord" })).toBeInTheDocument();
    expect(screen.getByText("77 %")).toBeInTheDocument();
    expect(screen.getByText("4,200 W")).toBeInTheDocument();
    expect(screen.getByText("18.1 °C")).toBeInTheDocument();
    expect(screen.getByText("No recent alerts.")).toBeInTheDocument();
    expect(screen.getByText("The water tank is not linked to this farm yet.")).toBeInTheDocument();
    expect(screen.getByText(/1 section is incomplete/)).toBeInTheDocument();
  });

  it("keeps the other cards when some sections are missing", async () => {
    mockApi({
      dashboard: () =>
        HttpResponse.json({
          ...fullDashboard,
          solarSummary: { status: "UNAVAILABLE", reason: "UNREACHABLE" },
          weatherSummary: { status: "NO_DATA", reason: "NO_DATA_FROM_SERVICE" },
          dataAvailability: { ...fullDashboard.dataAvailability, solarSummary: "UNAVAILABLE", weatherSummary: "NO_DATA" },
        }),
    });
    renderPage();

    expect(await screen.findByText("77 %")).toBeInTheDocument();
    expect(screen.getByText("This information is unavailable right now.")).toBeInTheDocument();
    expect(screen.getByText("No data yet.")).toBeInTheDocument();
    expect(screen.getByText("The service could not be reached.")).toBeInTheDocument();
    expect(screen.getByText(/3 sections are incomplete/)).toBeInTheDocument();
  });

  it("shows the backend message on a 500 error", async () => {
    mockApi({
      dashboard: () => HttpResponse.json({ status: 500, message: "Dashboard failure" }, { status: 500 }),
    });
    renderPage();

    expect(await screen.findByRole("alert")).toHaveTextContent("Dashboard failure");
  });

  it("explains a farm service outage (503)", async () => {
    mockApi({ dashboard: () => HttpResponse.json({ status: 503 }, { status: 503 }) });
    renderPage();

    expect(await screen.findByRole("alert")).toHaveTextContent(/cannot be identified right now/);
  });

  it("explains when the user has no farm (404 and an empty farm list)", async () => {
    mockApi({ farmList: [], dashboard: () => HttpResponse.json({ status: 404 }, { status: 404 }) });
    renderPage();

    expect(await screen.findByRole("heading", { name: "No farm yet" })).toBeInTheDocument();
  });

  it("does not claim there is no farm when the dashboard itself is not found", async () => {
    mockApi({ dashboard: () => HttpResponse.json({ status: 404 }, { status: 404 }) });
    renderPage();

    expect(await screen.findByRole("alert")).toHaveTextContent(/dashboard is not available/);
    expect(screen.queryByText("No farm yet")).not.toBeInTheDocument();
  });

  it("refreshes the dashboard on demand", async () => {
    const requests = mockApi();
    const user = userEvent.setup();
    renderPage();

    await screen.findByText("77 %");
    await user.click(screen.getByRole("button", { name: "Refresh" }));

    await waitFor(() => expect(requests).toHaveLength(2));
  });

  it("lets the user choose another farm", async () => {
    const requests = mockApi({ farmList: [{ id: 1, name: "Ferme Nord" }, { id: 2, name: "Ferme Sud" }] });
    const user = userEvent.setup();
    renderPage();

    await screen.findByText("77 %");
    await user.selectOptions(await screen.findByLabelText("Farm"), "2");

    await waitFor(() => expect(requests).toContain("2"));
  });

  it("links every module that already has a page", async () => {
    mockApi();
    renderPage();

    await screen.findByText("77 %");
    expect(screen.getByRole("link", { name: /Manage parcels/ })).toHaveAttribute("href", "/farms/1");
    expect(screen.getByRole("link", { name: /Open water management/ })).toHaveAttribute("href", "/water");
    expect(screen.getByRole("link", { name: /Open solar energy/ })).toHaveAttribute("href", "/solar");
    expect(screen.getByRole("link", { name: /Open weather/ })).toHaveAttribute("href", "/weather");
  });

  it("summarises what needs attention, with the soil of each parcel", async () => {
    mockApi({
      dashboard: () => HttpResponse.json({
        ...fullDashboard,
        recentAlerts: { status: "AVAILABLE", data: [{ id: 3, alertType: "WATER_LEVEL_CRITICAL", severity: "CRITICAL", message: "Tank low", createdAt: "2026-11-25T08:00:00Z", status: "NEW" }] },
      }),
      soil: () => HttpResponse.json([
        { parcelId: 1, parcelName: "P1", moisturePercent: 18.5, measuredAt: "2026-11-25T09:00:00Z", thresholdPercent: 30, status: "DRY" },
        { parcelId: 2, parcelName: "P2", moisturePercent: 42, measuredAt: "2026-11-25T09:00:00Z", thresholdPercent: 30, status: "OK" },
      ]),
    });
    renderPage();

    const attention = await screen.findByRole("list", { name: "Needs your attention" });
    expect(await within(attention).findByRole("link", { name: "1 parcel needs water" })).toHaveAttribute("href", "/soil");
    expect(within(attention).getByRole("link", { name: "1 critical alert to review" })).toHaveAttribute("href", "/alerts");
    const soilCard = screen.getByRole("article", { name: "Soil moisture" });
    expect(within(soilCard).getByText("18.5 %")).toBeInTheDocument();
    expect(within(soilCard).getByText("1 too dry")).toBeInTheDocument();
  });

  it("says everything looks good when nothing needs attention", async () => {
    mockApi();
    renderPage();

    expect(await screen.findByText("Everything looks good")).toBeInTheDocument();
  });

  it("keeps the dashboard when the soil cannot be loaded", async () => {
    mockApi({ soil: () => HttpResponse.json({ message: "down" }, { status: 503 }) });
    renderPage();

    expect(await screen.findByText("Soil moisture is unavailable right now.")).toBeInTheDocument();
    expect(screen.getByText("77 %")).toBeInTheDocument();
  });
});
