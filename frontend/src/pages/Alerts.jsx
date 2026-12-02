import { useCallback, useEffect, useState } from "react";
import { getAlerts, updateAlertStatus } from "../services/alertsApi";
import { formatDateTime } from "../utils/format";
import "./Alerts.css";

const alertLabels = {
  WATER_LEVEL_LOW: "Low water level",
  WATER_LEVEL_CRITICAL: "Critical water level",
  SAFETY_RESERVE_REACHED: "Safety reserve reached",
  ABNORMAL_CONSUMPTION: "Unusual water consumption",
  WATER_SENSOR_STALE: "Water sensor not responding",
  IRRIGATION_FAILED_TO_START: "Irrigation failed to start",
  IRRIGATION_INTERRUPTED: "Irrigation interrupted",
  EXCESSIVE_IRRIGATION_CONSUMPTION: "Excessive irrigation consumption",
  IRRIGATION_COMPLETED: "Irrigation completed",
  INSUFFICIENT_WATER_FOR_IRRIGATION: "Insufficient water for irrigation",
  SOLAR_LOW_PRODUCTION: "Low solar production",
  SOLAR_NO_PRODUCTION: "No solar production",
  SOLAR_INSTALLATION_OFFLINE: "Solar installation offline",
  SOLAR_MISSING_DATA: "Solar production data missing",
  WEATHER_HEAT_WARNING: "Heat warning",
  WEATHER_FROST_WARNING: "Frost warning",
  WEATHER_HEAVY_RAIN_WARNING: "Heavy rain warning",
  WEATHER_STRONG_WIND_WARNING: "Strong wind warning",
  WEATHER_DROUGHT_WARNING: "Drought warning",
  HARVEST_APPROACHING: "Harvest approaching",
  CROP_READY_FOR_HARVEST: "Crop ready for harvest",
  EMPTY_PARCEL: "Parcel has no active crop",
  INSUFFICIENT_AVAILABLE_AREA: "Insufficient available area",
  SOIL_TOO_DRY: "Soil too dry",
};

function Alerts() {
  const [result, setResult] = useState({ items: [], loading: true, error: "", updating: null });

  // Charge les alertes et range le résultat ; "isCurrent" ignore une réponse arrivée trop tard.
  const load = useCallback((isCurrent = () => true) => {
    getAlerts()
      .then((page) => {
        if (isCurrent()) setResult((state) => ({ ...state, items: page.items ?? [], loading: false }));
      })
      .catch((error) => {
        if (isCurrent()) setResult((state) => ({ ...state, loading: false, error: error.message }));
      });
  }, []);

  // Premier chargement : l'état initial est déjà "loading", aucun setState synchrone ici.
  useEffect(() => {
    let ignore = false;
    load(() => !ignore);
    return () => {
      ignore = true;
    };
  }, [load]);

  // Bouton Refresh : un événement, on peut donc repasser en chargement avant l'appel.
  function refresh() {
    setResult((state) => ({ ...state, loading: true, error: "" }));
    load();
  }

  async function markRead(alert) {
    setResult((state) => ({ ...state, updating: alert.id, error: "" }));
    try {
      const updated = await updateAlertStatus(alert.id, "READ");
      setResult((state) => ({ ...state, items: state.items.map((item) => item.id === alert.id ? updated : item), updating: null }));
    } catch (error) {
      setResult((state) => ({ ...state, updating: null, error: error.message }));
    }
  }

  return (
    <main className="page-content alerts-page">
      <div className="alerts-heading">
        <div><p className="page-eyebrow">Notifications</p><h1>Alerts</h1></div>
        <button type="button" className="secondary-button" onClick={refresh} disabled={result.loading}>Refresh</button>
      </div>
      {result.error && <p className="page-error" role="alert">{result.error}</p>}
      {result.loading && <p className="page-status">Loading alerts…</p>}
      {!result.loading && !result.error && result.items.length === 0 && (
        <section className="empty-state"><h2>No alerts</h2><p>New alerts for your farms will appear here.</p></section>
      )}
      <section className="alerts-list" aria-label="Alerts">
        {result.items.map((alert) => (
          <article className={`alert-item ${alert.severity === "CRITICAL" ? "alert-critical" : ""}`} key={alert.id}>
            <div className="alert-item-top"><span className={`alert-severity alert-severity-${alert.severity?.toLowerCase()}`}>{alert.severity}</span><span className={`alert-status alert-status-${alert.status?.toLowerCase()}`}>{alert.status}</span></div>
            <p>{alert.message}</p>
            <small>{alertLabels[alert.alertType] ?? alert.alertType} · Farm #{alert.farmId} · {formatDateTime(alert.createdAt)}</small>
            {alert.status === "NEW" && <button type="button" className="secondary-button" onClick={() => markRead(alert)} disabled={result.updating === alert.id}>{result.updating === alert.id ? "Saving…" : "Mark as read"}</button>}
          </article>
        ))}
      </section>
    </main>
  );
}

export default Alerts;
