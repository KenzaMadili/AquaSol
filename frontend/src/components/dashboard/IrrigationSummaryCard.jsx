import DashboardCard from "../DashboardCard";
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

function IrrigationSummaryCard({ section }) {
  return (
    <DashboardCard title="Irrigation" icon={<SprinklerIcon />} tone="irrigation" section={section} link={{ to: "/irrigation", label: "Open irrigation" }}>
      {(data) => (
        <>
          <dl className="dashboard-stats">
            <div>
              <dt>Running</dt>
              <dd className="dashboard-big">{count(data.runningCount)}</dd>
            </div>
            <div>
              <dt>Scheduled</dt>
              <dd className="dashboard-big">{count(data.scheduledCount)}</dd>
            </div>
          </dl>
          {!data.recentOperations || data.recentOperations.length === 0 ? (
            <p className="dashboard-empty">No recent irrigation.</p>
          ) : (
            <ul className="dashboard-list" aria-label="Recent irrigation operations">
              {data.recentOperations.map((operation, index) => (
                <li key={operation.irrigationId ?? index}>
                  <span>Parcel #{operation.parcelId ?? "—"}</span>
                  <span className="dashboard-tag">{operation.status || "—"}</span>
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