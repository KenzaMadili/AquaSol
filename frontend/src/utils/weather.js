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
// Famille d'icône d'après le texte du fournisseur ("Sunny", "Patchy rain nearby"…).
// WeatherAPI dit "Clear" la nuit et "Sunny" le jour.
export function weatherKind(condition) {
  const text = (condition ?? "").toLowerCase();
  if (/thunder/.test(text)) return "storm";
  if (/snow|sleet|ice|blizzard/.test(text)) return "snow";
  if (/rain|drizzle|shower/.test(text)) return "rain";
  if (/fog|mist|haze/.test(text)) return "fog";
  if (/partly/.test(text)) return "partly";
  if (/cloud|overcast/.test(text)) return "cloud";
  if (/clear/.test(text)) return "moon";
  if (/sun/.test(text)) return "sun";
  return "cloud";
}

