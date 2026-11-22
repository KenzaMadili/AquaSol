import { apiRequest } from "./api";

// Aucun endpoint ne liste encore les installations : on utilise l'identifiant
// configuré dans le simulation-service (simulation.solar.system-id).
// À remplacer par GET /api/solar/installations quand il existera.
export const KNOWN_INSTALLATIONS = ["solar-system-1"];

// Taille de page maximale acceptée par le solar-service (au-delà : 400).
export const HISTORY_PAGE_SIZE = 200;

// Garde-fou : on ne charge jamais plus de 10 pages (2000 mesures) d'un coup.
export const MAX_HISTORY_PAGES = 10;

// Construit "chemin?cle=valeur&..." en ignorant les paramètres vides.
// URLSearchParams encode les caractères spéciaux (le "+" et le ":" des dates ISO).
function withQuery(path, params) {
  const query = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== "") {
      query.set(key, String(value));
    }
  });
  const text = query.toString();
  return text ? `${path}?${text}` : path;
}

// encodeURIComponent empêche un identifiant de casser ou détourner l'URL.
// Pas de "/api" ici : apiRequest l'ajoute lui-même.
function installationPath(installationId) {
  return `/solar/installations/${encodeURIComponent(installationId)}`;
}

// Dernière puissance (W) et dernière énergie d'intervalle (Wh).
export function getSolarProduction(installationId) {
  return apiRequest(`${installationPath(installationId)}/production`);
}

// Énergie produite sur la période ; consommée, stockée et nette valent null côté backend.
export function getSolarAvailability(installationId, { from, to } = {}) {
  return apiRequest(withQuery(`${installationPath(installationId)}/availability`, { from, to }));
}

// Une seule page d'historique (mesures POWER et ENERGY mélangées).
export function getSolarHistoryPage(
  installationId,
  { from, to, page = 0, size = HISTORY_PAGE_SIZE, sort = "measuredAt,desc" } = {},
) {
  return apiRequest(
    withQuery(`${installationPath(installationId)}/history`, { from, to, page, size, sort }),
  );
}

// Charge plusieurs pages, les plus récentes d'abord, puis renvoie l'ordre chronologique.
// Toujours passer "to" : de nouvelles mesures arrivent toutes les 5 s, et une borne fixe
// évite que les pages se décalent pendant le chargement.
export async function getSolarHistory(installationId, { from, to } = {}) {
  const byId = new Map();
  let page = 0;
  let totalPages = 1;
  let totalElements = 0;

  while (page < totalPages && page < MAX_HISTORY_PAGES) {
    const result = await getSolarHistoryPage(installationId, { from, to, page });
    result.measurements.forEach((item) => byId.set(item.measurementId, item));
    totalPages = result.totalPages;
    totalElements = result.totalElements;
    page += 1;
  }

  const measurements = [...byId.values()].reverse();
  return { measurements, totalElements, truncated: measurements.length < totalElements };
}