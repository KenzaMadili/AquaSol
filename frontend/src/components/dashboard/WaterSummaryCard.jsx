import DashboardCard from "../DashboardCard";
import { DropIcon } from "./icons";
import { formatMeasure } from "../../utils/measure";

// Unités du contrat water-service : litres et litres par heure.
function WaterSummaryCard({ section }) {
  return (
    <DashboardCard title="Water" icon={<DropIcon />} tone="water" section={section} link={{ to: "/water", label: "Water" }}>
      {(data) => {
        const critical = data.belowCriticalLevel === true;
        const level = Number(data.levelPercent);
        return (
          <>
            {critical && (
              <p className="dashboard-critical" role="alert">
                Critical water level
              </p>
            )}
            <div className="dashboard-big-row">
              <p className={`dashboard-big ${critical ? "is-critical" : ""}`}>{formatMeasure(data.levelPercent, "%")}</p>
              <span className="dashboard-unit">of {formatMeasure(data.capacityLiters, "L")}</span>
            </div>
            {Number.isFinite(level) && (
              <div
                className={`dashboard-gauge ${critical ? "is-critical" : ""}`}
                role="meter"
                aria-label="Tank filling"
                aria-valuemin={0}
                aria-valuemax={100}
                aria-valuenow={level}
              >
                <span style={{ width: `${Math.min(100, Math.max(0, level))}%` }} />
              </div>
            )}
            <dl className="dashboard-stats">
              <div>
                <dt>In the tank</dt>
                <dd>{formatMeasure(data.levelLiters, "L")}</dd>
              </div>
              <div>
                <dt>Available</dt>
                <dd>{formatMeasure(data.availableLiters, "L")}</dd>
              </div>
              <div>
                <dt>Use</dt>
                <dd>{formatMeasure(data.consumptionLitersPerHour, "L/h")}</dd>
              </div>
            </dl>
          </>
        );
      }}
    </DashboardCard>
  );
}

export default WaterSummaryCard;