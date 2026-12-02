import { Link } from "react-router";
import { formatDateTime } from "../utils/format";
import { reasonMessages, STATUS_LABELS } from "../utils/dashboard";

// Carte générique du tableau de bord.
// - section : { status, reason, asOf, data } tel que renvoyé par le backend (data absent si NO_DATA/UNAVAILABLE) ;
// - children : une FONCTION qui reçoit section.data, appelée seulement si data existe
//   (on ne lit jamais data.x quand le backend ne l'a pas envoyé) ;
// - link : accès rapide vers le module, { to, label } ;
// - icon / tone : icône et couleur du module (water, solar, weather, soil, irrigation, alerts).
function DashboardCard({ title, section, link, icon, tone = "default", children }) {
  const status = section?.status ?? "UNAVAILABLE";
  const hasData = section?.data !== undefined && section?.data !== null;
  const messages = reasonMessages(section?.reason);

  return (
    <article className={`dashboard-card tone-${tone} status-${status.toLowerCase()}`} aria-label={title}>
      <header className="dashboard-card-header">
        <div className="dashboard-card-title">
          {icon && <span className="dashboard-icon">{icon}</span>}
          <h2>{title}</h2>
        </div>
        <span className="dashboard-status">{STATUS_LABELS[status] ?? status}</span>
      </header>

      <div className="dashboard-card-body">
        {hasData ? (
          children(section.data)
        ) : (
          <p className="dashboard-empty">
            {status === "NO_DATA" ? "No data yet." : "This information is unavailable right now."}
          </p>
        )}
        {messages.length > 0 && <p className="field-hint dashboard-reason">{messages.join(" ")}</p>}
      </div>

      <footer className="dashboard-card-footer">
        {section?.asOf ? <span className="dashboard-asof">As of {formatDateTime(section.asOf)}</span> : <span />}
        {link && (
          <Link className="dashboard-link" to={link.to}>
            {link.label} →
          </Link>
        )}
      </footer>
    </article>
  );
}

export default DashboardCard;
