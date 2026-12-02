import { formatDateTime } from "../utils/format";
import { formatMeasure } from "../utils/measure";

function SolarProductionCard({ production }) {
  // 0 W est une vraie mesure de nuit ; un relevé périmé ne décrit pas la production actuelle.
  const noSun = production.currentPower === 0;
  const stale = ["STALE", "PARTIAL", "INVALID_FUTURE_TIMESTAMP"].includes(production.dataStatus);
  const timeZone = Intl.DateTimeFormat().resolvedOptions().timeZone || "local time";

  return (
    <article className="solar-card" aria-labelledby="solar-production-title">
      <h2 id="solar-production-title">{stale ? "Latest reported production" : "Current production"}</h2>
      <dl className="solar-stats">
        <div>
          <dt>Power</dt>
          <dd className="solar-value">
            {formatMeasure(production.currentPower, production.powerUnit)}
          </dd>
          <dd className="field-hint">Instantaneous output of the panels</dd>
        </div>
        <div>
          <dt>Energy produced</dt>
          <dd className="solar-value">
            {formatMeasure(production.energyProduced, production.energyUnit)}
          </dd>
          <dd className="field-hint">Over the last measurement interval</dd>
        </div>
      </dl>
      {noSun && !stale && <p className="solar-note">No production right now (night or no sunlight).</p>}
      {stale && <p className="solar-note">This reading is {production.dataStatus.toLowerCase()}; current production cannot be confirmed.</p>}
      <p className="field-hint">Measured at {formatDateTime(production.measuredAt)} (browser local time: {timeZone})</p>
    </article>
  );
}

export default SolarProductionCard;