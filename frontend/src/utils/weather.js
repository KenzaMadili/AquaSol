// Unités du contrat weather-service (README, AQUA-44) : les DTO ne les renvoient pas.
export const WEATHER_UNITS = {
  temperature: "°C",
  windSpeed: "km/h",
  precipitation: "mm",
  percent: "%",
};

// Une réponse fraîche a été demandée au fournisseur juste avant d'arriver.
// Au-delà de cette marge, elle sort forcément du cache du backend (10 min ou 60 min).
export const CACHE_MARGIN_MS = 60 * 1000;

// retrievedAt : moment de l'appel au fournisseur ; loadedAt : moment où la page a reçu la réponse.
export function isCached(retrievedAt, loadedAt) {
  if (!retrievedAt || !loadedAt) return false;
  return loadedAt - new Date(retrievedAt).getTime() > CACHE_MARGIN_MS;
}

// Âge de la donnée en minutes entières (0 si inconnue ou dans le futur).
export function minutesAgo(retrievedAt, loadedAt) {
  if (!retrievedAt || !loadedAt) return 0;
  return Math.max(0, Math.floor((loadedAt - new Date(retrievedAt).getTime()) / 60000));
}