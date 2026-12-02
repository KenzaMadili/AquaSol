import DashboardCard from "../DashboardCard";
import { SunIcon } from "./icons";
import { formatMeasure } from "../../utils/measure";

// Totaux de la ferme : le backend les laisse à null si une installation manque (jamais d'addition partielle).
function SolarSummaryCard({ section }) {
  return (
    <DashboardCard title="Solar" icon={<SunIcon />} tone="solar" section={section} link={{ to: "/solar", label: "Open solar energy" }}>
      {(data) => (
        <>
          <p className="dashboard-big">{formatMeasure(data.currentPower, data.powerUnit)}</p>
          <p className="field-hint">Current power</p>
          <dl className="dashboard-stats">
            <div>
              <dt>Energy (last interval)</dt>
              <dd>{formatMeasure(data.lastIntervalEnergy, data.energyUnit)}</dd>
            </div>
            <div>
              <dt>Installations</dt>
              <dd>{data.installationCount}</dd>
            </div>
          </dl>
        </>
      )}
    </DashboardCard>
  );
}

export default SolarSummaryCard;