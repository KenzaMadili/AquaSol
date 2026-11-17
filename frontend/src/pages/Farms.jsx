import { useEffect, useState } from "react";
import { Link } from "react-router";
import { getFarms } from "../services/farmApi";
import { formatArea } from "../utils/format";
import "./Farms.css";



function Farms() {
  const [farms, setFarms] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    let ignore = false;

    getFarms()
      .then((data) => {
        if (!ignore) setFarms(data ?? []);
      })
      .catch((err) => {
        if (!ignore) setError(err.message || "Unable to load your farms.");
      })
      .finally(() => {
        if (!ignore) setLoading(false);
      });

    return () => {
      ignore = true;
    };
  }, []);

  return (
    <main className="page-content">
      <p className="page-eyebrow">FARMS</p>
      <h1>My farms</h1>

      {loading && (
        <p className="page-status" role="status">
          Loading your farms...
        </p>
      )}

      {error && (
        <div className="page-error" role="alert">
          {error}
        </div>
      )}

      {!loading && !error && farms.length === 0 && (
        <div className="empty-state">
          <h2>No farm yet</h2>
          <p>Your farms will appear here once they have been created.</p>
        </div>
      )}

      {farms.length > 0 && (
        <ul className="farm-grid">
          {farms.map((farm) => (
            <li key={farm.id}>
              <Link to={`/farms/${farm.id}`} className="farm-card">
                <h2>{farm.name}</h2>
                <p className="farm-location">
                  <span aria-hidden="true">📍</span> {farm.location}
                </p>
                <p className="farm-area">{formatArea(farm.areaHectares)}</p>
                <span className="farm-link">View parcels →</span>
              </Link>
            </li>
          ))}
        </ul>
      )}
    </main>
  );
}

export default Farms;