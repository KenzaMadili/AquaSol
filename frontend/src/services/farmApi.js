import { apiRequest } from "./api";

/** Farms of the connected farmer (the owner always comes from the token). */
export function getFarms() {
  return apiRequest("/farms");
}

export function getFarm(farmId) {
  return apiRequest(`/farms/${encodeURIComponent(farmId)}`);
}