
import { apiRequest } from "./api";

function parcelsPath(farmId) {
  return `/farms/${encodeURIComponent(farmId)}/parcels`;
}

function cropsPath(farmId, parcelId) {
  return `${parcelsPath(farmId)}/${encodeURIComponent(parcelId)}/crops`;
}

export function getParcels(farmId) {
  return apiRequest(parcelsPath(farmId));
}

export function createParcel(farmId, parcel) {
  return apiRequest(parcelsPath(farmId), {
    method: "POST",
    body: parcel,
  });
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

/** Retrieve all crops associated with a parcel. */
export function getParcelCrops(farmId, parcelId) {
  return apiRequest(cropsPath(farmId, parcelId));
}

/** Create a crop for a parcel. */
export function createParcelCrop(farmId, parcelId, crop) {
  return apiRequest(cropsPath(farmId, parcelId), {
    method: "POST",
    body: crop,
  });
}

/** Update crop information or its lifecycle status. */
export function updateParcelCrop(farmId, parcelId, cropId, crop) {
  return apiRequest(
    `${cropsPath(farmId, parcelId)}/${encodeURIComponent(cropId)}`,
    {
      method: "PUT",
      body: crop,
    },
  );
}
