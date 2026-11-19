import { useEffect, useState } from "react";
import { getWaterAvailability, getWaterLevel } from "../services/waterApi";
import WaterLevelCard from "../components/WaterLevelCard";
import WaterAvailabilityCard from "../components/WaterAvailabilityCard";
import "./WaterManagement.css";

function WaterManagement() {
  const [level, setLevel] = useState(null);
  const [availability, setAvailability] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [noData, setNoData] = useState(false);
  const [refreshKey, setRefreshKey] = useState(0);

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

  const hasData = level && availability;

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
        <div className="water-grid">
          <WaterLevelCard level={level} />
          <WaterAvailabilityCard availability={availability} />
        </div>
      )}
    </main>
  );
}

export default WaterManagement;