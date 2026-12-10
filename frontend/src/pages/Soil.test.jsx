import { describe, expect, it } from "vitest";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router";
import { http, HttpResponse } from "msw";
import { server } from "../test/server";
import Soil from "./Soil";

const farms = [
  { id: 1, name: "North farm", location: "Marrakech" },
  { id: 2, name: "South farm", location: "Agadir" },
];

function renderPage() {
  return render(<MemoryRouter><Soil /></MemoryRouter>);
}

describe("Soil page", () => {
  it("shows each parcel with its moisture, threshold and a link when it is too dry", async () => {
    server.use(
      http.get("/api/farms", () => HttpResponse.json(farms)),
      http.get("/api/irrigation/soil", ({ request }) => {
        expect(new URL(request.url).searchParams.get("farmId")).toBe("1");
        return HttpResponse.json([
          { parcelId: 4, parcelName: "P1", moisturePercent: 18.5, measuredAt: "2026-12-02T10:00:00Z", thresholdPercent: 35, status: "DRY", cropName: "Tomate" },
          { parcelId: 5, parcelName: "P2", moisturePercent: 41, measuredAt: "2026-12-02T10:00:00Z", thresholdPercent: 30, status: "OK" },
        ]);
      }),
    );

    renderPage();

    expect(await screen.findByRole("heading", { name: "P1" })).toBeInTheDocument();
    expect(screen.getByText("18.5 %")).toBeInTheDocument();
    expect(screen.getByText("Too dry")).toBeInTheDocument();
    expect(screen.getByText("41 %")).toBeInTheDocument();
    // Seuil propre a la culture de chaque parcelle
    expect(screen.getByText("Tomate · threshold 35 %")).toBeInTheDocument();
    expect(screen.getByText("No crop · threshold 30 %")).toBeInTheDocument();
    expect(screen.getByRole("status")).toHaveTextContent("1 parcel is below the moisture threshold.");
    expect(screen.getByRole("link", { name: "Open irrigation recommendations" })).toHaveAttribute("href", "/irrigation");
    expect(screen.getByRole("link", { name: "Irrigate P1" })).toHaveAttribute("href", "/irrigation?farmId=1&parcelId=4");
  });

  it("loads the soil of the farm chosen in the selector", async () => {
    const requested = [];
    server.use(
      http.get("/api/farms", () => HttpResponse.json(farms)),
      http.get("/api/irrigation/soil", ({ request }) => {
        const farmId = new URL(request.url).searchParams.get("farmId");
        requested.push(farmId);
        return HttpResponse.json([{ parcelId: Number(farmId) * 10, parcelName: `Parcel of ${farmId}`, moisturePercent: 35, measuredAt: null, thresholdPercent: 30, status: "OK" }]);
      }),
    );

    renderPage();
    await screen.findByRole("heading", { name: "Parcel of 1" });
    await userEvent.selectOptions(screen.getByLabelText("Farm"), "2");

    expect(await screen.findByRole("heading", { name: "Parcel of 2" })).toBeInTheDocument();
    expect(requested).toEqual(["1", "2"]);
  });

  it("explains a parcel without measurement and without alarm", async () => {
    server.use(
      http.get("/api/farms", () => HttpResponse.json([farms[0]])),
      http.get("/api/irrigation/soil", () => HttpResponse.json([
        { parcelId: 4, parcelName: "P1", moisturePercent: null, measuredAt: null, thresholdPercent: 30, status: "NO_DATA" },
      ])),
    );

    renderPage();

    expect(await screen.findByText("No measurement yet")).toBeInTheDocument();
    expect(screen.getByText("—")).toBeInTheDocument();
    expect(screen.queryByRole("status")).not.toBeInTheDocument();
  });

  it("shows an empty state without farm", async () => {
    server.use(http.get("/api/farms", () => HttpResponse.json([])));

    renderPage();

    expect(await screen.findByRole("heading", { name: "No farm yet" })).toBeInTheDocument();
  });

  it("shows the backend error", async () => {
    server.use(
      http.get("/api/farms", () => HttpResponse.json([farms[0]])),
      http.get("/api/irrigation/soil", () => HttpResponse.json({ message: "Farm Service is unavailable." }, { status: 503 })),
    );

    renderPage();

    expect(await screen.findByRole("alert")).toHaveTextContent("Farm Service is unavailable.");
  });
});
