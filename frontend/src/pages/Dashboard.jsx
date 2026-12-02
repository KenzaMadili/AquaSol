import { useEffect, useState } from "react";
import { Link } from "react-router";
import AlertsCard from "../components/dashboard/AlertsCard";
import { PinIcon } from "../components/dashboard/icons";
import IrrigationSummaryCard from "../components/dashboard/IrrigationSummaryCard";
import SolarSummaryCard from "../components/dashboard/SolarSummaryCard";
import WaterSummaryCard from "../components/dashboard/WaterSummaryCard";
import WeatherSummaryCard from "../components/dashboard/WeatherSummaryCard";
import SoilSummaryCard from "../components/dashboard/SoilSummaryCard";
import { getDashboard } from "../services/dashboardApi";
import { getFarms } from "../services/farmApi";
import { getSoilMoisture } from "../services/soilApi";
import { formatDateTime } from "../utils/format";
import { isUnreadCritical } from "../utils/dashboard";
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

// Ce qui demande l'attention de l'agriculteur, en une ligne de pastilles (rien d'inventé : tout vient des sections).
function attentionItems(dashboard, soil) {
  const items = [];
  const water = dashboard.waterSummary?.data;
  if (water?.belowCriticalLevel === true) items.push({ tone: "danger", text: "Tank below the critical level", to: "/water" });
  const dry = (soil.parcels ?? []).filter((parcel) => parcel.status === "DRY").length;
  if (dry > 0) items.push({ tone: "warning", text: `${dry} parcel${dry > 1 ? "s" : ""} need${dry > 1 ? "" : "s"} water`, to: "/soil" });
  const critical = (dashboard.recentAlerts?.data ?? []).filter(isUnreadCritical).length;
  if (critical > 0) items.push({ tone: "danger", text: `${critical} critical alert${critical > 1 ? "s" : ""} to review`, to: "/alerts" });
  const running = dashboard.irrigationSummary?.data?.runningCount;
  if (running > 0) items.push({ tone: "info", text: `${running} irrigation${running > 1 ? "s" : ""} running`, to: "/irrigation" });
  return items;
}

function Dashboard() {
  const [farms, setFarms] = useState({ loaded: false, failed: false, list: [] });
  const [selectedFarmId, setSelectedFarmId] = useState(null);
  const [refreshKey, setRefreshKey] = useState(0);
  const [result, setResult] = useState(EMPTY_RESULT);
  const [soil, setSoil] = useState({ key: null, parcels: [], error: false });

  // Liste des fermes : pour le sélecteur, et pour confirmer qu'un 404 veut bien dire « aucune ferme ».
  useEffect(() => {
    let ignore = false;
    getFarms()
      .then((list) => {
        if (!ignore) setFarms({ loaded: true, failed: false, list });
      })
      .catch(() => {
        // Pas de sélecteur en cas d'échec : le tableau de bord reste utilisable.
        if (!ignore) setFarms({ loaded: true, failed: true, list: [] });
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

  const summaryFarmId = result.farmKey === farmKey ? result.dashboard?.farmSummary?.id : null;
  const soilKey = summaryFarmId ? `${summaryFarmId}|${refreshKey}` : null;

  // Humidité du sol de la ferme affichée, chargée à part (une panne ici ne bloque pas le reste).
  useEffect(() => {
    if (!soilKey) return undefined;
    let ignore = false;
    getSoilMoisture(summaryFarmId)
      .then((parcels) => { if (!ignore) setSoil({ key: soilKey, parcels, error: false }); })
      .catch(() => { if (!ignore) setSoil({ key: soilKey, parcels: [], error: true }); });
    return () => {
      ignore = true;
    };
  }, [summaryFarmId, soilKey]);

  const soilView = soil.key === soilKey
    ? { loaded: true, parcels: soil.parcels, error: soil.error }
    : { loaded: false, parcels: [], error: false };

  const loading = result.key !== requestKey;
  const dashboard = result.farmKey === farmKey ? result.dashboard : null;
  const farmId = dashboard?.farmSummary?.id ?? selectedFarmId;
  const incomplete = dashboard
    ? Object.values(dashboard.dataAvailability ?? {}).filter((status) => status !== "AVAILABLE").length
    : 0;

  // Un 404 ne veut dire « aucune ferme » que si la liste des fermes est vraiment vide ;
  // sinon c'est le service qui est introuvable (gateway pas prêt, route absente...).
  const noFarmConfirmed = result.noFarm && farms.loaded && !farms.failed && farms.list.length === 0;
  const notFoundUnexplained = result.noFarm && farms.loaded && !noFarmConfirmed;

  return (
    <main className="page-content dashboard-page">
      <section className="dashboard-hero" aria-label="Farm overview">
        <div className="dashboard-hero-text">
          <p className="page-eyebrow">Dashboard</p>
          <h1>{dashboard?.farmSummary?.name ?? "My farm"}</h1>
          {dashboard?.farmSummary && (
            <p className="dashboard-hero-meta">
              <span className="dashboard-hero-place"><PinIcon /> {dashboard.farmSummary.location || "—"}</span>
              {dashboard.farmSummary.areaHectares != null && <span>{dashboard.farmSummary.areaHectares} ha</span>}
              {Array.isArray(dashboard.farmSummary.parcels?.data) && (
                <span>
                  {dashboard.farmSummary.parcels.data.length} parcel{dashboard.farmSummary.parcels.data.length === 1 ? "" : "s"}
                </span>
              )}
              <Link to={`/farms/${dashboard.farmSummary.id}`}>Manage parcels →</Link>
            </p>
          )}
          {dashboard?.generatedAt && (
            <p className="field-hint">
              Updated {formatDateTime(dashboard.generatedAt, { withSeconds: true })} · refreshes every minute
            </p>
          )}
        </div>
        <div className="dashboard-actions">
          {farms.list.length > 1 && (
            <label className="dashboard-farm">
              Farm
              <select value={farmId ?? ""} onChange={(event) => setSelectedFarmId(Number(event.target.value))}>
                {farms.list.map((farm) => (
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
        {dashboard && (
          <ul className="dashboard-attention" aria-label="Needs your attention">
            {attentionItems(dashboard, soilView).length === 0 ? (
              <li className="chip-ok">Everything looks good</li>
            ) : (
              attentionItems(dashboard, soilView).map((item) => (
                <li key={item.text} className={`chip-${item.tone}`}>
                  <Link to={item.to}>{item.text}</Link>
                </li>
              ))
            )}
          </ul>
        )}
      </section>

      {result.error && (
        <p className="page-error" role="alert">
          {result.error}
        </p>
      )}

      {loading && !dashboard && !result.noFarm && <p className="page-status">Loading...</p>}

      {noFarmConfirmed && (
        <section className="empty-state">
          <h2>No farm yet</h2>
          <p>Your dashboard will appear once a farm is linked to your account.</p>
        </section>
      )}

      {notFoundUnexplained && (
        <p className="page-error" role="alert">
          The dashboard is not available right now. Please try again in a moment.
        </p>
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
            <WaterSummaryCard section={dashboard.waterSummary} />
            <SolarSummaryCard section={dashboard.solarSummary} />
            <WeatherSummaryCard section={dashboard.weatherSummary} />
            <SoilSummaryCard soil={soilView} />
            <IrrigationSummaryCard section={dashboard.irrigationSummary} />
            <AlertsCard section={dashboard.recentAlerts} />
          </div>
        </>
      )}
    </main>
  );
}

export default Dashboard;