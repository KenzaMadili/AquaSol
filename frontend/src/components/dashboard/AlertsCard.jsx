import DashboardCard from "../DashboardCard";
import { formatDateTime } from "../../utils/format";

// Aucune alerte est un état normal (liste vide), pas une erreur. Les alertes CRITICAL sont mises en avant.
function AlertsCard({ section }) {
  return (
    <DashboardCard title="Recent alerts" section={section} link={{ to: "/alerts", label: "See all alerts" }}>
      {(alerts) => {
        const criticalCount = alerts.filter((alert) => alert.severity === "CRITICAL").length;
        if (alerts.length === 0) return <p className="dashboard-empty">No recent alerts.</p>;
        return (
          <>
            {criticalCount > 0 && (
              <p className="dashboard-critical">
                {criticalCount} critical alert{criticalCount > 1 ? "s" : ""}
              </p>
            )}
            <ul className="dashboard-list" aria-label="Recent alerts">
              {alerts.map((alert, index) => (
                <li key={alert.id ?? index} className={alert.severity === "CRITICAL" ? "is-critical" : ""}>
                  <span className="dashboard-tag">{alert.severity || "—"}</span>
                  <span>{alert.message || alert.alertType || "—"}</span>
                  <span className="field-hint">{formatDateTime(alert.createdAt)}</span>
                </li>
              ))}
            </ul>
          </>
        );
      }}
    </DashboardCard>
  );
}

export default AlertsCard;