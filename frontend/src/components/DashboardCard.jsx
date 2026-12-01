import { Link } from "react-router";
import { formatDateTime } from "../utils/format";
import { reasonMessages, STATUS_LABELS } from "../utils/dashboard";

// Carte générique du tableau de bord.
// - section : { status, reason, asOf, data } tel que renvoyé par le backend (data absent si NO_DATA/UNAVAILABLE) ;
// - children : une FONCTION qui reçoit section.data, appelée seulement si data existe
//   (on ne lit jamais data.x quand le backend ne l'a pas envoyé) ;
// - link : accès rapide vers le module, { to, label }.
function DashboardCard({ title, section, link, children }) {
  const status = section?.status ?? "UNAVAILABLE";
  const hasData = section?.data !== undefined && section?.data !== null;
  const messages = reasonMessages(section?.reason);

  return (
    <article className={`dashboard-card status-${status.toLowerCase()}`} aria-label={title}>
      <header className="dashboard-card-header">
        <h2>{title}</h2>
        <span className="dashboard-status">{STATUS_LABELS[status] ?? status}</span>
      </header>

      {hasData ? (
        children(section.data)
      ) : (
        <p className="dashboard-empty">
          {status === "NO_DATA" ? "No data yet." : "This information is unavailable right now."}
        </p>
      )}

      {messages.length > 0 && <p className="field-hint dashboard-reason">{messages.join(" ")}</p>}
      {section?.asOf && <p className="field-hint">As of {formatDateTime(section.asOf)}</p>}
      {link && (
        <Link className="dashboard-link" to={link.to}>
          {link.label} →
        </Link>
      )}
    </article>
  );
}

export default DashboardCard;