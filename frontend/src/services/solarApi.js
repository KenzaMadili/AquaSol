
import { apiRequest } from "./api";

// Taille de page maximale acceptée par le solar-service (au-delà : 400).
export const HISTORY_PAGE_SIZE = 200;

// Garde-fou : on ne charge jamais plus de 10 pages (2000 mesures) d'un coup.
export const MAX_HISTORY_PAGES = 10;

// Construit "chemin?clé=valeur&..." en ignorant les paramètres vides.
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

// Encode l'identifiant pour éviter de casser ou détourner l'URL.
function installationPath(installationId) {
  return `/solar/installations/${encodeURIComponent(installationId)}`;
}

// Installations des fermes de l'utilisateur connecté.
export function getSolarInstallations() {
  return apiRequest("/solar/installations");
}

// Enregistrement d'une installation solaire sur une ferme existante.
export function createSolarInstallation({ installationId, farmId }) {
  return apiRequest("/solar/installations", {
    method: "POST",
    body: {
      installationId: installationId.trim(),
      farmId: Number(farmId),
    },
  });
}

// Dernière puissance (W) et dernière énergie d'intervalle (Wh).
export function getSolarProduction(installationId) {
  return apiRequest(`${installationPath(installationId)}/production`);
}

// Énergie produite sur la période.
export function getSolarAvailability(installationId, { from, to } = {}) {
  return apiRequest(
      withQuery(`${installationPath(installationId)}/availability`, { from, to }),
  );
}

// Une seule page d'historique (mesures POWER et ENERGY mélangées).
export function getSolarHistoryPage(
    installationId,
    { from, to, type, page = 0, size = HISTORY_PAGE_SIZE, sort = "measuredAt,desc" } = {},
) {
  return apiRequest(
      withQuery(`${installationPath(installationId)}/history`, {
        from,
        to,
        type,
        page,
        size,
        sort,
      }),
  );
}

// Charge plusieurs pages, les plus récentes d'abord, puis renvoie l'ordre chronologique.
// type (POWER, ENERGY…) limite aux mesures utiles : 24 h de puissance = 1440 points au lieu de 5760.
export async function getSolarHistory(installationId, { from, to, type } = {}) {
  const byId = new Map();
  let page = 0;
  let totalPages = 1;
  let totalElements = 0;

  while (page < totalPages && page < MAX_HISTORY_PAGES) {
    const result = await getSolarHistoryPage(installationId, { from, to, type, page });
    result.measurements.forEach((item) => byId.set(item.measurementId, item));
    totalPages = result.totalPages;
    totalElements = result.totalElements;
    page += 1;
  }

  const measurements = [...byId.values()].reverse();

  return {
    measurements,
    totalElements,
    truncated: measurements.length < totalElements,
  };
}