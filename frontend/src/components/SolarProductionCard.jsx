import { formatDateTime } from "../utils/format";
import { formatMeasure } from "../utils/measure";

function SolarProductionCard({ production }) {
  // 0 W est une vraie mesure (nuit, pas de soleil), à ne pas confondre avec une donnée absente.
  const noSun = production.currentPower === 0;

  return (
    <article className="solar-card" aria-labelledby="solar-production-title">
      <h2 id="solar-production-title">Current production</h2>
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
      {noSun && <p className="solar-note">No production right now (night or no sunlight).</p>}
      <p className="field-hint">Measured at {formatDateTime(production.measuredAt)}</p>
    </article>
  );
}

export default SolarProductionCard;