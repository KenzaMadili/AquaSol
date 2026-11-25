import { useEffect, useState } from "react";
import AlertsCard from "../components/dashboard/AlertsCard";
import FarmSummaryCard from "../components/dashboard/FarmSummaryCard";
import IrrigationSummaryCard from "../components/dashboard/IrrigationSummaryCard";
import SolarSummaryCard from "../components/dashboard/SolarSummaryCard";
import WaterSummaryCard from "../components/dashboard/WaterSummaryCard";
import WeatherSummaryCard from "../components/dashboard/WeatherSummaryCard";
import { getDashboard } from "../services/dashboardApi";
import { getFarms } from "../services/farmApi";
import { formatDateTime } from "../utils/format";
import "./Dashboard.css";

// Le backend n'a pas de cache : on redemande simplement le résumé toutes les minutes.
const AUTO_REFRESH_MS = 60 * 1000;

const EMPTY_RESULT = { key: null, farmKey: null, dashboard: null, error: "", noFarm: false };

// Erreurs globales documentées par le dashboard-service (401 et 403 : déjà traduits par apiRequest).
function dashboardErrorMessage(error) {
  if (error.status === 503) {
    return "Your farm cannot be identified right now. Please try again in a few minutes.";
  }
  return error.message;
}

function Dashboard() {
  const [farms, setFarms] = useState([]);
  const [selectedFarmId, setSelectedFarmId] = useState(null);
  const [refreshKey, setRefreshKey] = useState(0);
  const [result, setResult] = useState(EMPTY_RESULT);

  // Liste des fermes, seulement pour le sélecteur. Elle est facultative : sans elle, le backend
  // choisit la ferme de plus petit identifiant, et il vérifie toujours la propriété.
  useEffect(() => {
    let ignore = false;
    getFarms()
      .then((list) => {
        if (!ignore) setFarms(list);
      })
      .catch(() => {
        // Pas de sélecteur en cas d'échec : le tableau de bord reste utilisable.
      });
    return () => {
      ignore = true;
    };
  }, []);

  // Rafraîchissement automatique.
  useEffect(() => {
    const timer = setInterval(() => setRefreshKey((key) => key + 1), AUTO_REFRESH_MS);
    return () => clearInterval(timer);
  }, []);

  const farmKey = selectedFarmId ?? "default";
  const requestKey = `${farmKey}|${refreshKey}`;

  useEffect(() => {
    let ignore = false;
    getDashboard(selectedFarmId)
      .then((dashboard) => {
        if (!ignore) setResult({ key: requestKey, farmKey, dashboard, error: "", noFarm: false });
      })
      .catch((error) => {
        if (ignore) return;
        if (error.status === 404) {
          setResult({ key: requestKey, farmKey, dashboard: null, error: "", noFarm: true });
          return;
        }
        // Une erreur garde le dernier résumé de la même ferme au lieu de vider l'écran.
        setResult((previous) => ({
          key: requestKey,
          farmKey,
          dashboard: previous.farmKey === farmKey ? previous.dashboard : null,
          error: dashboardErrorMessage(error),
          noFarm: false,
        }));
      });
    return () => {
      ignore = true;
    };
  }, [selectedFarmId, farmKey, requestKey]);

  const loading = result.key !== requestKey;
  const dashboard = result.farmKey === farmKey ? result.dashboard : null;
  const farmId = dashboard?.farmSummary?.id ?? selectedFarmId;
  const incomplete = dashboard
    ? Object.values(dashboard.dataAvailability ?? {}).filter((status) => status !== "AVAILABLE").length
    : 0;

  return (
    <main className="page-content dashboard-page">
      <div className="dashboard-title-row">
        <div>
          <p className="page-eyebrow">Dashboard</p>
          <h1>{dashboard?.farmSummary?.name ?? "My farm"}</h1>
          {dashboard?.generatedAt && (
            <p className="field-hint">
              Updated {formatDateTime(dashboard.generatedAt, { withSeconds: true })} · refreshes every minute
            </p>
          )}
        </div>
        <div className="dashboard-actions">
          {farms.length > 1 && (
            <label className="dashboard-farm">
              Farm
              <select value={farmId ?? ""} onChange={(event) => setSelectedFarmId(Number(event.target.value))}>
                {farms.map((farm) => (
                  <option key={farm.id} value={farm.id}>
                    {farm.name}
                  </option>
                ))}
              </select>
            </label>
          )}
          <button
            type="button"
            className="dashboard-button"
            onClick={() => setRefreshKey((key) => key + 1)}
            disabled={loading}
          >
            {loading ? "Refreshing..." : "Refresh"}
          </button>
        </div>
      </div>

      {result.error && (
        <p className="page-error" role="alert">
          {result.error}
        </p>
      )}

      {loading && !dashboard && !result.noFarm && <p className="page-status">Loading...</p>}

      {result.noFarm && (
        <section className="empty-state">
          <h2>No farm yet</h2>
          <p>Your dashboard will appear once a farm is linked to your account.</p>
        </section>
      )}

      {dashboard && (
        <>
          {incomplete > 0 && (
            <p className="dashboard-notice">
              {incomplete === 1 ? "1 section is" : `${incomplete} sections are`} incomplete or unavailable. The
              other information is shown normally.
            </p>
          )}
          <div className="dashboard-grid">
            <FarmSummaryCard farm={dashboard.farmSummary} />
            <WaterSummaryCard section={dashboard.waterSummary} />
            <SolarSummaryCard section={dashboard.solarSummary} />
            <WeatherSummaryCard section={dashboard.weatherSummary} />
            <IrrigationSummaryCard section={dashboard.irrigationSummary} />
            <AlertsCard section={dashboard.recentAlerts} />
          </div>
        </>
      )}
    </main>
  );
}

export default Dashboard;