import { clearSession, getToken } from "./auth";
const API_URL = "/api";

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
export async function apiRequest(path, { method = "GET", body } = {}) {
  const headers = { "Content-Type": "application/json" };
  const token = getToken();
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }

  const response = await fetch(`${API_URL}${path}`, {
    method,
    headers,
    body: body ? JSON.stringify(body) : undefined,
  });

  if (response.status === 401) {
    clearSession();
    window.location.assign("/login?expired=1");
    throw new Error("Your session has expired. Please sign in again.");
  }

  const data = await response.json().catch(() => null);

  if (!response.ok) {
    throw new Error(data?.message || "Something went wrong. Please try again.");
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