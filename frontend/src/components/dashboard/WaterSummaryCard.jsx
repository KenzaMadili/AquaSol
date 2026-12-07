import DashboardCard from "../DashboardCard";
import AnimatedNumber from "../ui/AnimatedNumber";
import Gauge from "../ui/Gauge";
import StatPill from "../ui/StatPill";
import { DropIcon } from "./icons";
import { formatMeasure } from "../../utils/measure";

// Unités du contrat water-service : litres et litres par heure.
function WaterSummaryCard({ section }) {
  return (
    <DashboardCard title="Water" icon={<DropIcon />} tone="water" section={section} link={{ to: "/water", label: "Water" }}>
      {(data) => {
        const critical = data.belowCriticalLevel === true;
        const level = Number(data.levelPercent);
        const hasCriticalLevel = data.criticalLevelPercent !== null && data.criticalLevelPercent !== undefined;
        const figure = (
          <div className="dashboard-big-row">
            <p className={`dashboard-big ${critical ? "is-critical" : ""}`}>
              <AnimatedNumber value={data.levelPercent} format={(value) => formatMeasure(value, "%")} />
            </p>
            <span className="dashboard-unit">of {formatMeasure(data.capacityLiters, "L")}</span>
          </div>
        );
        return (
          <>
            {critical && (
              <p className="dashboard-critical" role="alert">
                Critical water level
              </p>
            )}
            {Number.isFinite(level) ? (
              <Gauge value={level} label="Tank filling" threshold={data.criticalLevelPercent} tone={critical ? "danger" : "water"} className="dashboard-gauge">
                {figure}
              </Gauge>
            ) : (
              figure
            )}
            <dl className="dashboard-stats">
              <StatPill label="In the tank" value={formatMeasure(data.levelLiters, "L")} />
              <StatPill label="Available" value={formatMeasure(data.availableLiters, "L")} />
              <StatPill label="Use" value={formatMeasure(data.consumptionLitersPerHour, "L/h")} />
              {hasCriticalLevel && <StatPill label="Critical below" value={formatMeasure(data.criticalLevelPercent, "%")} className="is-limit" />}
            </dl>
          </>
        );
      }}
    </DashboardCard>
  );
}

export default WaterSummaryCard;
