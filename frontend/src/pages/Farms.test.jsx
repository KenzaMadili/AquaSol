import { render, screen, within } from "@testing-library/react";
import { http, HttpResponse } from "msw";
import { MemoryRouter } from "react-router";
import { describe, expect, it } from "vitest";
import Farms from "./Farms";
import { server } from "../test/server";

const FARMS = [
  { id: 1, name: "Ferme Nord", location: "Marrakech", areaHectares: 12.5, ownerId: 1 },
  { id: 2, name: "Ferme Sud", location: "Agadir", areaHectares: 8, ownerId: 1 },
];

function renderFarms() {
  render(
    <MemoryRouter>
      <Farms />
    </MemoryRouter>,
  );
}

describe("Farms page", () => {
  it("lists the farms of the user with a link to each one", async () => {
    server.use(http.get("/api/farms/:id/parcels", () => HttpResponse.json([{ id: 9, areaHectares: 4 }])), http.get("/api/irrigation/soil", () => HttpResponse.json([])), http.get("/api/farms", () => HttpResponse.json(FARMS)));
    renderFarms();

    expect(await screen.findByRole("heading", { name: "Ferme Nord" })).toBeInTheDocument();
    expect(screen.getByText(/Marrakech/)).toBeInTheDocument();
    expect(screen.getByText("12.5 ha")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /Ferme Sud/ })).toHaveAttribute("href", "/farms/2");
  });

  it("shows a message when the user has no farm", async () => {
    server.use(http.get("/api/farms/:id/parcels", () => HttpResponse.json([{ id: 9, areaHectares: 4 }])), http.get("/api/irrigation/soil", () => HttpResponse.json([])), http.get("/api/farms", () => HttpResponse.json([])));
    renderFarms();

    expect(await screen.findByText("No farm yet")).toBeInTheDocument();
  });

  it("shows the backend error message", async () => {
    server.use(
      http.get("/api/farms/:id/parcels", () => HttpResponse.json([{ id: 9, areaHectares: 4 }])), http.get("/api/irrigation/soil", () => HttpResponse.json([])), http.get("/api/farms", () =>
        HttpResponse.json({ message: "Service temporarily unavailable" }, { status: 503 }),
      ),
    );
    renderFarms();

    expect(await screen.findByRole("alert")).toHaveTextContent("Service temporarily unavailable");
  });

  it("explains a 403 (role not allowed)", async () => {
    server.use(http.get("/api/farms/:id/parcels", () => HttpResponse.json([{ id: 9, areaHectares: 4 }])), http.get("/api/irrigation/soil", () => HttpResponse.json([])), http.get("/api/farms", () => HttpResponse.json({ message: "Forbidden" }, { status: 403 })));
    renderFarms();

    expect(await screen.findByRole("alert")).toHaveTextContent("You do not have permission");
  });

  it("ends the session on a 401", async () => {
    localStorage.setItem("token", "expired-token");
    server.use(http.get("/api/farms/:id/parcels", () => HttpResponse.json([{ id: 9, areaHectares: 4 }])), http.get("/api/irrigation/soil", () => HttpResponse.json([])), http.get("/api/farms", () => new HttpResponse(null, { status: 401 })));
    renderFarms();

    expect(await screen.findByRole("alert")).toHaveTextContent("Your session has expired");
    expect(localStorage.getItem("token")).toBeNull();
  });

  it("summarises each farm: parcels, used area and dry soil", async () => {
    server.use(
      http.get("/api/farms", () => HttpResponse.json([FARMS[0]])),
      http.get("/api/farms/1/parcels", () => HttpResponse.json([{ id: 10, areaHectares: 4 }, { id: 11, areaHectares: 3 }])),
      http.get("/api/irrigation/soil", () => HttpResponse.json([{ parcelId: 10, status: "DRY" }, { parcelId: 11, status: "OK" }])),
    );
    renderFarms();

    const card = await screen.findByRole("link", { name: /Ferme Nord/ });
    expect(await within(card).findByText("2 parcels")).toBeInTheDocument();
    expect(within(card).getByText("7 ha used")).toBeInTheDocument();
    expect(within(card).getByText("1 parcel needs water")).toBeInTheDocument();
  });
});
