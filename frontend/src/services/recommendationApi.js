import { apiRequest } from "./api";

export function getRecommendations(parcelId) {
  const query = parcelId ? `?parcelId=${encodeURIComponent(parcelId)}` : "";
  return apiRequest(`/irrigation/recommendations${query}`);
}

export function getRecommendationDetails(recommendationId) {
  return apiRequest(`/irrigation/recommendations/${encodeURIComponent(recommendationId)}`);
}

export function generateRecommendation(parcelId) {
  return apiRequest("/irrigation/recommendations", { method: "POST", body: { parcelId: Number(parcelId) } });
}

export function applyRecommendation(recommendationId, { executionMode, scheduledAt } = {}) {
  return apiRequest(`/irrigation/recommendations/${encodeURIComponent(recommendationId)}/apply`, {
    method: "POST",
    body: { executionMode, confirmation: true, ...(scheduledAt ? { scheduledAt } : {}) },
  });
}
