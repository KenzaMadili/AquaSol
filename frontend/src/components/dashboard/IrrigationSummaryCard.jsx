import DashboardCard from "../DashboardCard";
import { Badge } from "../ui/Badge";
import ToggleIndicator from "../ui/ToggleIndicator";
import { SprinklerIcon } from "./icons";

// Les dates d'irrigation sont des LocalDateTime SANS fuseau (contrat AQUA-39) :
// on les affiche telles quelles au lieu de les convertir, pour ne pas inventer un décalage.
function formatLocalDateTime(value) {
  if (!value) return "—";
  return value.replace("T", " ").slice(0, 16);
}

function count(value) {
  return value === null || value === undefined ? "—" : value;
}

// Couleur de la pastille d'après le statut renvoyé (le texte du statut reste affiché tel quel).
function statusTone(status) {
  if (status === "RUNNING") return "info";
  if (status === "SCHEDULED" || status === "PENDING") return "scheduled";
  if (status === "COMPLETED") return "success";
  if (status === "FAILED" || status === "ERROR") return "danger";
  return "neutral";
}

function IrrigationSummaryCard({ section }) {
  return (
    <DashboardCard title="Irrigation" icon={<SprinklerIcon />} tone="irrigation" section={section} link={{ to: "/irrigation", label: "Irrigation" }}>
      {(data) => (
        <>
          <dl className="dashboard-counts">
            <div className="dashboard-count is-running">
              <dt>Running</dt>
              <dd className="dashboard-big">{count(data.runningCount)}</dd>
            </div>
            <div className="dashboard-count">
              <dt>Scheduled</dt>
              <dd className="dashboard-big">{count(data.scheduledCount)}</dd>
            </div>
          </dl>
          {!data.recentOperations || data.recentOperations.length === 0 ? (
            <p className="dashboard-empty">No recent irrigation.</p>
          ) : (
            <ul className="dashboard-list dashboard-operations" aria-label="Recent irrigation operations">
              {data.recentOperations.map((operation, index) => (
                <li key={operation.irrigationId ?? index}>
                  <ToggleIndicator on={operation.status === "RUNNING"} pending={operation.status === "SCHEDULED"} />
                  <span className="dashboard-operation-parcel">Parcel #{operation.parcelId ?? "—"}</span>
                  <Badge tone={statusTone(operation.status)} live={operation.status === "RUNNING"} className="dashboard-tag">
                    {operation.status || "—"}
                  </Badge>
                  <span className="field-hint">
                    {formatLocalDateTime(operation.startedAt ?? operation.scheduledAt)}
                  </span>
                </li>
              ))}
            </ul>
          )}
        </>
      )}
    </DashboardCard>
  );
}

export default IrrigationSummaryCard;
