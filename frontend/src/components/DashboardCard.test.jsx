import { describe, expect, it, vi } from "vitest";
import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import DashboardCard from "./DashboardCard";

// La carte contient un <Link> : il faut un routeur autour pendant le test.
function renderCard(props) {
  return render(
    <MemoryRouter>
      <DashboardCard title="Weather" link={{ to: "/weather", label: "Open weather" }} {...props} />
    </MemoryRouter>,
  );
}

describe("DashboardCard", () => {
  it("shows the data, the status and the quick link", () => {
    renderCard({
      section: { status: "AVAILABLE", data: { temperature: 21 } },
      children: (data) => <p>{data.temperature} °C</p>,
    });

    expect(screen.getByRole("article", { name: "Weather" })).toBeInTheDocument();
    expect(screen.getByText("21 °C")).toBeInTheDocument();
    expect(screen.getByRole("img", { name: "Up to date" })).toBeInTheDocument(); // point vert, sans texte
    expect(screen.getByRole("link", { name: /Open weather/ })).toHaveAttribute("href", "/weather");
  });

  it("shows an empty state without reading missing data", () => {
    const children = vi.fn();
    renderCard({ section: { status: "NO_DATA", reason: "NO_DATA_FROM_SERVICE" }, children });

    expect(screen.getByText("No data yet.")).toBeInTheDocument();
    expect(screen.getByText("The service has no data yet.")).toBeInTheDocument();
    expect(children).not.toHaveBeenCalled();
  });

  it("explains an unavailable section", () => {
    renderCard({ section: { status: "UNAVAILABLE", reason: "TIMEOUT" }, children: vi.fn() });

    expect(screen.getByText("Unavailable")).toBeInTheDocument();
    expect(screen.getByText("This information is unavailable right now.")).toBeInTheDocument();
    expect(screen.getByText("The service took too long to answer.")).toBeInTheDocument();
  });

  it("shows partial data with its explanation and date", () => {
    renderCard({
      section: {
        status: "PARTIAL",
        reason: "TANK_NOT_FARM_SCOPED",
        asOf: "2026-11-25T09:00:00Z",
        data: { levelPercent: 42 },
      },
      children: (data) => <p>{data.levelPercent}%</p>,
    });

    expect(screen.getByText("42%")).toBeInTheDocument();
    expect(screen.getByText("Partial")).toBeInTheDocument();
    expect(screen.getByText("The water tank is not linked to this farm yet.")).toBeInTheDocument();
    expect(screen.getByTitle(/As of/)).toBeInTheDocument();
  });

  it("treats a missing section as unavailable", () => {
    renderCard({ section: undefined, children: vi.fn() });

    expect(screen.getByText("This information is unavailable right now.")).toBeInTheDocument();
  });
});