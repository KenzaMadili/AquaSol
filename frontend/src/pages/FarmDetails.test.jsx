import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter, Route, Routes } from "react-router";
import { describe, expect, it } from "vitest";
import FarmDetails from "./FarmDetails";
import { server } from "../test/server";

const FARM = { id: 1, name: "Ferme Nord", location: "Marrakech", areaHectares: 12.5, ownerId: 1 };

const PARCELS = [
  { id: 10, farmId: 1, name: "P1", location: "Nord", areaHectares: 4 },
  { id: 11, farmId: 1, name: "P2", location: "Sud", areaHectares: 2.5 },
];

const CROPS_P1 = [
  { id: 100, parcelId: 10, cropName: "Tomate", plantingDate: "2026-03-01", expectedHarvestDate: "2026-07-01", status: "ACTIVE" },
  { id: 101, parcelId: 10, cropName: "Blé", plantingDate: "2025-10-01", expectedHarvestDate: "2026-02-01", status: "HARVESTED" },
];

function mockFarmApi({ parcels = PARCELS } = {}) {
  server.use(
    http.get("/api/farms/1", () => HttpResponse.json(FARM)),
    http.get("/api/farms/1/parcels", () => HttpResponse.json(parcels)),
    http.get("/api/farms/1/parcels/:parcelId/crops", ({ params }) =>
      HttpResponse.json(params.parcelId === "10" ? CROPS_P1 : []),
    ),
    http.get("/api/irrigation/soil", () => HttpResponse.json([
      { parcelId: 10, parcelName: "P1", moisturePercent: 18.5, thresholdPercent: 30, status: "DRY" },
      { parcelId: 11, parcelName: "P2", moisturePercent: 41, thresholdPercent: 30, status: "OK" },
    ])),
  );
}

function renderFarmDetails() {
  render(
    <MemoryRouter initialEntries={["/farms/1"]}>
      <Routes>
        <Route path="/farms/:farmId" element={<FarmDetails />} />
      </Routes>
    </MemoryRouter>,
  );
}

describe("Farm details — display", () => {
  it("shows the farm, its area summary, its parcels and their crops", async () => {
    mockFarmApi();
    renderFarmDetails();

    expect(await screen.findByRole("heading", { name: "Ferme Nord" })).toBeInTheDocument();
    expect(screen.getByText("12.5 ha")).toBeInTheDocument();
    expect(screen.getByText("6.5 ha")).toBeInTheDocument();
    expect(screen.getByText("6 ha")).toBeInTheDocument();

    expect(screen.getByRole("heading", { name: "P1" })).toBeInTheDocument();
    expect(screen.getByText("Nord · 4 ha")).toBeInTheDocument();
    expect(await screen.findByText(/Tomate/)).toBeInTheDocument();
    expect(screen.getByText(/Expected harvest:\s*1 Jul 2026/)).toBeInTheDocument();
    // Les cultures récoltées sont maintenant listées dans « Crop history ».
    expect(screen.getByRole("heading", { name: "Crop history" })).toBeInTheDocument();
    expect(screen.getByText("Blé")).toBeInTheDocument();
    expect(await screen.findByText("No active crop.")).toBeInTheDocument(); // P2 n'a aucune culture en cours
  });

  it("shows a message when the farm has no parcel", async () => {
    mockFarmApi({ parcels: [] });
    renderFarmDetails();

    expect(await screen.findByText("No parcel yet")).toBeInTheDocument();
  });

  it("disables adding a parcel when the whole area is used", async () => {
    mockFarmApi({ parcels: [{ id: 10, farmId: 1, name: "P1", location: "Nord", areaHectares: 12.5 }] });
    renderFarmDetails();

    expect(await screen.findByRole("button", { name: "Add parcel" })).toBeDisabled();
  });

  it("disables adding a parcel when the whole area is used", async () => {
    mockFarmApi({ parcels: [{ id: 10, farmId: 1, name: "P1", location: "Nord", areaHectares: 12.5 }] });
    renderFarmDetails();

    expect(await screen.findByRole("button", { name: "Add parcel" })).toBeDisabled();
    // Wait for the crops of the parcel, so no request is still running when the test ends
    expect(await screen.findByText(/Tomate/)).toBeInTheDocument();
  });

  it("shows a clear message when the farm is not found", async () => {
    server.use(
      http.get("/api/farms/1", () => HttpResponse.json({ message: "Not found" }, { status: 404 })),
      http.get("/api/farms/1/parcels", () => HttpResponse.json({ message: "Not found" }, { status: 404 })),
    );
    renderFarmDetails();

    expect(await screen.findByRole("alert")).toHaveTextContent("does not exist or does not belong to you");
  });
});

describe("Farm details — parcel management", () => {
  it("creates a parcel and adds it to the list", async () => {
    mockFarmApi();
    let receivedBody;
    server.use(
      http.post("/api/farms/1/parcels", async ({ request }) => {
        receivedBody = await request.json();
        return HttpResponse.json({ id: 12, farmId: 1, ...receivedBody }, { status: 201 });
      }),
    );
    const user = userEvent.setup();
    renderFarmDetails();

    await user.click(await screen.findByRole("button", { name: "Add parcel" }));
    await user.type(screen.getByLabelText("Parcel name"), "P3");
    await user.type(screen.getByLabelText("Location"), "Est");
    await user.type(screen.getByLabelText("Area (hectares)"), "3");
    await user.click(screen.getByRole("button", { name: "Create parcel" }));

    expect(await screen.findByText("Parcel created.")).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "P3" })).toBeInTheDocument();
    expect(receivedBody).toEqual({ name: "P3", location: "Est", areaHectares: 3 });
  });

  it("shows the business rule error when the backend refuses the parcel", async () => {
    mockFarmApi();
    server.use(
      http.post("/api/farms/1/parcels", () =>
        HttpResponse.json(
          { message: "La somme des parcelles depasse la superficie de l'exploitation", details: {} },
          { status: 409 },
        ),
      ),
    );
    const user = userEvent.setup();
    renderFarmDetails();

    await user.click(await screen.findByRole("button", { name: "Add parcel" }));
    await user.type(screen.getByLabelText("Parcel name"), "P3");
    await user.type(screen.getByLabelText("Location"), "Est");
    await user.type(screen.getByLabelText("Area (hectares)"), "5");
    await user.click(screen.getByRole("button", { name: "Create parcel" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("depasse la superficie");
    expect(screen.getByLabelText("Parcel name")).toHaveValue("P3");
  });

  it("updates a parcel", async () => {
    mockFarmApi();
    server.use(
      http.put("/api/farms/1/parcels/10", async ({ request }) => {
        const body = await request.json();
        return HttpResponse.json({ id: 10, farmId: 1, ...body });
      }),
    );
    const user = userEvent.setup();
    renderFarmDetails();

    await user.click(await screen.findByRole("button", { name: "Edit P1" }));
    await user.clear(screen.getByLabelText("Area (hectares)"));
    await user.type(screen.getByLabelText("Area (hectares)"), "5");
    await user.click(screen.getByRole("button", { name: "Save changes" }));

    expect(await screen.findByText("Parcel updated.")).toBeInTheDocument();
    expect(screen.getByText("Nord · 5 ha")).toBeInTheDocument();
  });

  it("deletes a parcel only after confirmation", async () => {
    mockFarmApi();
    let deleteCalls = 0;
    server.use(
      http.delete("/api/farms/1/parcels/10", () => {
        deleteCalls += 1;
        return new HttpResponse(null, { status: 204 });
      }),
    );
    const user = userEvent.setup();
    renderFarmDetails();

    // First attempt: the user cancels, nothing is deleted
    await user.click(await screen.findByRole("button", { name: "Delete P1" }));
    await user.click(within(screen.getByRole("alertdialog")).getByRole("button", { name: "Cancel" }));
    expect(screen.queryByRole("alertdialog")).not.toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "P1" })).toBeInTheDocument();
    expect(deleteCalls).toBe(0);

    // Second attempt: the user confirms
    await user.click(screen.getByRole("button", { name: "Delete P1" }));
    await user.click(within(screen.getByRole("alertdialog")).getByRole("button", { name: "Delete" }));

    expect(await screen.findByText('Parcel "P1" deleted.')).toBeInTheDocument();
    expect(screen.queryByRole("heading", { name: "P1" })).not.toBeInTheDocument();
    expect(deleteCalls).toBe(1);
  });

  it("keeps the dialog open and shows the error when deletion fails", async () => {
    mockFarmApi();
    server.use(
      http.delete("/api/farms/1/parcels/10", () =>
        HttpResponse.json({ message: "Suppression impossible" }, { status: 409 }),
      ),
    );
    const user = userEvent.setup();
    renderFarmDetails();

    await user.click(await screen.findByRole("button", { name: "Delete P1" }));
    await user.click(within(screen.getByRole("alertdialog")).getByRole("button", { name: "Delete" }));

    const dialog = screen.getByRole("alertdialog");
    expect(await within(dialog).findByRole("alert")).toHaveTextContent("Suppression impossible");
    expect(screen.getByRole("heading", { name: "P1" })).toBeInTheDocument();
  });
});

describe("Farm details — irrigation shortcuts", () => {
  it("shows the soil moisture of each parcel and links to its irrigation", async () => {
    mockFarmApi();
    renderFarmDetails();

    expect(await screen.findByText(/18.5 % · needs water/)).toBeInTheDocument();
    expect(screen.getByText(/41 %/)).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Irrigate P1" })).toHaveAttribute("href", "/irrigation?farmId=1&parcelId=10");
  });
});
