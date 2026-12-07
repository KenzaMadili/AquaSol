import { apiRequest } from "./api";

// Administration (rôle ADMIN) : gestion des comptes (user-service) et état des services (dashboard-service).

export function listUsers() {
  return apiRequest("/users");
}

export function createUser({ email, password, firstName, lastName, role }) {
  return apiRequest("/users", {
    method: "POST",
    body: { email: email.trim(), password, firstName: firstName.trim(), lastName: lastName.trim(), role },
  });
}

export function setUserRole(userId, role) {
  return apiRequest(`/users/${encodeURIComponent(userId)}/role`, { method: "PUT", body: { role } });
}

export function setUserActive(userId, active) {
  return apiRequest(`/users/${encodeURIComponent(userId)}/status`, { method: "PATCH", body: { active } });
}

export function getServicesHealth() {
  return apiRequest("/admin/services/health");
}
