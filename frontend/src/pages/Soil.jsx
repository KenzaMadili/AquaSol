import { useEffect, useState } from "react";
import { Link } from "react-router";
import { getFarms } from "../services/farmApi";
import { getSoilMoisture } from "../services/soilApi";
import { formatDateTime } from "../utils/format";
import "./Soil.css";

const statusLabels = {
  DRY: "Too dry",
  OK: "OK",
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
      <div className="soil-heading">
        <div><p className="page-eyebrow">Sensors</p><h1>Soil moisture</h1></div>
        <button type="button" className="secondary-button" onClick={() => setRefreshKey((key) => key + 1)} disabled={loading || !farmId}>Refresh</button>
      </div>

      {farmsError && <p className="page-error" role="alert">{farmsError}</p>}
      {farms === null && !farmsError && <p className="page-status">Loading...</p>}
      {farms?.length === 0 && (
        <section className="empty-state"><h2>No farm yet</h2><p>Create a farm and its parcels in <Link to="/farms">My farms</Link>.</p></section>
      )}

      {farms?.length > 0 && (
        <label className="soil-farm-select">Farm
          <select value={farmId} onChange={(event) => setFarmId(event.target.value)}>
            {farms.map((farm) => <option key={farm.id} value={farm.id}>{farm.name}</option>)}
          </select>
        </label>
      )}

      {result.error && <p className="page-error" role="alert">{result.error}</p>}
      {loading && <p className="page-status">Loading soil moisture...</p>}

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
          const width = value === null || value === undefined ? 0 : Math.max(0, Math.min(100, value));
          return (
            <article key={parcel.parcelId} className={`soil-card soil-${parcel.status.toLowerCase()}`}>
              <div className="soil-card-top">
                <h2>{parcel.parcelName || `Parcel #${parcel.parcelId}`}</h2>
                <span className="soil-status">{statusLabels[parcel.status] ?? parcel.status}</span>
              </div>
              <p className="soil-value">{value === null || value === undefined ? "—" : `${value} %`}</p>
              <div className="soil-gauge" aria-hidden="true">
                <span className="soil-gauge-fill" style={{ width: `${width}%` }} />
                {parcel.thresholdPercent !== null && parcel.thresholdPercent !== undefined && (
                  <span className="soil-gauge-threshold" style={{ left: `${parcel.thresholdPercent}%` }} />
                )}
              </div>
              <small>
                {parcel.thresholdPercent !== null && parcel.thresholdPercent !== undefined
                  ? `Too dry below ${parcel.thresholdPercent} %`
                  : "Threshold not configured"}
                {parcel.measuredAt && ` · measured ${formatDateTime(parcel.measuredAt)}`}
              </small>
            </article>
          );
        })}
      </section>
      <p className="soil-note">Simulated sensors: moisture slowly decreases (evaporation) and rises during an irrigation or after rain.</p>
    </main>
  );
}

export default Soil;
