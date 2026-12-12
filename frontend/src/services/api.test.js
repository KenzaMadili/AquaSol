import { describe, expect, it, vi } from "vitest";
import { ApiError, apiRequest, loginUser } from "./api";
import { getToken } from "./auth";

function fakeResponse(status, data) {
  return {
    ok: status >= 200 && status < 300,
    status,
    json: () => Promise.resolve(data),
  };
}

describe("apiRequest", () => {
  it("sends the JWT in the Authorization header", async () => {
    localStorage.setItem("token", "my-token");
    const fetchMock = vi.fn().mockResolvedValue(fakeResponse(200, { id: 1 }));
    vi.stubGlobal("fetch", fetchMock);

    const data = await apiRequest("/users/me");

    expect(data).toEqual({ id: 1 });
    expect(fetchMock).toHaveBeenCalledWith(
      "/api/users/me",
      expect.objectContaining({
        headers: expect.objectContaining({ Authorization: "Bearer my-token" }),
      }),
    );
  });

  it("ends the session when the server answers 401", async () => {
    localStorage.setItem("token", "expired-token");
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(fakeResponse(401, null)));

    await expect(apiRequest("/users/me")).rejects.toThrow("Your session has expired");
    expect(getToken()).toBeNull();
  });

  it("shows the backend message and keeps the session on other errors", async () => {
    localStorage.setItem("token", "valid-token");
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(fakeResponse(400, { message: "Mot de passe actuel incorrect" })),
    );

    await expect(apiRequest("/users/me/password", { method: "PUT" })).rejects.toThrow(
      "Mot de passe actuel incorrect",
    );
    expect(getToken()).toBe("valid-token");
  });
    it("keeps the status and the field details of validation errors", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(
        fakeResponse(400, { message: "Donnees invalides", details: { name: "Le nom est obligatoire" } }),
      ),
    );

    const error = await apiRequest("/farms/1/parcels", { method: "POST" }).catch((e) => e);

    expect(error).toBeInstanceOf(ApiError);
    expect(error.status).toBe(400);
    expect(error.details).toEqual({ name: "Le nom est obligatoire" });
  });

  it("shows a clear message on 403", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(fakeResponse(403, { message: "Forbidden" })));

    await expect(apiRequest("/farms")).rejects.toThrow("You do not have permission");
  });

  it("explains when the server cannot be reached", async () => {
    vi.stubGlobal("fetch", vi.fn().mockRejectedValue(new TypeError("Failed to fetch")));

    const error = await apiRequest("/farms").catch((e) => e);

    expect(error.message).toContain("Unable to reach the server");
    expect(error.status).toBe(0);
  });
});

describe("loginUser", () => {
  it("says the credentials are wrong only on a 401", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(fakeResponse(401, { message: "Bad credentials" })));

    const error = await loginUser("farmer@aquasol.com", "wrong").catch((caught) => caught);

    expect(error.message).toBe("Incorrect email or password.");
    expect(error.status).toBe(401);
  });

  it("does not blame the password when the server cannot be reached", async () => {
    vi.stubGlobal("fetch", vi.fn().mockRejectedValue(new TypeError("Failed to fetch")));

    const error = await loginUser("farmer@aquasol.com", "secret").catch((caught) => caught);

    expect(error.message).toContain("Unable to reach the server");
    expect(error.status).toBe(0);
  });

  it("treats a 5xx without message as an unreachable server (gateway or proxy down)", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(fakeResponse(500, null)));

    const error = await loginUser("farmer@aquasol.com", "secret").catch((caught) => caught);

    expect(error.message).toContain("Unable to reach the server");
    expect(error.message).not.toMatch(/incorrect/i);
  });

  it("returns the token and role on success", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(fakeResponse(200, { token: "t", role: "AGRICULTEUR" })));

    await expect(loginUser("farmer@aquasol.com", "secret")).resolves.toEqual({ token: "t", role: "AGRICULTEUR" });
  });
});
