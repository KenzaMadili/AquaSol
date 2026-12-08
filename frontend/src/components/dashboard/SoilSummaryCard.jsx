import { Link } from "react-router";
import { LiveDot } from "../ui/Badge";
import { SkeletonBlock } from "../ui/Skeleton";
import { ArrowIcon, SproutIcon } from "./icons";

function clampPercent(value) {
  return Math.max(0, Math.min(100, value));
}

// Humidité du sol par parcelle (irrigation-service). Elle ne fait pas partie du résumé du dashboard-service :
// la page la charge à part, et un échec ici n'empêche pas les autres cartes de s'afficher.
// Échelle : sous le seuil de la culture = trop sec (ocre), au-dessus = suffisant (vert) ; le rond = la mesure.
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
        {label ? <span className="dashboard-status">{label}</span> : <LiveDot />}
      </header>
      <div className="dashboard-card-body">
        {!soil.loaded && !soil.error && <SkeletonBlock label="Loading..." lines={3} />}
        {soil.error && <p className="dashboard-empty">Soil moisture is unavailable right now.</p>}
        {soil.loaded && !soil.error && parcels.length === 0 && <p className="dashboard-empty">No parcel yet.</p>}
        {parcels.length > 0 && (
          <ul className="dashboard-soil" aria-label="Parcels moisture">
            {parcels.map((parcel) => {
              const value = parcel.moisturePercent;
              const known = value !== null && value !== undefined;
              const threshold = parcel.thresholdPercent;
              const hasThreshold = threshold !== null && threshold !== undefined;
              return (
                <li key={parcel.parcelId} className={parcel.status === "DRY" ? "is-dry" : ""}>
                  <div className="dashboard-soil-row">
                    <span>{parcel.parcelName || `Parcel #${parcel.parcelId}`}{parcel.cropName && <small> · {parcel.cropName}</small>}</span>
                    <strong>{known ? `${value} %` : "—"}</strong>
                  </div>
                  <div
                    className={`dashboard-soil-scale ${hasThreshold ? "has-threshold" : ""}`}
                    style={{ "--threshold": `${hasThreshold ? clampPercent(threshold) : 0}%` }}
                    aria-hidden="true"
                  >
                    {hasThreshold && <i style={{ left: `${clampPercent(threshold)}%` }} />}
                    {known && (
                      <span className="dashboard-soil-clip">
                        <span className="dashboard-soil-marker" style={{ transform: `translateX(${clampPercent(value)}%)` }}>
                          <span />
                        </span>
                      </span>
                    )}
                  </div>
                </li>
              );
            })}
          </ul>
        )}
      </div>
      <footer className="dashboard-card-footer">
        <span className="dashboard-asof">Mark = threshold of the crop</span>
        <Link className="dashboard-link" to="/soil">Soil <ArrowIcon /></Link>
      </footer>
    </article>
  );
}

export default SoilSummaryCard;
