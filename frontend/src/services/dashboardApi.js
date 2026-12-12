import { apiRequest } from "./api";

// Une seule API pour tout le tableau de bord : le dashboard-service (BFF) interroge lui-même
// les autres services avec le JWT de l'utilisateur. farmId est facultatif : sans lui, le backend
// choisit la ferme de plus petit identifiant, et il vérifie toujours qu'elle appartient à l'utilisateur.
export function getDashboard(farmId) {
  const query = farmId ? `?farmId=${encodeURIComponent(farmId)}` : "";
  return apiRequest(`/dashboard${query}`);
}