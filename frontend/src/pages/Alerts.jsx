import { useCallback, useEffect, useState } from "react";
import { CircleAlert, Info, TriangleAlert } from "lucide-react";
import { getAlerts, updateAlertStatus } from "../services/alertsApi";
import { formatDateTime } from "../utils/format";
import { SkeletonCards } from "../components/ui/Skeleton";
import "./Alerts.css";

// Icône d'après la gravité (décorative : le mot de gravité reste écrit dans la ligne).
function SeverityIcon({ severity }) {
  if (severity === "CRITICAL" || severity === "HIGH") return <TriangleAlert size={18} strokeWidth={2} aria-hidden="true" />;
  if (severity === "WARNING" || severity === "MEDIUM") return <CircleAlert size={18} strokeWidth={2} aria-hidden="true" />;
  return <Info size={18} strokeWidth={2} aria-hidden="true" />;
}

const filters = [
  { id: "unread", label: "Unread", keep: (alert) => alert.status === "NEW" },
  { id: "critical", label: "Critical", keep: (alert) => alert.severity === "CRITICAL" },
  { id: "all", label: "All", keep: () => true },
];

function Alerts() {
  const [result, setResult] = useState({ items: [], loading: true, error: "", updating: null });
  const [filter, setFilter] = useState("unread");

  // Charge les alertes ; "isCurrent" ignore une réponse arrivée trop tard.
  const load = useCallback((isCurrent = () => true) => {
    getAlerts()
      .then((page) => {
        if (isCurrent()) setResult((state) => ({ ...state, items: page.items ?? [], loading: false }));
      })
      .catch((error) => {
        if (isCurrent()) setResult((state) => ({ ...state, loading: false, error: error.message }));
      });
  }, []);

  useEffect(() => {
    let ignore = false;
    load(() => !ignore);
    return () => {
      ignore = true;
    };
  }, [load]);

  function refresh() {
    setResult((state) => ({ ...state, loading: true, error: "" }));
    load();
  }

  // Marque une liste d'alertes comme lues et remplace chacune par la version renvoyée.
  async function markRead(alerts, updating) {
    setResult((state) => ({ ...state, updating, error: "" }));
    try {
      const updated = await Promise.all(alerts.map((alert) => updateAlertStatus(alert.id, "READ")));
      const byId = new Map(updated.map((alert) => [alert.id, alert]));
      setResult((state) => ({ ...state, items: state.items.map((item) => byId.get(item.id) ?? item), updating: null }));
    } catch (error) {
      setResult((state) => ({ ...state, updating: null, error: error.message }));
    }
  }

  const unread = result.items.filter((alert) => alert.status === "NEW");
  const unreadCritical = unread.filter((alert) => alert.severity === "CRITICAL").length;
  const visible = result.items.filter(filters.find((item) => item.id === filter).keep);
  // Le numéro d'exploitation n'est utile que si les alertes viennent de plusieurs exploitations.
  const severalFarms = new Set(result.items.map((alert) => alert.farmId)).size > 1;

  return (
    <main className="page-content alerts-page">
      <section className="page-hero" aria-label="Alerts overview">
        <div>
          <h1>Alerts</h1>
          <p className="page-hero-chips alerts-hero-chips">
            <span>{unread.length} unread</span>
            {unreadCritical > 0 && <span className="is-critical">{unreadCritical} critical</span>}
          </p>
        </div>
        <div className="alerts-hero-actions">
          {unread.length > 0 && (
            <button type="button" className="page-hero-button" onClick={() => markRead(unread, "all")} disabled={result.updating !== null}>
              {result.updating === "all" ? "Saving…" : "Mark all read"}
            </button>
          )}
          <button type="button" className="ui-button ui-button--glass alerts-refresh" onClick={refresh} disabled={result.loading}>Refresh</button>
        </div>
      </section>

      {result.error && <p className="page-error" role="alert">{result.error}</p>}

      <div className="alerts-filters ui-segmented" role="group" aria-label="Filter alerts">
        {filters.map((item) => (
          <button key={item.id} type="button" aria-pressed={filter === item.id} onClick={() => setFilter(item.id)}>{item.label}</button>
        ))}
      </div>

      {result.loading && <SkeletonCards label="Loading alerts…" variant="rows" count={3} />}
      {!result.loading && !result.error && visible.length === 0 && (
        <p className="alerts-empty">{filter === "unread" ? "All caught up." : "No alerts."}</p>
      )}

      <ul className="alerts-list" aria-label="Alerts">
        {visible.map((alert) => (
          <li key={alert.id} className={`alert-row severity-${alert.severity?.toLowerCase()} ${alert.status === "NEW" ? "is-new" : "is-read"}`}>
            <span className="alert-icon" aria-hidden="true"><SeverityIcon severity={alert.severity} /></span>
            <div className="alert-text">
              <p>{alert.message}</p>
              <small>
                <span className="alert-severity">{alert.severity}</span>
                {formatDateTime(alert.createdAt)}
                {severalFarms && ` · Farm #${alert.farmId}`}
              </small>
            </div>
            {alert.status === "NEW" && (
              <button type="button" className="alert-read" aria-label="Mark as read" title="Mark as read"
                onClick={() => markRead([alert], alert.id)} disabled={result.updating !== null}>
                <svg viewBox="0 0 24 24" width="18" height="18" aria-hidden="true"><path d="M5 12.5l4.5 4.5L19 7.5" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" /></svg>
              </button>
            )}
          </li>
        ))}
      </ul>
    </main>
  );
}

export default Alerts;
