import { formatDateTime, formatLiters, formatPercent } from "../utils/format";

// A measurement older than this is flagged as possibly outdated
const STALE_AFTER_MS = 5 * 60 * 1000;

/** loadedAt: time (in ms) at which the page received the measurement. */
function WaterLevelCard({ level, loadedAt }) {
  const percent = Number(level.levelPercent);
  const hasPercent = Number.isFinite(percent);
  const stale =
    Boolean(level.timestamp) &&
    Boolean(loadedAt) &&
    loadedAt - new Date(level.timestamp).getTime() > STALE_AFTER_MS;
    // Threshold defined once by the Water Service (criticalLevelPercent, belowCriticalLevel)
  const threshold = level.criticalLevelPercent;
  const hasThreshold = threshold !== undefined && threshold !== null;
  const critical = level.belowCriticalLevel === true;
  return (
    <section className="water-card" aria-labelledby="water-level-title">
      <div className="water-card-header">
        <h2 id="water-level-title">Water level</h2>
        <span className="tank-id">Tank {level.tankId ?? "—"}</span>
      </div>

      <p className="water-big">{formatPercent(level.levelPercent)}</p>

      {hasPercent && (
        <div
          className="gauge"
          role="meter"
          aria-label="Tank filling"
          aria-valuemin={0}
          aria-valuemax={100}
          aria-valuenow={percent}
        >
          <div
            className={critical ? "gauge-fill gauge-critical" : "gauge-fill"}
            style={{ width: `${Math.min(Math.max(percent, 0), 100)}%` }}
          />
          {hasThreshold && (
            <div className="gauge-threshold" style={{ left: `${threshold}%` }} aria-hidden="true" />
          )}
        </div>
      )}

      <p className="water-detail">
        {formatLiters(level.levelLiters)} of {formatLiters(level.capacityLiters)}
      </p>

      {critical && (
        <div className="page-error" role="alert">
          Critical water level{hasThreshold ? `: below ${formatPercent(threshold)}` : ""}.
        </div>
      )}

      <p className="water-time">Last measurement: {formatDateTime(level.timestamp)}</p>
      {stale && <p className="stale-badge">Data may be outdated</p>}
    </section>
  );
}

export default WaterLevelCard;