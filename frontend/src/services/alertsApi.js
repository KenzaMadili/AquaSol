import { apiRequest } from "./api";

export function getAlerts({ page = 0, size = 50 } = {}) {
  return apiRequest(`/alerts?page=${page}&size=${size}`);
}

export function updateAlertStatus(alertId, status) {
  return apiRequest(`/alerts/${encodeURIComponent(alertId)}/status`, {
    method: "PATCH",
    body: { status },
  });
}
