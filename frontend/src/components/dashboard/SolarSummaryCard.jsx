import DashboardCard from "../DashboardCard";
import AnimatedNumber from "../ui/AnimatedNumber";
import StatPill from "../ui/StatPill";
import PowerFlow from "./PowerFlow";
import { SunIcon } from "./icons";
import { formatMeasure } from "../../utils/measure";

// Totaux de la ferme : le backend les laisse à null si une installation manque (jamais d'addition partielle).
// Pas d'historique dans le résumé : le schéma de flux n'utilise que la puissance actuelle.
function SolarSummaryCard({ section }) {
  return (
    <DashboardCard title="Solar" icon={<SunIcon />} tone="solar" section={section} link={{ to: "/solar", label: "Solar" }}>
      {(data) => {
        const power = Number(data.currentPower);
        return (
          <div className="dashboard-solar">
            <div className="dashboard-solar-figures">
              <p className="dashboard-label">Power now</p>
              <p className="dashboard-big">
                <AnimatedNumber value={data.currentPower} format={(value) => formatMeasure(value, data.powerUnit)} />
              </p>
              <dl className="dashboard-stats dashboard-stats--inline">
                <StatPill layout="pill" label="Last interval" value={formatMeasure(data.lastIntervalEnergy, data.energyUnit)} />
                <StatPill layout="pill" label="Panels" value={data.installationCount} />
              </dl>
            </div>
            <PowerFlow producing={Number.isFinite(power) && power > 0} />
          </div>
        );
      }}
    </DashboardCard>
  );
}

export default SolarSummaryCard;
