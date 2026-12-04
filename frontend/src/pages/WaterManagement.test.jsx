import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter } from "react-router";
import { describe, expect, it } from "vitest";
import WaterManagement from "./WaterManagement";
import { server } from "../test/server";

const LAST = "2026-11-12T08:45:00Z";

const LEVEL = {
  tankId: "tank-1",
  timestamp: LAST,
  capacityLiters: 1000,
  levelLiters: 550,
  levelPercent: 55,
  criticalLevelPercent: 20,
  belowCriticalLevel: false,
};

const AVAILABILITY = {
  tankId: "tank-1",
  timestamp: LAST,
  availableLiters: 400,
  consumptionLitersPerHour: 30,
  consumedLitersLast24h: 720,
  windowStart: "2026-11-11T08:45:00Z",
};

const POINTS = [
  { timestamp: "2026-11-12T08:44:50Z", levelLiters: 560, levelPercent: 56, availableLiters: 410, consumptionLitersPerHour: 28 },
  { timestamp: "2026-11-12T08:44:55Z", levelLiters: 555, levelPercent: 55.5, availableLiters: 405, consumptionLitersPerHour: 30 },
  { timestamp: LAST, levelLiters: 550, levelPercent: 55, availableLiters: 400, consumptionLitersPerHour: 32 },
];

function historyOf(points, { totalInPeriod = points.length, sampled = false } = {}) {
  return {
    tankId: "tank-1",
    from: "2026-11-12T07:45:00Z",
    to: LAST,
    count: points.length,
    totalInPeriod,
    sampled,
    points,
  };
}

/** Declares the three Water Service endpoints and records the history requests. */
function mockWaterApi({ level = LEVEL, availability = AVAILABILITY, history = historyOf(POINTS) } = {}) {
  const historyRequests = [];
  server.use(
    http.get("/api/farms", () => HttpResponse.json([{ id: 1, name: "Test farm" }])),
    http.get("/api/water/reservoirs", () => HttpResponse.json([])),
    http.get("/api/water/pump/status", () => HttpResponse.json({ pumping: true, storedEnergyWh: 1234.4 })),
    http.get("/api/water/irrigation-consumption", () => HttpResponse.json([])),
    http.get("/api/water/level", () => HttpResponse.json(level)),
    http.get("/api/water/availability", () => HttpResponse.json(availability)),
    http.get("/api/water/history", ({ request }) => {
      historyRequests.push(new URL(request.url));
      return HttpResponse.json(history);
    }),
  );
  return historyRequests;
}

function renderPage() {
  render(
    <MemoryRouter>
      <WaterManagement />
    </MemoryRouter>,
  );
}

describe("Water management — data", () => {
  it("shows the level, the availability, the chart and the history", async () => {
    mockWaterApi();
    renderPage();

    expect(await screen.findByText("55%")).toBeInTheDocument();
    expect(screen.getByText("400 L")).toBeInTheDocument();
    expect(screen.getByText("30 L/h")).toBeInTheDocument();
    expect(screen.getByText("720 L")).toBeInTheDocument();

    expect(await screen.findByRole("figure", { name: "Water consumption over time" })).toBeInTheDocument();
    const table = screen.getByRole("table");
    // One header row and three measurements
    expect(within(table).getAllByRole("row")).toHaveLength(4);
  });

  it("asks the history from the latest measurement for the selected period", async () => {
    const historyRequests = mockWaterApi();
    const user = userEvent.setup();
    renderPage();

    await screen.findByRole("table");
    expect(historyRequests[0].searchParams.get("from")).toBe("2026-11-12T07:45:00.000Z");
    expect(historyRequests[0].searchParams.get("limit")).toBe("1000");

    await user.selectOptions(screen.getByLabelText("Period"), "Last 15 minutes");

    await screen.findByRole("table");
    expect(historyRequests.at(-1).searchParams.get("from")).toBe("2026-11-12T08:30:00.000Z");
  });

  it("reloads the data when the user clicks Refresh", async () => {
    let calls = 0;
    mockWaterApi();
    server.use(
      http.get("/api/water/level", () => {
        calls += 1;
        return HttpResponse.json(calls === 1 ? LEVEL : { ...LEVEL, levelLiters: 600, levelPercent: 60 });
      }),
    );
    const user = userEvent.setup();
    renderPage();

    await screen.findByText("55%");
    await user.click(screen.getByRole("button", { name: "Refresh" }));

    expect(await screen.findByText("60%")).toBeInTheDocument();
    expect(calls).toBe(2);
  });

  it("supports a seven-day analytics period using the latest sensor timestamp", async () => {
    const requests = mockWaterApi();
    const user = userEvent.setup();
    renderPage();
    await screen.findByRole("table");
    await user.selectOptions(screen.getByLabelText("Period"), "Last 7 days");
    await screen.findByRole("table");
    expect(requests.at(-1).searchParams.get("from")).toBe("2026-11-05T08:45:00.000Z");
    expect(requests.at(-1).searchParams.get("to")).toBeNull();
  });
});

// Requêtes annexes de la page (fermes, pompe de remplissage), pour les tests qui ne passent pas par mockWaterApi.
function sideRequests() {
  return [
    http.get("/api/farms", () => HttpResponse.json([])),
    http.get("/api/water/pump/status", () => HttpResponse.json({ pumping: false, storedEnergyWh: 0 })),
  ];
}

describe("Water management — empty states and errors", () => {
  it("shows the empty state when no measurement has been received", async () => {
    server.use(
      http.get("/api/water/level", () => HttpResponse.json({ message: "Aucune mesure" }, { status: 404 })),
      http.get("/api/water/availability", () => HttpResponse.json({ message: "Aucune mesure" }, { status: 404 })),
      ...sideRequests(),
    );
    renderPage();

    expect(await screen.findByText("No water measurement yet")).toBeInTheDocument();
  });

  it("shows the backend error message", async () => {
    server.use(
      http.get("/api/water/level", () => HttpResponse.json({ message: "Service unavailable" }, { status: 503 })),
      http.get("/api/water/availability", () => HttpResponse.json({ message: "Service unavailable" }, { status: 503 })),
      ...sideRequests(),
    );
    renderPage();

    expect(await screen.findByRole("alert")).toHaveTextContent("Service unavailable");
  });

  it("shows a message when the period has no measurement", async () => {
    mockWaterApi({ history: historyOf([]) });
    renderPage();

    expect(await screen.findByText("No measurement in this period.")).toBeInTheDocument();
  });

  it("tells the user when the history is sampled by the backend", async () => {
    mockWaterApi({ history: historyOf(POINTS, { totalInPeriod: 17280, sampled: true }) });
    renderPage();

    expect(await screen.findByText(/3 of 17,280 measurements shown/)).toBeInTheDocument();
  });;

  it("shows the real state of the refill pump, even when it started by itself", async () => {
    mockWaterApi();
    renderPage();

    expect(await screen.findByText("Running")).toBeInTheDocument();
    expect(screen.getByText("Refill pump running")).toBeInTheDocument();
    expect(screen.getByText("1,234 Wh solar stored")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Stop pump" })).toBeEnabled();
  });
});
