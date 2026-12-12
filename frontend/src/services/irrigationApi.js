import { apiRequest } from "./api";

function withQuery(path, params) {
  const query = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== "") query.set(key, value);
  });
  const suffix = query.toString();
  return suffix ? `${path}?${suffix}` : path;
}

export function getPumps(farmId) {
  return apiRequest(withQuery("/irrigation/pumps", { farmId }));
}

export function startIrrigation(farmId, parcelId) {
  return apiRequest("/irrigations/start", { method: "POST", body: { farmId: Number(farmId), parcelId: Number(parcelId) } });
}

export function stopIrrigation(irrigationId) {
  return apiRequest(`/irrigations/${encodeURIComponent(irrigationId)}/stop`, { method: "POST" });
}

export function createIrrigationSchedule({ farmId, parcelId, scheduledAt, durationMinutes }) {
  return apiRequest("/irrigations/schedules", {
    method: "POST",
    body: { farmId: Number(farmId), parcelId: Number(parcelId), scheduledAt, durationMinutes: Number(durationMinutes) },
  });
}

export function getSchedules(parcelId) {
  return apiRequest(withQuery("/irrigations/schedules", { parcelId }));
}

export function cancelSchedule(scheduleId) {
  return apiRequest(`/irrigations/schedules/${encodeURIComponent(scheduleId)}/cancel`, { method: "PATCH" });
}

export function getIrrigationHistory({ farmId, parcelId, from, to, page = 0, size = 20 } = {}) {
  return apiRequest(withQuery("/irrigation/history", { farmId, parcelId, from, to, page, size }));
}
