import DashboardCard from "../DashboardCard";
import { BellIcon } from "./icons";
import { formatDateTime } from "../../utils/format";
import { isUnreadCritical } from "../../utils/dashboard";

// Critiques non lues en premier, puis les plus récentes ; on en montre 3 pour garder la carte lisible ; la page Alerts a la liste complète.
const VISIBLE_ALERTS = 3;

// Aucune alerte est un état normal (liste vide), pas une erreur. Les alertes CRITICAL sont mises en avant.
function AlertsCard({ section }) {
  return (
    <DashboardCard title="Recent alerts" icon={<BellIcon />} tone="alerts" section={section} link={{ to: "/alerts", label: "See all alerts" }}>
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
            <ul className="dashboard-list" aria-label="Recent alerts">
              {[...alerts].sort((a, b) => Number(isUnreadCritical(b)) - Number(isUnreadCritical(a))).slice(0, VISIBLE_ALERTS).map((alert, index) => (
                <li key={alert.id ?? index} className={isUnreadCritical(alert) ? "is-critical" : ""}>
                  <span className="dashboard-tag">{alert.severity || "—"}</span>
                  <span>{alert.message || alert.alertType || "—"}</span>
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