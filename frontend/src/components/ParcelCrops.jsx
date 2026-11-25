import { useEffect, useState } from "react";
import { getParcelCrops } from "../services/parcelApi";
import { formatDay } from "../utils/format";

function ParcelCrops({ farmId, parcelId }) {
  const [crops, setCrops] = useState(null);
  const [error, setError] = useState(false);

  useEffect(() => {
    let ignore = false;

    getParcelCrops(farmId, parcelId)
      .then((data) => {
        if (!ignore) setCrops(data ?? []);
      })
      .catch(() => {
        if (!ignore) setError(true);
      });

    return () => {
      ignore = true;
    };
  }, [farmId, parcelId]);

  if (error) {
    return <p className="crop-note">Crops unavailable.</p>;
  }

  if (crops === null) {
    return <p className="crop-note">Loading crops...</p>;
  }

  if (crops.length === 0) {
    return <p className="crop-note">No crop yet.</p>;
  }

  const activeCrop = crops.find((crop) => crop.status === "ACTIVE");
  const pastCrops = crops.filter((crop) => crop.status === "HARVESTED");

  return (
    <div className="parcel-crops">
      {activeCrop ? (
        <p>
          <span className="crop-badge">Growing</span> {activeCrop.cropName}
          <span className="crop-date"> · harvest expected {formatDay(activeCrop.expectedHarvestDate)}</span>
        </p>
      ) : (
        <p className="crop-note">No active crop.</p>
      )}

      {pastCrops.length > 0 && (
        <p className="crop-history">
          Past crops: {pastCrops.map((crop) => crop.cropName).join(", ")}
        </p>
      )}
    </div>
  );
}

export default ParcelCrops;