import { apiRequest } from "./api";

function parcelsPath(farmId) {
  return `/farms/${encodeURIComponent(farmId)}/parcels`;
}

export function getParcels(farmId) {
  return apiRequest(parcelsPath(farmId));
}

export function createParcel(farmId, parcel) {
  return apiRequest(parcelsPath(farmId), { method: "POST", body: parcel });
}

export function updateParcel(farmId, parcelId, parcel) {
  return apiRequest(`${parcelsPath(farmId)}/${encodeURIComponent(parcelId)}`, {
    method: "PUT",
    body: parcel,
  });
}

export function deleteParcel(farmId, parcelId) {
  return apiRequest(`${parcelsPath(farmId)}/${encodeURIComponent(parcelId)}`, {
    method: "DELETE",
  });
}

/** Crops of a parcel (current and harvested). */
export function getParcelCrops(farmId, parcelId) {
  return apiRequest(`${parcelsPath(farmId)}/${encodeURIComponent(parcelId)}/crops`);
}