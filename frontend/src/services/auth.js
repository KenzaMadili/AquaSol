const TOKEN_KEY = "token";
const ROLE_KEY = "role";

export function saveSession(token, role) {
  localStorage.setItem(TOKEN_KEY, token);
  localStorage.setItem(ROLE_KEY, role);
}

export function getToken() {
  return localStorage.getItem(TOKEN_KEY);
}

export function getRole() {
  return localStorage.getItem(ROLE_KEY);
}

export function clearSession() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(ROLE_KEY);
}

/**
 * True if a token exists and has not expired yet.
 * The payload is only read here, not verified: the User Service verifies the signature.
 */
export function isAuthenticated() {
  const token = getToken();
  if (!token) return false;

  try {
    const payload = JSON.parse(atob(token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/")));
    return payload.exp * 1000 > Date.now();
  } catch {
    return false;
  }
}

/** Email of the connected user, read from the token (not verified here). */
export function getEmail() {
  const token = getToken();
  if (!token) return null;
  try {
    const payload = JSON.parse(atob(token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/")));
    return payload.email ?? payload.sub ?? null;
  } catch {
    return null;
  }
}

// Page d'accueil selon le rôle : le Dashboard pour l'agriculteur, l'administration pour l'admin.
export function homePath() {
  const role = getRole();
  if (role === "AGRICULTEUR") return "/dashboard";
  if (role === "ADMIN") return "/admin";
  return "/profile";
}