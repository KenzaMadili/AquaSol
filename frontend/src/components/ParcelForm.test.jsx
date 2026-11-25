import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import ParcelForm from "./ParcelForm";
import { ApiError } from "../services/api";
import { createParcel, updateParcel } from "../services/parcelApi";

vi.mock("../services/parcelApi", () => ({
  createParcel: vi.fn(),
  updateParcel: vi.fn(),
}));

const PARCEL = { id: 10, farmId: 1, name: "P1", location: "Nord", areaHectares: 4 };

function renderForm(props = {}) {
  const onSaved = vi.fn();
  const onCancel = vi.fn();
  render(
    <ParcelForm farmId={1} parcel={null} maxArea={6} onSaved={onSaved} onCancel={onCancel} {...props} />,
  );
  return { onSaved, onCancel };
}

async function fillForm(user, { name, location, area }) {
  if (name !== undefined) await user.type(screen.getByLabelText("Parcel name"), name);
  if (location !== undefined) await user.type(screen.getByLabelText("Location"), location);
  if (area !== undefined) await user.type(screen.getByLabelText("Area (hectares)"), area);
}

describe("ParcelForm — validation", () => {
  it("shows an error for each empty field without calling the API", async () => {
    const user = userEvent.setup();
    renderForm();

    await user.click(screen.getByRole("button", { name: "Create parcel" }));

    expect(screen.getByText("Name is required.")).toBeInTheDocument();
    expect(screen.getByText("Location is required.")).toBeInTheDocument();
    expect(screen.getByText("Area is required.")).toBeInTheDocument();
    expect(screen.getByLabelText("Parcel name")).toHaveAttribute("aria-invalid", "true");
    expect(createParcel).not.toHaveBeenCalled();
  });

  it("refuses an area with more than 2 decimals", async () => {
    const user = userEvent.setup();
    renderForm();

    await fillForm(user, { name: "P3", location: "Est", area: "4.555" });
    await user.click(screen.getByRole("button", { name: "Create parcel" }));

    expect(screen.getByText("Area must be a positive number with at most 2 decimals.")).toBeInTheDocument();
    expect(createParcel).not.toHaveBeenCalled();
  });

  it("refuses an area larger than the available area", async () => {
    const user = userEvent.setup();
    renderForm();

    await fillForm(user, { name: "P3", location: "Est", area: "7" });
    await user.click(screen.getByRole("button", { name: "Create parcel" }));

    expect(screen.getByText("Area cannot exceed the available 6 ha.")).toBeInTheDocument();
    expect(createParcel).not.toHaveBeenCalled();
  });
});

describe("ParcelForm — saving", () => {
  it("creates a parcel with trimmed values and a comma decimal", async () => {
    const created = { ...PARCEL, id: 12, name: "P3", location: "Est", areaHectares: 4.5 };
    createParcel.mockResolvedValue(created);
    const user = userEvent.setup();
    const { onSaved } = renderForm();

    await fillForm(user, { name: "  P3  ", location: "Est", area: "4,5" });
    await user.click(screen.getByRole("button", { name: "Create parcel" }));

    expect(createParcel).toHaveBeenCalledWith(1, { name: "P3", location: "Est", areaHectares: 4.5 });
    expect(onSaved).toHaveBeenCalledWith(created, false);
  });

  it("pre-fills the form and updates an existing parcel", async () => {
    updateParcel.mockResolvedValue({ ...PARCEL, areaHectares: 5 });
    const user = userEvent.setup();
    const { onSaved } = renderForm({ parcel: PARCEL, maxArea: 10 });

    expect(screen.getByLabelText("Parcel name")).toHaveValue("P1");
    await user.clear(screen.getByLabelText("Area (hectares)"));
    await user.type(screen.getByLabelText("Area (hectares)"), "5");
    await user.click(screen.getByRole("button", { name: "Save changes" }));

    expect(updateParcel).toHaveBeenCalledWith(1, 10, { name: "P1", location: "Nord", areaHectares: 5 });
    expect(onSaved).toHaveBeenCalledWith({ ...PARCEL, areaHectares: 5 }, true);
  });

  it("shows the backend field errors under the right field", async () => {
    createParcel.mockRejectedValue(
      new ApiError("Donnees invalides", 400, { name: "Le nom est obligatoire" }),
    );
    const user = userEvent.setup();
    renderForm();

    await fillForm(user, { name: "P3", location: "Est", area: "2" });
    await user.click(screen.getByRole("button", { name: "Create parcel" }));

    expect(await screen.findByText("Le nom est obligatoire")).toBeInTheDocument();
    expect(screen.getByRole("alert")).toHaveTextContent("Donnees invalides");
  });

  it("calls onCancel when the user cancels", async () => {
    const user = userEvent.setup();
    const { onCancel } = renderForm();

    await user.click(screen.getByRole("button", { name: "Cancel" }));

    expect(onCancel).toHaveBeenCalled();
  });
});