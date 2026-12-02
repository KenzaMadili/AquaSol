import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter } from "react-router";
import { describe, expect, it } from "vitest";
import Irrigation from "./Irrigation";
import { server } from "../test/server";

const READY = {
  id: 51, farmId: 1, parcelId: 10, parcelName: "North field", irrigationNeeded: true,
  suggestedDurationMinutes: 25, suggestedWaterVolumeLiters: 400, reason: "Soil moisture is low.",
  status: "READY", generatedAt: "2026-11-24T10:00:00Z", soilMoisturePercent: 18,
  soilMeasurementAt: "2026-11-24T09:45:00Z", weatherSummary: "No rain expected",
};

function mockIrrigation({ recommendations = [], startStatus = 201, running = false, onApply, waterConsumption = [], historyWaterVolume = 250 } = {}) {
  const calls = { starts: 0, stops: 0, scheduleBody: null, applyBody: null };
  server.use(
    http.get("/api/farms", () => HttpResponse.json([{ id: 1, name: "Green Valley" }])),
    http.get("/api/farms/1/parcels", () => HttpResponse.json([{ id: 10, name: "North field" }])),
    http.get("/api/irrigation/pumps", () => HttpResponse.json([{ pumpId: 7, status: running ? "RUNNING" : "AVAILABLE", associatedParcelId: 10, activeIrrigationId: running ? 4 : null, stale: false, message: "Pump ready" }])),
    http.get("/api/irrigations/schedules", () => HttpResponse.json([{ id: 22, parcelId: 10, scheduledAt: "2026-11-25T09:00:00Z", durationMinutes: 30, status: "SCHEDULED" }])),
    http.get("/api/irrigation/history", () => HttpResponse.json({ farmId: 1, parcelId: 10, operations: [{ irrigationId: 4, parcelId: 10, operationType: "MANUAL", status: running ? "RUNNING" : "COMPLETED", startedAt: "2026-11-23T08:00:00Z", durationMinutes: 18, waterVolume: historyWaterVolume }], totalElements: 1, page: 0, size: 20, totalPages: 1 })),
    http.get("/api/irrigation/recommendations", () => HttpResponse.json(recommendations)),
    http.get("/api/water/irrigation-consumption", () => HttpResponse.json(waterConsumption)),
    http.get("/api/irrigation/recommendations/51", () => HttpResponse.json(READY)),
    http.post("/api/irrigations/start", () => {
      calls.starts += 1;
      return startStatus === 201
        ? HttpResponse.json({ id: 6, status: "RUNNING", message: "Started" }, { status: startStatus })
        : HttpResponse.json({ message: "Pump is already busy." }, { status: startStatus });
    }),
    http.post("/api/irrigations/4/stop", () => {
      calls.stops += 1;
      return HttpResponse.json({ irrigationId: 4, status: "STOPPED", message: "Stopped" });
    }),
    http.post("/api/irrigations/schedules", async ({ request }) => {
      calls.scheduleBody = await request.json();
      return HttpResponse.json({ id: 23, status: "SCHEDULED", message: "Schedule saved" }, { status: 201 });
    }),
    http.post("/api/irrigation/recommendations/51/apply", async ({ request }) => {
      calls.applyBody = await request.json();
      onApply?.();
      return HttpResponse.json({ recommendationId: 51, irrigationId: 6, status: "APPLIED", executionMode: "IMMEDIATE", message: "Recommendation applied" });
    }),
  );
  return calls;
}

function renderPage() {
  render(<MemoryRouter><Irrigation /></MemoryRouter>);
}

describe("Irrigation page", () => {
  it("loads the pump, schedule and history for the selected parcel", async () => {
    mockIrrigation();
    renderPage();

    expect(await screen.findByText("Pump: AVAILABLE")).toBeInTheDocument();
    expect(screen.getByText("Pump ready")).toBeInTheDocument();
    expect(screen.getByText("Scheduled operations")).toBeInTheDocument();
    expect(screen.getByText("MANUAL")).toBeInTheDocument();
    expect(screen.getByText("250 L")).toBeInTheDocument();
  });

  it("shows synchronized water consumption in the matching irrigation history row", async () => {
    mockIrrigation({ historyWaterVolume: null, waterConsumption: [{ irrigationId: 4, consumedLiters: 10.2, syncStatus: "SYNCHRONIZED" }] });
    renderPage();

    expect(await screen.findByText("10.2 L")).toBeInTheDocument();
  });

  it("explains when no water sensor readings covered an irrigation", async () => {
    mockIrrigation({ historyWaterVolume: null, waterConsumption: [{ irrigationId: 4, consumedLiters: null, syncStatus: "NO_SENSOR_WINDOW" }] });
    renderPage();

    expect(await screen.findByText("No sensor data")).toBeInTheDocument();
  });

  it("asks before starting and shows success only after the API accepts the command", async () => {
    const calls = mockIrrigation();
    const user = userEvent.setup();
    renderPage();

    await user.click(await screen.findByRole("button", { name: "Start irrigation" }));
    expect(calls.starts).toBe(0);
    const dialog = screen.getByRole("alertdialog");
    await user.click(within(dialog).getByRole("button", { name: "Confirm start" }));

    expect(await screen.findByRole("status")).toHaveTextContent("Started");
    expect(calls.starts).toBe(1);
  });

  it("keeps the API conflict visible instead of claiming that irrigation started", async () => {
    const calls = mockIrrigation({ startStatus: 409 });
    const user = userEvent.setup();
    renderPage();

    await user.click(await screen.findByRole("button", { name: "Start irrigation" }));
    await user.click(within(screen.getByRole("alertdialog")).getByRole("button", { name: "Confirm start" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Pump is already busy.");
    expect(screen.queryByText("Irrigation started.")).not.toBeInTheDocument();
    expect(calls.starts).toBe(1);
  });

  it("confirms a stop and waits for the API response", async () => {
    const calls = mockIrrigation({ running: true });
    const user = userEvent.setup();
    renderPage();

    await user.click(await screen.findByRole("button", { name: "Stop irrigation" }));
    expect(calls.stops).toBe(0);
    await user.click(within(screen.getByRole("alertdialog")).getByRole("button", { name: "Confirm stop" }));

    expect(await screen.findByRole("status")).toHaveTextContent("Stopped");
    expect(calls.stops).toBe(1);
  });

  it("submits a scheduled irrigation with the selected parcel and duration", async () => {
    const calls = mockIrrigation();
    const user = userEvent.setup();
    renderPage();
    await screen.findByText("Pump ready");

    const scheduledAt = new Date();
    scheduledAt.setSeconds(0, 0);
    scheduledAt.setMinutes(scheduledAt.getMinutes() + 60);
    const localDate = new Date(scheduledAt.getTime() - scheduledAt.getTimezoneOffset() * 60000).toISOString().slice(0, 16);
    fireEvent.change(screen.getByLabelText("Start date and time"), { target: { value: localDate } });
    await user.type(screen.getByLabelText("Duration (minutes)"), "20");
    await user.click(screen.getByRole("button", { name: "Create schedule" }));

    await waitFor(() => expect(calls.scheduleBody).toMatchObject({ farmId: 1, parcelId: 10, durationMinutes: 20 }));
    expect(new Date(calls.scheduleBody.scheduledAt).getTime()).toBe(scheduledAt.getTime());
    expect(await screen.findByRole("status")).toHaveTextContent("Schedule saved");
  });

  it("shows saved recommendation details and requires explicit confirmation to apply", async () => {
    const calls = mockIrrigation({ recommendations: [READY] });
    const user = userEvent.setup();
    renderPage();

    await user.click(await screen.findByRole("button", { name: "Details" }));
    expect(await screen.findAllByText("Soil moisture is low.")).toHaveLength(2);
    await user.click(screen.getByRole("button", { name: "Apply now…" }));
    expect(calls.applyBody).toBeNull();
    const dialog = screen.getByRole("alertdialog");
    await user.click(within(dialog).getByRole("button", { name: "Confirm application" }));

    await waitFor(() => expect(calls.applyBody).toEqual({ executionMode: "IMMEDIATE", confirmation: true }));
    expect(await screen.findByRole("status")).toHaveTextContent("Recommendation applied");
  });
});
