import { useEffect, useState } from "react";
import { getWaterAvailability, getWaterHistory, getWaterLevel } from "../services/waterApi";
import WaterLevelCard from "../components/WaterLevelCard";
import WaterAvailabilityCard from "../components/WaterAvailabilityCard";
import WaterConsumptionChart from "../components/WaterConsumptionChart";
import WaterHistory from "../components/WaterHistory";
import "./WaterManagement.css";

const MINUTE = 60 * 1000;
const PERIODS = [
  { label: "Last 15 minutes", value: 15 * MINUTE },
  { label: "Last hour", value: 60 * MINUTE },
  { label: "Last 6 hours", value: 6 * 60 * MINUTE },
  { label: "Last 24 hours", value: 24 * 60 * MINUTE },
];
// Maximum accepted by the Water Service
const HISTORY_LIMIT = 1000;

function WaterManagement() {
  const [level, setLevel] = useState(null);
  const [availability, setAvailability] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [noData, setNoData] = useState(false);
  const [refreshKey, setRefreshKey] = useState(0);

  const [period, setPeriod] = useState(PERIODS[1].value);
  const [history, setHistory] = useState(null);
  const [historyLoading, setHistoryLoading] = useState(false);
  const [historyError, setHistoryError] = useState("");

  // Current level and availability, reloaded by the Refresh button
  useEffect(() => {
    let ignore = false;
    setLoading(true);
    setError("");

    Promise.all([getWaterLevel(), getWaterAvailability()])
      .then(([levelData, availabilityData]) => {
        if (ignore) return;
        setLevel(levelData);
        setAvailability(availabilityData);
        setNoData(false);
      })
      .catch((err) => {
        if (ignore) return;
        if (err.status === 404) {
          // The Water Service answers 404 when no measurement has been received yet
          setNoData(true);
          setLevel(null);
          setAvailability(null);
        } else {
          setError(err.message || "Unable to load water data.");
        }
      })
      .finally(() => {
        if (!ignore) setLoading(false);
      });

    return () => {
      ignore = true;
    };
  }, [refreshKey]);

  // History: the period is counted back from the latest measurement (simulation time),
  // like the backend does, not from the computer clock
  const lastTimestamp = level?.timestamp;

  useEffect(() => {
    if (!lastTimestamp) return undefined;
    let ignore = false;
    setHistoryLoading(true);
    setHistoryError("");

    const from = new Date(new Date(lastTimestamp).getTime() - period).toISOString();

    getWaterHistory({ from, limit: HISTORY_LIMIT })
      .then((data) => {
        if (!ignore) setHistory(data);
      })
      .catch((err) => {
        if (!ignore) setHistoryError(err.message || "Unable to load the history.");
      })
      .finally(() => {
        if (!ignore) setHistoryLoading(false);
      });

    return () => {
      ignore = true;
    };
  }, [lastTimestamp, period]);

  const hasData = level && availability;
  const points = history?.points ?? [];

  return (
    <main className="page-content">
      <div className="page-title-row">
        <div>
          <p className="page-eyebrow">WATER</p>
          <h1>Water management</h1>
        </div>
        <button
          type="button"
          className="secondary-button"
          onClick={() => setRefreshKey((key) => key + 1)}
          disabled={loading}
        >
          {loading ? "Refreshing..." : "Refresh"}
        </button>
      </div>

      {loading && !hasData && !error && !noData && (
        <p className="page-status" role="status">
          Loading water data...
        </p>
      )}

      {error && (
        <div className="page-error" role="alert">
          {error}
        </div>
      )}

      {noData && (
        <div className="empty-state">
          <h2>No water measurement yet</h2>
          <p>Measurements will appear here as soon as the tank sends its first data.</p>
        </div>
      )}

      {hasData && (
        <>
          <div className="water-grid">
            <WaterLevelCard level={level} />
            <WaterAvailabilityCard availability={availability} />
          </div>

          <section className="water-card" aria-labelledby="water-history-title">
            <div className="water-card-header">
              <h2 id="water-history-title">History</h2>
              <div className="period-filter">
                <label htmlFor="water-period">Period</label>
                <select
                  id="water-period"
                  value={period}
                  onChange={(e) => setPeriod(Number(e.target.value))}
                >
                  {PERIODS.map((option) => (
                    <option key={option.value} value={option.value}>
                      {option.label}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            {historyLoading && !history && <p className="page-status">Loading history...</p>}

            {historyError && (
              <div className="page-error history-message" role="alert">
                {historyError}
              </div>
            )}

            {history && points.length === 0 && (
              <p className="page-status history-message">No measurement in this period.</p>
            )}

            {points.length > 0 && (
              <>
                {history.count >= HISTORY_LIMIT && (
                  <p className="field-hint history-message">
                    Only the latest {HISTORY_LIMIT.toLocaleString("en-GB")} measurements of this period are shown.
                  </p>
                )}
                <WaterConsumptionChart points={points} />
                <WaterHistory key={period} points={points} />
              </>
            )}
          </section>
        </>
      )}
    </main>
  );
}

export default WaterManagement;