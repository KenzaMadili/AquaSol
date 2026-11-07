import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router";
import { describe, expect, it, vi } from "vitest";
import Profile from "./Profile";
import { changeMyPassword, getMyProfile, updateMyProfile } from "../services/api";

vi.mock("../services/api", () => ({
  getMyProfile: vi.fn(),
  updateMyProfile: vi.fn(),
  changeMyPassword: vi.fn(),
}));

const PROFILE = {
  id: 1,
  email: "farmer@aquasol.com",
  firstName: "Amina",
  lastName: "Benali",
  role: "AGRICULTEUR",
  active: true,
  createdAt: "2026-11-07T18:46:47",
};

function renderProfile() {
  render(
    <MemoryRouter>
      <Profile />
    </MemoryRouter>,
  );
}

async function fillPasswordForm(user, current, next, confirm) {
  await user.type(await screen.findByLabelText("Current password"), current);
  await user.type(screen.getByLabelText("New password"), next);
  await user.type(screen.getByLabelText("Confirm new password"), confirm);
  await user.click(screen.getByRole("button", { name: "Update password" }));
}

describe("Profile page — display", () => {
  it("shows a loading message while the profile is loading", () => {
    getMyProfile.mockReturnValue(new Promise(() => {}));
    renderProfile();

    expect(screen.getByRole("status")).toHaveTextContent("Loading your profile");
  });

  it("shows the information of the connected user", async () => {
    getMyProfile.mockResolvedValue(PROFILE);
    renderProfile();

    expect(await screen.findByRole("heading", { name: "Amina Benali" })).toBeInTheDocument();
    expect(screen.getByText("farmer@aquasol.com")).toBeInTheDocument();
    expect(screen.getByText("Farmer")).toBeInTheDocument();
    expect(screen.getByText("Active")).toBeInTheDocument();
    expect(screen.getByText("7 November 2026")).toBeInTheDocument();
  });

  it("shows an error when the profile cannot be loaded", async () => {
    getMyProfile.mockRejectedValue(new Error("Unable to reach the server."));
    renderProfile();

    expect(await screen.findByRole("alert")).toHaveTextContent("Unable to reach the server.");
  });
});

describe("Profile page — personal information", () => {
  it("disables saving while nothing has changed", async () => {
    getMyProfile.mockResolvedValue(PROFILE);
    renderProfile();

    expect(await screen.findByRole("button", { name: "Save changes" })).toBeDisabled();
  });

  it("saves the new name and updates the page", async () => {
    getMyProfile.mockResolvedValue(PROFILE);
    updateMyProfile.mockResolvedValue({ ...PROFILE, firstName: "Sara" });
    const user = userEvent.setup();
    renderProfile();

    const firstName = await screen.findByLabelText("First name");
    await user.clear(firstName);
    await user.type(firstName, "  Sara  ");
    await user.click(screen.getByRole("button", { name: "Save changes" }));

    expect(updateMyProfile).toHaveBeenCalledWith("Sara", "Benali");
    expect(await screen.findByText("Your profile has been updated.")).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Sara Benali" })).toBeInTheDocument();
  });

  it("refuses an empty name without calling the API", async () => {
    getMyProfile.mockResolvedValue(PROFILE);
    const user = userEvent.setup();
    renderProfile();

    await user.clear(await screen.findByLabelText("First name"));
    await user.click(screen.getByRole("button", { name: "Save changes" }));

    expect(screen.getByRole("alert")).toHaveTextContent("First name and last name are required.");
    expect(updateMyProfile).not.toHaveBeenCalled();
  });

  it("shows the backend error when saving fails", async () => {
    getMyProfile.mockResolvedValue(PROFILE);
    updateMyProfile.mockRejectedValue(new Error("Server unavailable"));
    const user = userEvent.setup();
    renderProfile();

    await user.type(await screen.findByLabelText("Last name"), "-Alaoui");
    await user.click(screen.getByRole("button", { name: "Save changes" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Server unavailable");
  });
});

describe("Profile page — password", () => {
  it("refuses a password shorter than 8 characters", async () => {
    getMyProfile.mockResolvedValue(PROFILE);
    const user = userEvent.setup();
    renderProfile();

    await fillPasswordForm(user, "OldPass123", "short", "short");

    expect(screen.getByRole("alert")).toHaveTextContent("at least 8 characters");
    expect(changeMyPassword).not.toHaveBeenCalled();
  });

  it("refuses passwords that do not match", async () => {
    getMyProfile.mockResolvedValue(PROFILE);
    const user = userEvent.setup();
    renderProfile();

    await fillPasswordForm(user, "OldPass123", "NewPass123", "Different123");

    expect(screen.getByRole("alert")).toHaveTextContent("do not match");
    expect(changeMyPassword).not.toHaveBeenCalled();
  });

  it("shows the backend message when the current password is wrong", async () => {
    getMyProfile.mockResolvedValue(PROFILE);
    changeMyPassword.mockRejectedValue(new Error("Mot de passe actuel incorrect"));
    const user = userEvent.setup();
    renderProfile();

    await fillPasswordForm(user, "WrongPass1", "NewPass123", "NewPass123");

    expect(await screen.findByRole("alert")).toHaveTextContent("Mot de passe actuel incorrect");
  });

  it("changes the password and clears the fields", async () => {
    getMyProfile.mockResolvedValue(PROFILE);
    changeMyPassword.mockResolvedValue(null);
    const user = userEvent.setup();
    renderProfile();

    await fillPasswordForm(user, "OldPass123", "NewPass123", "NewPass123");

    expect(changeMyPassword).toHaveBeenCalledWith("OldPass123", "NewPass123");
    expect(await screen.findByText("Your password has been changed.")).toBeInTheDocument();
    expect(screen.getByLabelText("Current password")).toHaveValue("");
    expect(screen.getByLabelText("New password")).toHaveValue("");
    expect(screen.getByLabelText("Confirm new password")).toHaveValue("");
  });
});