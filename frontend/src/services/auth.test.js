import { describe, expect, it } from "vitest";
import { clearSession, getRole, getToken, isAuthenticated, saveSession } from "./auth";
import { createToken } from "../test/tokens";

describe("auth session", () => {
  it("is not authenticated without a token", () => {
    expect(isAuthenticated()).toBe(false);
  });

  it("is authenticated with a valid token", () => {
    saveSession(createToken(3600), "AGRICULTEUR");

    expect(isAuthenticated()).toBe(true);
    expect(getRole()).toBe("AGRICULTEUR");
  });

  it("is not authenticated with an expired token", () => {
    saveSession(createToken(-60), "AGRICULTEUR");

    expect(isAuthenticated()).toBe(false);
  });

  it("is not authenticated with a malformed token", () => {
    saveSession("not-a-jwt", "AGRICULTEUR");

    expect(isAuthenticated()).toBe(false);
  });

  it("removes the session on logout", () => {
    saveSession(createToken(3600), "ADMIN");
    clearSession();

    expect(getToken()).toBeNull();
    expect(getRole()).toBeNull();
  });
});