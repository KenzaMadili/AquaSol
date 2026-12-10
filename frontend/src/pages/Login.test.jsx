import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter, Route, Routes } from "react-router";
import { describe, expect, it } from "vitest";
import Login from "./Login";
import { server } from "../test/server";
import { createToken } from "../test/tokens";

// Characterization test: written before the visual redesign of the login page,
// it pins the current behaviour (fields, submit, redirects, messages).

function renderLogin(path = "/login") {
  render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/login" element={<Login />} />
        <Route path="/dashboard" element={<p>Dashboard page</p>} />
        <Route path="/admin" element={<p>Admin page</p>} />
        <Route path="/profile" element={<p>Profile page</p>} />
      </Routes>
    </MemoryRouter>,
  );
}

async function fillAndSubmit(user, email, password) {
  await user.type(screen.getByLabelText("Email address"), email);
  await user.type(screen.getByLabelText("Password"), password);
  await user.click(screen.getByRole("button", { name: "Sign in →" }));
}

describe("Login page", () => {
  it("shows the sign-in form", () => {
    renderLogin();

    expect(screen.getByRole("heading", { name: "Sign in to AquaSol" })).toBeInTheDocument();
    expect(screen.getByLabelText("Email address")).toHaveAttribute("type", "email");
    expect(screen.getByLabelText("Password")).toHaveAttribute("type", "password");
    expect(screen.getByRole("button", { name: "Sign in →" })).toBeEnabled();
    expect(screen.queryByText(/session has expired/)).not.toBeInTheDocument();
  });

  it("signs a farmer in, saves the session and opens the dashboard", async () => {
    let sent;
    server.use(
      http.post("/api/auth/login", async ({ request }) => {
        sent = await request.json();
        return HttpResponse.json({ token: "farmer-token", role: "AGRICULTEUR" });
      }),
    );
    const user = userEvent.setup();
    renderLogin();

    await fillAndSubmit(user, "  farmer@aquasol.com ", "Secret123!");

    expect(await screen.findByText("Dashboard page")).toBeInTheDocument();
    expect(sent).toEqual({ email: "farmer@aquasol.com", password: "Secret123!" });
    expect(localStorage.getItem("token")).toBe("farmer-token");
    expect(localStorage.getItem("role")).toBe("AGRICULTEUR");
  });

  it("sends an administrator to the administration page", async () => {
    server.use(http.post("/api/auth/login", () => HttpResponse.json({ token: "admin-token", role: "ADMIN" })));
    const user = userEvent.setup();
    renderLogin();

    await fillAndSubmit(user, "admin@aquasol.com", "Secret123!");

    expect(await screen.findByText("Admin page")).toBeInTheDocument();
  });

  it("shows a generic message for wrong credentials and keeps the session empty", async () => {
    server.use(http.post("/api/auth/login", () => HttpResponse.json({ message: "Bad credentials" }, { status: 401 })));
    const user = userEvent.setup();
    renderLogin();

    await fillAndSubmit(user, "farmer@aquasol.com", "wrong-password");

    expect(await screen.findByRole("alert")).toHaveTextContent("Incorrect email or password.");
    expect(screen.getByRole("button", { name: "Sign in →" })).toBeEnabled();
    expect(localStorage.getItem("token")).toBeNull();
  });

  it("clears the error as soon as the user types again", async () => {
    server.use(http.post("/api/auth/login", () => HttpResponse.json({}, { status: 401 })));
    const user = userEvent.setup();
    renderLogin();

    await fillAndSubmit(user, "farmer@aquasol.com", "wrong-password");
    expect(await screen.findByText("Incorrect email or password.")).toBeInTheDocument();

    await user.type(screen.getByLabelText("Password"), "x");
    expect(screen.queryByText("Incorrect email or password.")).not.toBeInTheDocument();
  });

  it("refuses a response without token or role", async () => {
    server.use(http.post("/api/auth/login", () => HttpResponse.json({ token: "only-a-token" })));
    const user = userEvent.setup();
    renderLogin();

    await fillAndSubmit(user, "farmer@aquasol.com", "Secret123!");

    expect(await screen.findByText("Invalid server response.")).toBeInTheDocument();
    expect(localStorage.getItem("token")).toBeNull();
  });

  it("disables the button while signing in", async () => {
    let release;
    const gate = new Promise((resolve) => {
      release = resolve;
    });
    server.use(
      http.post("/api/auth/login", async () => {
        await gate;
        return HttpResponse.json({ token: "farmer-token", role: "AGRICULTEUR" });
      }),
    );
    const user = userEvent.setup();
    renderLogin();

    await fillAndSubmit(user, "farmer@aquasol.com", "Secret123!");

    expect(await screen.findByRole("button", { name: "Signing in..." })).toBeDisabled();
    release();
    expect(await screen.findByText("Dashboard page")).toBeInTheDocument();
  });

  it("shows and hides the password", async () => {
    const user = userEvent.setup();
    renderLogin();
    const password = screen.getByLabelText("Password");

    await user.click(screen.getByRole("button", { name: "Show" }));
    expect(password).toHaveAttribute("type", "text");

    await user.click(screen.getByRole("button", { name: "Hide" }));
    expect(password).toHaveAttribute("type", "password");
  });

  it("explains that the session expired, until another error replaces it", async () => {
    server.use(http.post("/api/auth/login", () => HttpResponse.json({}, { status: 401 })));
    const user = userEvent.setup();
    renderLogin("/login?expired=1");

    expect(screen.getByText("Your session has expired. Please sign in again.")).toBeInTheDocument();

    await fillAndSubmit(user, "farmer@aquasol.com", "wrong-password");

    expect(await screen.findByText("Incorrect email or password.")).toBeInTheDocument();
    expect(screen.queryByText(/session has expired/)).not.toBeInTheDocument();
  });

  it("sends an already signed-in user to their home page", () => {
    localStorage.setItem("token", createToken(3600));
    localStorage.setItem("role", "ADMIN");
    renderLogin();

    expect(screen.getByText("Admin page")).toBeInTheDocument();
    expect(screen.queryByRole("heading", { name: "Sign in to AquaSol" })).not.toBeInTheDocument();
  });
});
