import { clearSession, getToken } from "./auth";

const API_URL = "/api";

/**
 * Error thrown by API calls. Keeps the HTTP status and the per-field validation
 * details sent by the backend, so pages can react precisely (403, 409, field errors).
 */
export class ApiError extends Error {
  constructor(message, status, details = {}) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.details = details;
  }
}

export async function loginUser(email, password) {
  const response = await fetch(`${API_URL}/auth/login`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      email,
      password,
    }),
  });

  const data = await response.json().catch(() => null);

  if (!response.ok) {
    throw new Error(
      data?.message ||
      "Email ou mot de passe incorrect."
    );
  }

  return data;
}

/**
 * Calls a protected endpoint with the JWT.
 * On 401 (missing or expired token), ends the session and goes back to login.
 */
export async function apiRequest(path, { method = "GET", body, redirectOnUnauthorized = true } = {}) {
  const headers = { "Content-Type": "application/json" };
  const token = getToken();
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }

  let response;
  try {
    response = await fetch(`${API_URL}${path}`, {
      method,
      headers,
      body: body ? JSON.stringify(body) : undefined,
    });
  } catch {
    throw new ApiError("Unable to reach the server. Please try again later.", 0);
  }

  if (response.status === 401 && redirectOnUnauthorized) {
    clearSession();
    window.location.assign("/login?expired=1");
    throw new ApiError("Your session has expired. Please sign in again.", 401);
  }

  const data = await response.json().catch(() => null);

  if (!response.ok) {
    const message =
      response.status === 401
        ? "Session refusée ou expirée. Reconnectez-vous pour commander la pompe."
        :
      response.status === 403
        ? "You do not have permission to perform this action."
        : data?.message || "Something went wrong. Please try again.";
    throw new ApiError(message, response.status, data?.details ?? {});
  }

  return data;
}

export function getMyProfile() {
  return apiRequest("/users/me");
}

export function updateMyProfile(firstName, lastName) {
  return apiRequest("/users/me", {
    method: "PUT",
    body: { firstName, lastName },
  });
}

export function changeMyPassword(currentPassword, newPassword) {
  return apiRequest("/users/me/password", {
    method: "PUT",
    body: { currentPassword, newPassword },
  });
}
