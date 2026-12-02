import { render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router";
import { describe, expect, it } from "vitest";
import ProtectedRoute from "./ProtectedRoute";
import { saveSession } from "../services/auth";
import { createToken } from "../test/tokens";

function renderProfileRoute() {
  render(
    <MemoryRouter initialEntries={["/profile"]}>
      <Routes>
        <Route path="/api/auth/login" element={<p>Login page</p>} />
        <Route element={<ProtectedRoute />}>
          <Route path="/profile" element={<p>Protected profile</p>} />
        </Route>
      </Routes>
    </MemoryRouter>,
  );
}

describe("ProtectedRoute", () => {
  it("redirects to login when the user is not authenticated", () => {
    renderProfileRoute();

    expect(screen.getByText("Login page")).toBeInTheDocument();
    expect(screen.queryByText("Protected profile")).not.toBeInTheDocument();
  });

  it("redirects to login when the token has expired", () => {
    saveSession(createToken(-60), "AGRICULTEUR");
    renderProfileRoute();

    expect(screen.getByText("Login page")).toBeInTheDocument();
  });

  it("shows the page when the user is authenticated", () => {
    saveSession(createToken(3600), "AGRICULTEUR");
    renderProfileRoute();

    expect(screen.getByText("Protected profile")).toBeInTheDocument();
  });
});