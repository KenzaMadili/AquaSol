import { apiRequest } from "./api";

/** Soil moisture of every parcel of a farm, with the "too dry" threshold (irrigation-service). */
export function getSoilMoisture(farmId) {
  return apiRequest(`/irrigation/soil?farmId=${encodeURIComponent(farmId)}`);
}
