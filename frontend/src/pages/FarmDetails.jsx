import { useEffect, useState } from "react";
import { Link, useParams } from "react-router";
import { getFarm } from "../services/farmApi";
import { getParcels } from "../services/parcelApi";
import ParcelCrops from "../components/ParcelCrops";
import { formatArea } from "../utils/format";
import "./FarmDetails.css";

function FarmDetails() {
  const { farmId } = useParams();
  const [farm, setFarm] = useState(null);
  const [parcels, setParcels] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    let ignore = false;

    Promise.all([getFarm(farmId), getParcels(farmId)])
      .then(([farmData, parcelData]) => {
        if (ignore) return;
        setFarm(farmData);
        setParcels(parcelData ?? []);
      })
      .catch((err) => {
        if (ignore) return;
        setError(
          err.status === 404
            ? "This farm does not exist or does not belong to you."
            : err.message || "Unable to load this farm.",
        );
      })
      .finally(() => {
        if (!ignore) setLoading(false);
      });

    return () => {
      ignore = true;
    };
  }, [farmId]);

  const usedArea = parcels.reduce((sum, parcel) => sum + Number(parcel.areaHectares), 0);
  const freeArea = farm ? Math.max(Number(farm.areaHectares) - usedArea, 0) : 0;

  return (
    <main className="page-content">
      <Link to="/farms" className="back-link">
        ← Back to my farms
      </Link>

      {loading && (
        <p className="page-status" role="status">
          Loading farm...
        </p>
      )}

      {error && (
        <div className="page-error" role="alert">
          {error}
        </div>
      )}

      {farm && (
        <>
          <p className="page-eyebrow">FARM</p>
          <h1>{farm.name}</h1>

          <dl className="farm-summary">
            <div>
              <dt>Location</dt>
              <dd>{farm.location}</dd>
            </div>
            <div>
              <dt>Total area</dt>
              <dd>{formatArea(farm.areaHectares)}</dd>
            </div>
            <div>
              <dt>Used by parcels</dt>
              <dd>{formatArea(usedArea)}</dd>
            </div>
            <div>
              <dt>Available</dt>
              <dd>{formatArea(freeArea)}</dd>
            </div>
          </dl>

          <section className="parcels-section" aria-labelledby="parcels-title">
            <div className="section-header">
              <h2 id="parcels-title">Parcels</h2>
            </div>

            {parcels.length === 0 ? (
              <div className="empty-state">
                <h3>No parcel yet</h3>
                <p>Add a first parcel to start managing this farm.</p>
              </div>
            ) : (
              <ul className="parcel-list">
                {parcels.map((parcel) => (
                  <li key={parcel.id} className="parcel-card">
                    <div className="parcel-main">
                      <h3>{parcel.name}</h3>
                      <p className="parcel-meta">
                        {parcel.location} · {formatArea(parcel.areaHectares)}
                      </p>
                    </div>
                    <ParcelCrops farmId={farm.id} parcelId={parcel.id} />
                  </li>
                ))}
              </ul>
            )}
          </section>
        </>
      )}
    </main>
  );
}

export default FarmDetails;