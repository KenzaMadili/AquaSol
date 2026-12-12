import { useEffect, useState } from "react";
import { Link } from "react-router";
import { getFarms } from "../services/farmApi";
import { getSoilMoisture } from "../services/soilApi";
import { formatTime } from "../utils/format";
import { DropIcon, SproutIcon } from "../components/dashboard/icons";
import AnimatedNumber from "../components/ui/AnimatedNumber";
import { SkeletonCards } from "../components/ui/Skeleton";
import "./Soil.css";

const statusLabels = {
  DRY: "Too dry",
  OK: "Good",
  NO_DATA: "No measurement yet",
  NO_THRESHOLD: "No threshold configured",
};

// Humidité du sol de chaque parcelle : la donnée principale pour décider d'irriguer.
function Soil() {
  const [farms, setFarms] = useState(null);
  const [farmId, setFarmId] = useState("");
  const [farmsError, setFarmsError] = useState("");
  const [result, setResult] = useState({ key: "", parcels: [], error: "" });
  const [refreshKey, setRefreshKey] = useState(0);

  useEffect(() => {
    let ignore = false;
    getFarms()
      .then((items) => {
        if (ignore) return;
        setFarms(items);
        if (items.length) setFarmId(String(items[0].id));
      })
      .catch((error) => { if (!ignore) setFarmsError(error.message); });
    return () => { ignore = true; };
  }, []);

  const requestKey = farmId ? `${farmId}-${refreshKey}` : "";

  useEffect(() => {
    if (!requestKey) return undefined;
    let ignore = false;
    getSoilMoisture(farmId)
      .then((parcels) => { if (!ignore) setResult({ key: requestKey, parcels, error: "" }); })
      .catch((error) => { if (!ignore) setResult((state) => ({ ...state, key: requestKey, error: error.message })); });
    return () => { ignore = true; };
  }, [farmId, requestKey]);

  const loading = Boolean(requestKey) && result.key !== requestKey;
  const dryCount = result.parcels.filter((parcel) => parcel.status === "DRY").length;

  return (
    <main className="page-content soil-page">
      <section className="page-hero soil-hero" aria-label="Soil overview">
        <div>
          <h1>Soil moisture</h1>
          {!loading && result.parcels.length > 0 && (
            <p className="soil-hero-chips">
              <span>{result.parcels.length} parcel{result.parcels.length > 1 ? "s" : ""}</span>
            </p>
          )}
        </div>
        <div className="soil-hero-actions">
          {farms?.length > 1 && (
            <label className="page-hero-select">Farm
              <select value={farmId} onChange={(event) => setFarmId(event.target.value)}>
                {farms.map((farm) => <option key={farm.id} value={farm.id}>{farm.name}</option>)}
              </select>
            </label>
          )}
          <button type="button" className="page-hero-button" onClick={() => setRefreshKey((key) => key + 1)} disabled={loading || !farmId}>Refresh</button>
        </div>
      </section>

      {farmsError && <p className="page-error" role="alert">{farmsError}</p>}
      {farms === null && !farmsError && <SkeletonCards label="Loading..." count={3} />}
      {farms?.length === 0 && (
        <section className="empty-state"><h2>No farm yet</h2><p>Create a farm and its parcels in <Link to="/farms">My farms</Link>.</p></section>
      )}


      {result.error && <p className="page-error" role="alert">{result.error}</p>}
      {loading && <SkeletonCards label="Loading soil moisture..." count={3} />}

      {!loading && result.key && result.parcels.length === 0 && !result.error && (
        <section className="empty-state"><h2>No parcel yet</h2><p>Add parcels to this farm to follow their soil moisture.</p></section>
      )}

      {!loading && dryCount > 0 && (
        <p className="soil-banner" role="status">
          {dryCount === 1 ? "1 parcel is" : `${dryCount} parcels are`} below the moisture threshold.{" "}
          <Link to="/irrigation">Open irrigation recommendations</Link>
        </p>
      )}

      <section className="soil-grid" aria-label="Parcels">
        {!loading && result.parcels.map((parcel) => {
          const value = parcel.moisturePercent;
          const known = value !== null && value !== undefined;
          const width = known ? Math.max(0, Math.min(100, value)) : 0;
          const hasThreshold = parcel.thresholdPercent !== null && parcel.thresholdPercent !== undefined;
          return (
            <article key={parcel.parcelId} className={`soil-card soil-${parcel.status.toLowerCase()}`}>
              <div className="soil-card-top">
                <span className="soil-card-icon"><SproutIcon /></span>
                <h2>{parcel.parcelName || `Parcel #${parcel.parcelId}`}</h2>
                <span className="soil-status">{statusLabels[parcel.status] ?? parcel.status}</span>
              </div>
              {parcel.thresholdPercent != null && (
                <p className="soil-crop">{parcel.cropName || "No crop"} · threshold {parcel.thresholdPercent} %</p>
              )}
              <p className="soil-value">{known ? <AnimatedNumber value={value} format={(shown) => `${shown} %`} /> : "—"}</p>
              {/* Scale: ochre below the crop threshold, green above; the dot is the reading */}
              <div
                className={`soil-gauge ${hasThreshold ? "has-threshold" : ""}`}
                style={{ "--threshold": `${hasThreshold ? Math.max(0, Math.min(100, parcel.thresholdPercent)) : 0}%` }}
                aria-hidden="true"
              >
                {hasThreshold && <span className="soil-gauge-threshold" style={{ left: `${parcel.thresholdPercent}%` }} />}
                {known && <span className="soil-gauge-clip"><span className="soil-gauge-marker" style={{ transform: `translateX(${width}%)` }}><span /></span></span>}
              </div>
              <div className="soil-card-bottom">
                <small>{parcel.measuredAt ? formatTime(parcel.measuredAt) : ""}</small>
                <Link className={`soil-irrigate ${parcel.status === "DRY" ? "is-urgent" : ""}`} to={`/irrigation?farmId=${farmId}&parcelId=${parcel.parcelId}`} aria-label={`Irrigate ${parcel.parcelName || `parcel ${parcel.parcelId}`}`}>
                  <DropIcon /> Irrigate
                </Link>
              </div>
            </article>
          );
        })}
      </section>
    </main>
  );
}

export default Soil;
