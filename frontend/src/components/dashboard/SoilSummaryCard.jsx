import { Link } from "react-router";
import { ArrowIcon, SproutIcon } from "./icons";

// Humidité du sol par parcelle (irrigation-service). Elle ne fait pas partie du résumé du dashboard-service :
// la page la charge à part, et un échec ici n'empêche pas les autres cartes de s'afficher.
function SoilSummaryCard({ soil }) {
  const parcels = soil.parcels ?? [];
  const dry = parcels.filter((parcel) => parcel.status === "DRY").length;
  const status = soil.error ? "unavailable" : dry > 0 ? "partial" : "available";
  const label = soil.error ? "Unavailable" : dry > 0 ? `${dry} too dry` : null;

  return (
    <article className={`dashboard-card tone-soil status-${status}`} aria-label="Soil moisture">
      <header className="dashboard-card-header">
        <div className="dashboard-card-title">
          <span className="dashboard-icon"><SproutIcon /></span>
          <h2>Soil moisture</h2>
        </div>
        {label ? <span className="dashboard-status">{label}</span> : <span className="dashboard-live" role="img" aria-label="Up to date" title="Up to date" />}
      </header>
      <div className="dashboard-card-body">
        {!soil.loaded && !soil.error && <p className="dashboard-empty">Loading...</p>}
        {soil.error && <p className="dashboard-empty">Soil moisture is unavailable right now.</p>}
        {soil.loaded && !soil.error && parcels.length === 0 && <p className="dashboard-empty">No parcel yet.</p>}
        {parcels.length > 0 && (
          <ul className="dashboard-soil" aria-label="Parcels moisture">
            {parcels.map((parcel) => {
              const value = parcel.moisturePercent;
              const known = value !== null && value !== undefined;
              return (
                <li key={parcel.parcelId} className={parcel.status === "DRY" ? "is-dry" : ""}>
                  <div className="dashboard-soil-row">
                    <span>{parcel.parcelName || `Parcel #${parcel.parcelId}`}</span>
                    <strong>{known ? `${value} %` : "—"}</strong>
                  </div>
                  <div className="dashboard-soil-bar" aria-hidden="true">
                    <span style={{ width: `${known ? Math.max(0, Math.min(100, value)) : 0}%` }} />
                    {parcel.thresholdPercent != null && <i style={{ left: `${parcel.thresholdPercent}%` }} />}
                  </div>
                </li>
              );
            })}
          </ul>
        )}
      </div>
      <footer className="dashboard-card-footer">
        <span className="dashboard-asof">{parcels[0]?.thresholdPercent != null ? `Threshold ${parcels[0].thresholdPercent} %` : ""}</span>
        <Link className="dashboard-link" to="/soil">Soil <ArrowIcon /></Link>
      </footer>
    </article>
  );
}

export default SoilSummaryCard;
