
import { apiRequest } from "./api";

/** Get all farms of the authenticated farmer. */
export function getFarms() {
  return apiRequest("/farms");
}

/** Get one farm. */
export function getFarm(farmId) {
  return apiRequest(`/farms/${encodeURIComponent(farmId)}`);
}

/** Create a farm. */
export function createFarm({ name, location, areaHectares }) {
  return apiRequest("/farms", {
    method: "POST",
    body: {
      name: name.trim(),
      location: location.trim(),
      areaHectares: Number(areaHectares),
    },
  });
}

/** Update an existing farm. */
export function updateFarm(farmId, { name, location, areaHectares }) {
  return apiRequest(`/farms/${encodeURIComponent(farmId)}`, {
    method: "PUT",
    body: {
      name: name.trim(),
      location: location.trim(),
      areaHectares: Number(areaHectares),
    },
  });
}