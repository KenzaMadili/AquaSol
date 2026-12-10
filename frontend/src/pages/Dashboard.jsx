import { useEffect, useState } from "react";
import { Link } from "react-router";
import AlertsCard from "../components/dashboard/AlertsCard";
import FarmScene from "../components/dashboard/FarmScene";
import { DropIcon, PinIcon, RefreshIcon, SproutIcon, SunIcon } from "../components/dashboard/icons";
import IrrigationSummaryCard from "../components/dashboard/IrrigationSummaryCard";
import SolarSummaryCard from "../components/dashboard/SolarSummaryCard";
import WaterSummaryCard from "../components/dashboard/WaterSummaryCard";
import WeatherSummaryCard from "../components/dashboard/WeatherSummaryCard";
import SoilSummaryCard from "../components/dashboard/SoilSummaryCard";
import { getDashboard } from "../services/dashboardApi";
import { getFarms } from "../services/farmApi";
import { getSoilMoisture } from "../services/soilApi";
import AnimatedNumber from "../components/ui/AnimatedNumber";
import ProgressBar from "../components/ui/ProgressBar";
import { Skeleton, SkeletonBlock } from "../components/ui/Skeleton";
import { formatTime } from "../utils/format";
import { formatMeasure } from "../utils/measure";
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

  // Valeurs déjà chargées, reprises par l'en-tête et le modèle 3D (aucune nouvelle requête).
  const water = dashboard?.waterSummary?.data;
  const solar = dashboard?.solarSummary?.data;
  const tankLevel = Number(water?.levelPercent);
  const solarPower = Number(solar?.currentPower);
  const soilKnown = soilView.loaded && !soilView.error && soilView.parcels.length > 0;
  const soilPending = !soilView.loaded && Boolean(dashboard?.farmSummary?.id);
  const dryParcels = soilView.parcels.filter((parcel) => parcel.status === "DRY").length;
  const showTank = Boolean(water) && Number.isFinite(tankLevel);
  const showSolar = Boolean(solar) && Number.isFinite(solarPower);

  return (
    <main className="page-content dashboard-page">
      <section className="dashboard-hero" aria-label="Farm overview">
        <div className="dashboard-hero-text">
          <div>
            {dashboard?.generatedAt && (
              <p className="dashboard-updated">
                <span className="ui-live-dot ui-live-dot--lime" aria-hidden="true" />
                Updated {formatTime(dashboard.generatedAt)}
              </p>
            )}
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
          </div>

          {dashboard && (showTank || showSolar || soilKnown || soilPending) && (
            <dl className="dashboard-kpis">
              {showTank && (
                <div className="dashboard-kpi">
                  <dt><DropIcon /> Water tank</dt>
                  <dd>
                    <span className="dashboard-kpi-value"><AnimatedNumber value={tankLevel} format={(value) => formatMeasure(value)} /></span>
                    <span className="dashboard-kpi-unit">%</span>
                    <ProgressBar value={tankLevel} tone={water.belowCriticalLevel === true ? "danger" : "glass"} size="sm" className="dashboard-kpi-bar" />
                  </dd>
                </div>
              )}
              {showSolar && (
                <div className="dashboard-kpi">
                  <dt><SunIcon /> Solar now</dt>
                  <dd>
                    <span className="dashboard-kpi-value"><AnimatedNumber value={solarPower} format={(value) => formatMeasure(value)} /></span>
                    <span className="dashboard-kpi-unit">{solar.powerUnit}</span>
                    <span className="dashboard-kpi-note">{solarPower > 0 ? "Producing" : "No sun right now"}</span>
                  </dd>
                </div>
              )}
              {soilPending && (
                <div className="dashboard-kpi" aria-busy="true">
                  <dt><SproutIcon /> Soil</dt>
                  <dd>
                    <Skeleton width={84} height={30} radius={10} className="dashboard-kpi-skeleton" />
                    <Skeleton width="70%" height={10} radius={6} className="dashboard-kpi-skeleton dashboard-kpi-note" />
                  </dd>
                </div>
              )}
              {soilKnown && (
                <div className="dashboard-kpi">
                  <dt><SproutIcon /> Soil</dt>
                  <dd>
                    <span className="dashboard-kpi-value">{dryParcels}</span>
                    <span className="dashboard-kpi-unit">
                      of {soilView.parcels.length} parcel{soilView.parcels.length > 1 ? "s" : ""}
                    </span>
                    <span className="dashboard-kpi-note">
                      {dryParcels === 0 ? "All moist enough" : dryParcels === 1 ? "needs water" : "need water"}
                    </span>
                  </dd>
                </div>
              )}
            </dl>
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
            className={`dashboard-button ${loading ? "is-loading" : ""}`}
            onClick={() => setRefreshKey((key) => key + 1)}
            disabled={loading}
          >
            <RefreshIcon /> {loading ? "Refreshing..." : "Refresh"}
          </button>
        </div>

        <div className="dashboard-scene">
          {dashboard && <FarmScene dashboard={dashboard} soil={soilView} />}
        </div>
      </section>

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

      {result.error && (
        <p className="page-error" role="alert">
          {result.error}
        </p>
      )}

      {loading && !dashboard && !result.noFarm && (
        <SkeletonBlock label="Loading..." className="dashboard-skeleton">
          {Array.from({ length: 6 }, (_, index) => (
            <Skeleton key={index} className="dashboard-skeleton-card" height={index < 3 ? 280 : 220} radius={24} />
          ))}
        </SkeletonBlock>
      )}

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
              {incomplete === 1 ? "1 section is" : `${incomplete} sections are`} incomplete or unavailable.
            </p>
          )}
          {/* Ordre de lecture = ordre visuel de la grille (météo, eau, alertes, sol, solaire, irrigation). */}
          <div className="dashboard-grid">
            <WeatherSummaryCard section={dashboard.weatherSummary} />
            <WaterSummaryCard section={dashboard.waterSummary} />
            <AlertsCard section={dashboard.recentAlerts} />
            <SoilSummaryCard soil={soilView} />
            <SolarSummaryCard section={dashboard.solarSummary} />
            <IrrigationSummaryCard section={dashboard.irrigationSummary} />
          </div>
        </>
      )}
    </main>
  );
}

export default Dashboard;