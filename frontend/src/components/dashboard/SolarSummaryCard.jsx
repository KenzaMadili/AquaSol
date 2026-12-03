import DashboardCard from "../DashboardCard";
import { SunIcon } from "./icons";
import { formatMeasure } from "../../utils/measure";

// Totaux de la ferme : le backend les laisse à null si une installation manque (jamais d'addition partielle).
function SolarSummaryCard({ section }) {
  return (
    <DashboardCard title="Solar" icon={<SunIcon />} tone="solar" section={section} link={{ to: "/solar", label: "Solar" }}>
      {(data) => (
        <>
          <p className="dashboard-big">{formatMeasure(data.currentPower, data.powerUnit)}</p>
          <dl className="dashboard-stats">
            <div>
              <dt>Last interval</dt>
              <dd>{formatMeasure(data.lastIntervalEnergy, data.energyUnit)}</dd>
            </div>
            <div>
              <dt>Panels</dt>
              <dd>{data.installationCount}</dd>
            </div>
          </dl>
        </>
      )}
    </DashboardCard>
  );
}

export default SolarSummaryCard;