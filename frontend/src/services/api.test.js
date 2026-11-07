import { describe, expect, it, vi } from "vitest";
import { apiRequest } from "./api";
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
});