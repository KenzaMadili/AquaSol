import { Link } from "react-router";
import { formatDateTime, formatTime } from "../utils/format";
import { reasonMessages, STATUS_LABELS } from "../utils/dashboard";
import { ArrowIcon, ClockIcon } from "./dashboard/icons";

// Carte générique du tableau de bord.
// - section : { status, reason, asOf, data } tel que renvoyé par le backend (data absent si NO_DATA/UNAVAILABLE) ;
// - children : une FONCTION qui reçoit section.data, appelée seulement si data existe ;
// - link : accès rapide { to, label } ; icon / tone : icône et couleur du module.
// Une section à jour n'affiche qu'un point vert : le texte n'apparaît que si quelque chose ne va pas.
function DashboardCard({ title, section, link, icon, tone = "default", children }) {
  const status = section?.status ?? "UNAVAILABLE";
  const hasData = section?.data !== undefined && section?.data !== null;
  const messages = reasonMessages(section?.reason);
  const label = STATUS_LABELS[status] ?? status;

  return (
    <article className={`dashboard-card tone-${tone} status-${status.toLowerCase()}`} aria-label={title}>
      <header className="dashboard-card-header">
        <div className="dashboard-card-title">
          {icon && <span className="dashboard-icon">{icon}</span>}
          <h2>{title}</h2>
        </div>
        {status === "AVAILABLE" ? (
          <span className="dashboard-live" role="img" aria-label={label} title={label} />
        ) : (
          <span className="dashboard-status">{label}</span>
        )}
      </header>

      <div className="dashboard-card-body">
        {hasData ? (
          children(section.data)
        ) : (
          <p className="dashboard-empty">
            {status === "NO_DATA" ? "No data yet." : "This information is unavailable right now."}
          </p>
        )}
        {messages.length > 0 && <p className="dashboard-reason">{messages.join(" ")}</p>}
      </div>

      <footer className="dashboard-card-footer">
        {section?.asOf ? (
          <span className="dashboard-asof" title={`As of ${formatDateTime(section.asOf)}`}>
            <ClockIcon /> {formatTime(section.asOf)}
          </span>
        ) : <span />}
        {link && (
          <Link className="dashboard-link" to={link.to}>
            {link.label} <ArrowIcon />
          </Link>
        )}
      </footer>
    </article>
  );
}

export default DashboardCard;
