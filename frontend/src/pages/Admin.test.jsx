import { describe, expect, it } from "vitest";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { server } from "../test/server";
import Admin from "./Admin";

const users = [
  { id: 1, email: "admin@aquasol.com", firstName: "Ada", lastName: "Admin", role: "ADMIN", active: true, createdAt: "2026-11-01T10:00:00" },
  { id: 2, email: "farmer@aquasol.com", firstName: "Fatima", lastName: "Farmer", role: "AGRICULTEUR", active: true, createdAt: "2026-11-02T10:00:00" },
];
const health = [
  { service: "user-service", status: "UP", checkedAt: "2026-12-02T10:00:00Z" },
  { service: "water-service", status: "DOWN", checkedAt: "2026-12-02T10:00:00Z" },
];

function mockAdminApi() {
  server.use(
    http.get("/api/users", () => HttpResponse.json(users)),
    http.get("/api/admin/services/health", () => HttpResponse.json(health)),
  );
}

describe("Admin page", () => {
  it("lists accounts and the state of every service", async () => {
    mockAdminApi();

    render(<Admin />);

    expect(await screen.findByText("farmer@aquasol.com")).toBeInTheDocument();
    expect(screen.getByText("admin@aquasol.com")).toBeInTheDocument();
    const services = screen.getByRole("list");
    expect(within(services).getByText("user-service").closest("li")).toHaveTextContent("UP");
    expect(within(services).getByText("water-service").closest("li")).toHaveTextContent("DOWN");
  });

  it("creates a farmer account", async () => {
    mockAdminApi();
    let sent;
    server.use(http.post("/api/users", async ({ request }) => {
      sent = await request.json();
      return HttpResponse.json({ id: 3, ...sent, password: undefined, active: true, createdAt: null }, { status: 201 });
    }));

    render(<Admin />);
    await screen.findByText("farmer@aquasol.com");
    await userEvent.type(screen.getByLabelText("First name"), "Sara");
    await userEvent.type(screen.getByLabelText("Last name"), "Ziani");
    await userEvent.type(screen.getByLabelText("Email"), "sara@aquasol.com");
    await userEvent.type(screen.getByLabelText("Temporary password"), "Secret123!");
    await userEvent.click(screen.getByRole("button", { name: "Create account" }));

    expect(await screen.findByText("sara@aquasol.com")).toBeInTheDocument();
    expect(sent).toEqual({ email: "sara@aquasol.com", password: "Secret123!", firstName: "Sara", lastName: "Ziani", role: "AGRICULTEUR" });
  });

  it("refuses a short password before calling the backend", async () => {
    mockAdminApi();

    render(<Admin />);
    await screen.findByText("farmer@aquasol.com");
    await userEvent.type(screen.getByLabelText("First name"), "Sara");
    await userEvent.type(screen.getByLabelText("Last name"), "Ziani");
    await userEvent.type(screen.getByLabelText("Email"), "sara@aquasol.com");
    await userEvent.type(screen.getByLabelText("Temporary password"), "short");
    await userEvent.click(screen.getByRole("button", { name: "Create account" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("at least 8 characters");
  });

  it("explains a duplicate email", async () => {
    mockAdminApi();
    server.use(http.post("/api/users", () => HttpResponse.json({ message: "Email already used" }, { status: 409 })));

    render(<Admin />);
    await screen.findByText("farmer@aquasol.com");
    await userEvent.type(screen.getByLabelText("First name"), "Fatima");
    await userEvent.type(screen.getByLabelText("Last name"), "Farmer");
    await userEvent.type(screen.getByLabelText("Email"), "farmer@aquasol.com");
    await userEvent.type(screen.getByLabelText("Temporary password"), "Secret123!");
    await userEvent.click(screen.getByRole("button", { name: "Create account" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("An account already exists with this email.");
  });

  it("disables an account and changes a role", async () => {
    mockAdminApi();
    server.use(
      http.patch("/api/users/2/status", async ({ request }) => {
        expect(await request.json()).toEqual({ active: false });
        return HttpResponse.json({ ...users[1], active: false });
      }),
      http.put("/api/users/2/role", async ({ request }) => {
        expect(await request.json()).toEqual({ role: "ADMIN" });
        return HttpResponse.json({ ...users[1], active: false, role: "ADMIN" });
      }),
    );

    render(<Admin />);
    const row = (await screen.findByText("farmer@aquasol.com")).closest("tr");
    await userEvent.click(within(row).getByRole("button", { name: "Disable" }));
    expect(await within(row).findByText("Disabled")).toBeInTheDocument();

    await userEvent.selectOptions(within(row).getByLabelText("Role of farmer@aquasol.com"), "ADMIN");
    expect(within(row).getByLabelText("Role of farmer@aquasol.com")).toHaveValue("ADMIN");
  });
});
