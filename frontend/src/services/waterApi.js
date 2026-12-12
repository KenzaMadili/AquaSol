import { apiRequest } from "./api";

/**
 * Builds "/path?key=value" from the parameters that are defined.
 * URLSearchParams encodes the values, so dates like 2026-11-12T08:00:00Z are sent safely.
 */
function withQuery(path, params) {
  const query = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== "") {
      query.set(key, value);
    }
  });
  const text = query.toString();
  return text ? `${path}?${text}` : path;
}

/** AQUA-19: current level of the tank. */
export function getWaterLevel(tankId) {
  return apiRequest(withQuery("/water/level", { tankId }));
}

/** AQUA-20: available water and consumption. */
export function getWaterAvailability(tankId) {
  return apiRequest(withQuery("/water/availability", { tankId }));
}

/** AQUA-21: measurement history, in chronological order. */
export function getWaterHistory({ tankId, from, to, limit } = {}) {
  return apiRequest(withQuery("/water/history", { tankId, from, to, limit }));
}

export function getReservoirs(farmId) {
  return apiRequest(withQuery("/water/reservoirs", { farmId }));
}

export function associateReservoir(tankId, farmId) {
  return apiRequest(`/water/reservoirs/${encodeURIComponent(tankId)}/association`, {
    method: "PUT", body: { farmId },
  });
}

export function configureReservoir(tankId, capacityLiters, safetyReserveLiters) {
  return apiRequest(`/water/reservoirs/${encodeURIComponent(tankId)}/configuration`, {
    method: "PUT", body: { capacityLiters: Number(capacityLiters), safetyReserveLiters: Number(safetyReserveLiters) },
  });
}

export function getIrrigationWaterConsumption(farmId) {
  return apiRequest(withQuery("/water/irrigation-consumption", { farmId }));
}

export function startWaterPump() { return apiRequest("/water/pump/start", { method: "POST", redirectOnUnauthorized: false }); }
export function stopWaterPump() { return apiRequest("/water/pump/stop", { method: "POST", redirectOnUnauthorized: false }); }
export function getWaterPumpStatus() { return apiRequest("/water/pump/status"); }
