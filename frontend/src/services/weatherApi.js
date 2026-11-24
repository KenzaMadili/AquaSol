import { apiRequest } from "./api";

// Le front n'appelle jamais le fournisseur météo directement : sa clé reste dans le
// weather-service. On ne parle qu'au gateway, avec le JWT de l'utilisateur (apiRequest).

// Construit la query string ; URLSearchParams encode les valeurs (dates ISO, etc.).
function weatherQuery(farmId, params = {}) {
  const query = new URLSearchParams({ farmId: String(farmId) });
  Object.entries(params).forEach(([key, value]) => {
    if (value) query.set(key, value);
  });
  return query.toString();
}

// Conditions actuelles pour une ferme (le backend vérifie qu'elle appartient à l'utilisateur).
export function getCurrentWeather(farmId) {
  return apiRequest(`/weather/current?${weatherQuery(farmId)}`);
}

// Prévisions horaires ; sans from/to, le backend renvoie de maintenant jusqu'à l'horizon du fournisseur.
export function getWeatherForecast(farmId, { from, to } = {}) {
  return apiRequest(`/weather/forecast?${weatherQuery(farmId, { from, to })}`);
}