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

const SERVER_UNREACHABLE = "Unable to reach the server. Please try again later.";

// Une erreur 5xx sans message (ex. Vite qui ne joint pas le gateway, gateway qui ne joint pas
// le service) veut dire que le serveur est injoignable, pas que l'utilisateur s'est trompé.
function serverErrorMessage(response, data) {
  if (data?.message) return data.message;
  return response.status >= 500 ? SERVER_UNREACHABLE : "Something went wrong. Please try again.";
}

export async function loginUser(email, password) {
  let response;
  try {
    response = await fetch(`${API_URL}/auth/login`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        email,
        password,
      }),
    });
  } catch {
    // Réseau coupé : on ne doit surtout pas laisser croire que le mot de passe est faux.
    throw new ApiError(SERVER_UNREACHABLE, 0);
  }

  const data = await response.json().catch(() => null);

  if (!response.ok) {
    if (response.status === 401) {
      // Message volontairement générique : on ne dit pas si c'est l'e-mail ou le mot de passe.
      throw new ApiError("Incorrect email or password.", 401);
    }
    if (response.status === 400) {
      throw new ApiError(data?.message || "Please enter a valid email and password.", 400);
    }
    throw new ApiError(serverErrorMessage(response, data), response.status);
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
    throw new ApiError(SERVER_UNREACHABLE, 0);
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
        ? "Your session was refused or has expired. Please sign in again."
        : response.status === 403
          ? "You do not have permission to perform this action."
          : serverErrorMessage(response, data);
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
