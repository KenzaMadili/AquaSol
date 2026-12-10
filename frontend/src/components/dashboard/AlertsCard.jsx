import DashboardCard from "../DashboardCard";
import { BellIcon } from "./icons";
import { formatDateTime } from "../../utils/format";
import { isUnreadCritical } from "../../utils/dashboard";

// Critiques non lues en premier, puis les plus récentes ; on en montre 3 pour garder la carte lisible ; la page Alerts a la liste complète.
const VISIBLE_ALERTS = 3;

// Aucune alerte est un état normal (liste vide), pas une erreur. Les alertes CRITICAL sont mises en avant.
// Chaque ligne a la couleur de sa gravité (rouge critique, ambre avertissement, bleu-vert information), et le mot reste écrit.
function AlertsCard({ section }) {
  return (
    <DashboardCard title="Recent alerts" icon={<BellIcon />} tone="alerts" section={section} link={{ to: "/alerts", label: "All alerts" }}>
      {(alerts) => {
        const criticalCount = alerts.filter(isUnreadCritical).length;
        if (alerts.length === 0) return <p className="dashboard-empty">No recent alerts.</p>;
        return (
          <>
            {criticalCount > 0 && (
              <p className="dashboard-critical">
                {criticalCount} critical alert{criticalCount > 1 ? "s" : ""}
              </p>
            )}
            <ul className="dashboard-list dashboard-alerts" aria-label="Recent alerts">
              {[...alerts].sort((a, b) => Number(isUnreadCritical(b)) - Number(isUnreadCritical(a))).slice(0, VISIBLE_ALERTS).map((alert, index) => (
                <li
                  key={alert.id ?? index}
                  className={`severity-${(alert.severity || "info").toLowerCase()} ${isUnreadCritical(alert) ? "is-critical" : ""}`}
                >
                  <span className="dashboard-alert-dot" aria-hidden="true" />
                  <span className="dashboard-tag">{alert.severity || "—"}</span>
                  <span className="dashboard-alert-message">{alert.message || alert.alertType || "—"}</span>
                  <span className="field-hint">{formatDateTime(alert.createdAt)}</span>
                </li>
              ))}
            </ul>
            {alerts.length > VISIBLE_ALERTS && (
              <p className="field-hint">+{alerts.length - VISIBLE_ALERTS} more</p>
            )}
          </>
        );
      }}
    </DashboardCard>
  );
}

export default AlertsCard;
