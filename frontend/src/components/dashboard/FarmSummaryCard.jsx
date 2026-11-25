import DashboardCard from "../DashboardCard";
import { formatArea } from "../../utils/format";

// La ferme est toujours présente ; ses parcelles ont leur propre statut (une panne n'efface pas la ferme).
function FarmSummaryCard({ farm }) {
  const parcels = farm.parcels;
  const section = { status: parcels?.status ?? "UNAVAILABLE", reason: parcels?.reason, data: farm };
  const parcelCount = Array.isArray(parcels?.data) ? parcels.data.length : null;

  return (
    <DashboardCard title="My farm" section={section} link={{ to: `/farms/${farm.id}`, label: "Manage parcels" }}>
      {(data) => (
        <>
          <p className="dashboard-big">{data.name}</p>
          <dl className="dashboard-stats">
            <div>
              <dt>Location</dt>
              <dd>{data.location || "—"}</dd>
            </div>
            <div>
              <dt>Area</dt>
              <dd>{data.areaHectares === null || data.areaHectares === undefined ? "—" : formatArea(data.areaHectares)}</dd>
            </div>
            <div>
              <dt>Parcels</dt>
              <dd>{parcelCount === null ? "—" : parcelCount}</dd>
            </div>
          </dl>
        </>
      )}
    </DashboardCard>
  );
}

export default FarmSummaryCard;