import { describe, expect, it } from "vitest";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { server } from "../test/server";
import Alerts from "./Alerts";

const alerts = [
  { id: 1, farmId: 1, alertType: "WATER_LEVEL_CRITICAL", severity: "CRITICAL", status: "NEW", message: "Critical water level.", createdAt: "2026-12-02T06:20:00Z" },
  { id: 2, farmId: 1, alertType: "SOIL_TOO_DRY", severity: "HIGH", status: "NEW", message: "Soil too dry on P1.", createdAt: "2026-12-02T06:16:00Z" },
  { id: 3, farmId: 1, alertType: "IRRIGATION_COMPLETED", severity: "INFO", status: "READ", message: "Irrigation completed.", createdAt: "2026-12-02T06:00:00Z" },
];

function useAlerts(items = alerts) {
  const patched = [];
  server.use(
    http.get("/api/alerts", () => HttpResponse.json({ items, page: 0, size: 50, totalElements: items.length, totalPages: 1 })),
    http.patch("/api/alerts/:id/status", async ({ params, request }) => {
      const body = await request.json();
      patched.push(Number(params.id));
      const alert = items.find((item) => item.id === Number(params.id));
      return HttpResponse.json({ ...alert, status: body.status });
    }),
  );
  return patched;
}

describe("Alerts page", () => {
  it("shows unread alerts first with the unread and critical counts", async () => {
    useAlerts();
    render(<Alerts />);

    expect(await screen.findByText("Critical water level.")).toBeInTheDocument();
    expect(screen.getByText("Soil too dry on P1.")).toBeInTheDocument();
    expect(screen.queryByText("Irrigation completed.")).not.toBeInTheDocument();
    expect(screen.getByText("2 unread")).toBeInTheDocument();
    expect(screen.getByText("1 critical")).toBeInTheDocument();
    expect(screen.queryByText(/Farm #/)).not.toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "All" }));
    expect(screen.getByText("Irrigation completed.")).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "Critical" }));
    expect(screen.getAllByRole("listitem")).toHaveLength(1);
  });

  it("marks one alert as read", async () => {
    const patched = useAlerts();
    render(<Alerts />);

    const row = (await screen.findByText("Soil too dry on P1.")).closest("li");
    await userEvent.click(within(row).getByRole("button", { name: "Mark as read" }));

    expect(await screen.findByText("1 unread")).toBeInTheDocument();
    expect(patched).toEqual([2]);
    expect(screen.queryByText("Soil too dry on P1.")).not.toBeInTheDocument();
  });

  it("marks all unread alerts as read", async () => {
    const patched = useAlerts();
    render(<Alerts />);

    await userEvent.click(await screen.findByRole("button", { name: "Mark all read" }));

    expect(await screen.findByText("All caught up.")).toBeInTheDocument();
    expect(patched.sort()).toEqual([1, 2]);
    expect(screen.getByText("0 unread")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Mark all read" })).not.toBeInTheDocument();
  });

  it("shows the farm only when alerts come from several farms", async () => {
    useAlerts([alerts[0], { ...alerts[1], farmId: 2 }]);
    render(<Alerts />);

    expect(await screen.findByText(/Farm #2/)).toBeInTheDocument();
  });
});
