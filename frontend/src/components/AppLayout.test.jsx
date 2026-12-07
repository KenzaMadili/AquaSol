import { describe, expect, it } from "vitest";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter, Route, Routes } from "react-router";
import AppLayout from "./AppLayout";
import { saveSession } from "../services/auth";
import { createToken } from "../test/tokens";

// Written before the redesign to pin the shell's behaviour: same links per role, same logout.
const FARMER_LINKS = ["Dashboard", "My farms", "Water", "Soil", "Irrigation", "Alerts", "Solar", "Weather", "My profile"];

function renderShell(role, path = "/dashboard") {
  saveSession(createToken(3600), role);
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/login" element={<p>Login page</p>} />
        <Route element={<AppLayout />}>
          <Route path="/dashboard" element={<p>Dashboard page</p>} />
          <Route path="/water" element={<p>Water page</p>} />
          <Route path="/admin" element={<p>Admin page</p>} />
          <Route path="/profile" element={<p>Profile page</p>} />
        </Route>
      </Routes>
    </MemoryRouter>,
  );
}

const mainNav = () => screen.getByRole("navigation", { name: "Main navigation" });

describe("AppLayout", () => {
  it("shows the farmer's pages in the main navigation, in the same order", () => {
    renderShell("AGRICULTEUR");

    const links = within(mainNav()).getAllByRole("link");
    expect(links.map((link) => link.textContent.trim())).toEqual(FARMER_LINKS);
    expect(within(mainNav()).getByRole("link", { name: "Water" })).toHaveAttribute("href", "/water");
    expect(within(mainNav()).queryByRole("link", { name: "Administration" })).not.toBeInTheDocument();
  });

  it("shows only administration and the profile to an administrator", () => {
    renderShell("ADMIN", "/admin");

    const links = within(mainNav()).getAllByRole("link");
    expect(links.map((link) => link.textContent.trim())).toEqual(["Administration", "My profile"]);
    expect(within(mainNav()).getByRole("link", { name: "Administration" })).toHaveAttribute("href", "/admin");
  });

  it("marks the current page in the navigation", () => {
    renderShell("AGRICULTEUR", "/dashboard");

    expect(within(mainNav()).getByRole("link", { name: "Dashboard" })).toHaveAttribute("aria-current", "page");
  });

  it("renders the page of the current route", () => {
    renderShell("AGRICULTEUR", "/profile");

    expect(screen.getByText("Profile page")).toBeInTheDocument();
  });

  it("logs out: clears the session and goes to the login page", async () => {
    const user = userEvent.setup();
    renderShell("AGRICULTEUR");

    await user.click(screen.getByRole("button", { name: "Log out" }));

    expect(screen.getByText("Login page")).toBeInTheDocument();
    expect(localStorage.getItem("token")).toBeNull();
    expect(localStorage.getItem("role")).toBeNull();
  });
});

// New in the redesign: the top bar's "Jump to a page" field, the collapsible sidebar and the phone menu.
describe("AppLayout quick jump", () => {
  it("finds a page by a related word and opens it with Enter", async () => {
    const user = userEvent.setup();
    renderShell("AGRICULTEUR");

    await user.click(screen.getByRole("combobox", { name: "Jump to a page" }));
    await user.keyboard("tank");
    expect(within(screen.getByRole("listbox", { name: "Pages" })).getByRole("option", { name: "Water" })).toBeInTheDocument();
    await user.keyboard("{Enter}");

    expect(screen.getByText("Water page")).toBeInTheDocument();
  });

  it("only offers the pages the role can open", async () => {
    const user = userEvent.setup();
    renderShell("ADMIN", "/admin");

    await user.click(screen.getByRole("combobox", { name: "Jump to a page" }));
    await user.keyboard("water");

    expect(screen.queryByRole("option", { name: "Water" })).not.toBeInTheDocument();
    expect(screen.getByText("No page matches “water”.")).toBeInTheDocument();
  });

  it("is focused by the / key", async () => {
    const user = userEvent.setup();
    renderShell("AGRICULTEUR");

    await user.keyboard("/");

    expect(screen.getByRole("combobox", { name: "Jump to a page" })).toHaveFocus();
  });
});

describe("AppLayout sidebar", () => {
  it("collapses to icons and remembers the choice", async () => {
    const user = userEvent.setup();
    renderShell("AGRICULTEUR");

    await user.click(screen.getByRole("button", { name: "Collapse sidebar" }));

    expect(screen.getByRole("button", { name: "Expand sidebar" })).toHaveAttribute("aria-pressed", "true");
    expect(localStorage.getItem("aquasol.sidebar.collapsed")).toBe("1");
    // The links keep their names for screen readers.
    expect(within(mainNav()).getByRole("link", { name: "Water" })).toBeInTheDocument();
  });

  it("opens the phone menu and closes it with Escape", async () => {
    const user = userEvent.setup();
    renderShell("AGRICULTEUR");
    const menuButton = screen.getByRole("button", { name: "Open menu" });

    await user.click(menuButton);
    expect(menuButton).toHaveAttribute("aria-expanded", "true");
    expect(screen.getByRole("button", { name: "Close menu" })).toHaveFocus();

    await user.keyboard("{Escape}");
    expect(menuButton).toHaveAttribute("aria-expanded", "false");
    expect(menuButton).toHaveFocus();
  });
});
