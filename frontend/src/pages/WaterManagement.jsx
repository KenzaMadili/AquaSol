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

const EMPTY_CURRENT = { key: -1, level: null, availability: null, error: "", noData: false, loadedAt: null };
const EMPTY_HISTORY = { key: null, data: null, error: "" };

function WaterManagement() {
  const [refreshKey, setRefreshKey] = useState(0);
  const [current, setCurrent] = useState(EMPTY_CURRENT);
  const [period, setPeriod] = useState(PERIODS[1].value);
  const [historyResult, setHistoryResult] = useState(EMPTY_HISTORY);

  // Current level and availability, reloaded by the Refresh button.
  // State is only updated when the response arrives: "loading" is derived below.
  useEffect(() => {
    let ignore = false;

    Promise.all([getWaterLevel(), getWaterAvailability()])
      .then(([level, availability]) => {
        if (ignore) return;
        setCurrent({ key: refreshKey, level, availability, error: "", noData: false, loadedAt: Date.now() });
      })
      .catch((err) => {
        if (ignore) return;
        if (err.status === 404) {
          // The Water Service answers 404 when no measurement has been received yet
          setCurrent({ ...EMPTY_CURRENT, key: refreshKey, noData: true });
        } else {
          // Keep the previous values on screen and show the error
          setCurrent((previous) => ({
            ...previous,
            key: refreshKey,
            error: err.message || "Unable to load water data.",
          }));
        }
      });

    return () => {
      ignore = true;
    };
  }, [refreshKey]);

  const { level, availability, error, noData, loadedAt } = current;
  const loading = current.key !== refreshKey;
  const hasData = level && availability;

  // History: the period is counted back from the latest measurement (simulation time),
  // like the backend does, not from the computer clock
  const lastTimestamp = level?.timestamp;
  const historyKey = lastTimestamp ? `${lastTimestamp}|${period}` : null;

  useEffect(() => {
    if (!lastTimestamp) return undefined;
    let ignore = false;
    const key = `${lastTimestamp}|${period}`;
    const from = new Date(new Date(lastTimestamp).getTime() - period).toISOString();

    getWaterHistory({ from, limit: HISTORY_LIMIT })
      .then((data) => {
        if (!ignore) setHistoryResult({ key, data, error: "" });
      })
      .catch((err) => {
        if (!ignore) setHistoryResult({ key, data: null, error: err.message || "Unable to load the history." });
      });

    return () => {
      ignore = true;
    };
  }, [lastTimestamp, period]);

  const historyLoading = historyKey !== null && historyResult.key !== historyKey;
  const history = historyResult.data;
  const historyError = historyResult.key === historyKey ? historyResult.error : "";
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
            <WaterLevelCard level={level} loadedAt={loadedAt} />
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

            {!historyLoading && history && points.length === 0 && (
              <p className="page-status history-message">No measurement in this period.</p>
            )}

            {points.length > 0 && (
              <>
                {history.sampled && (
                  <p className="field-hint history-message">
                    {points.length.toLocaleString("en-GB")} of{" "}
                    {Number(history.totalInPeriod).toLocaleString("en-GB")} measurements shown, evenly spread over
                    the period.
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