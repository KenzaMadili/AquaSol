import { formatDateTime } from "../utils/format";
import { formatMeasure } from "../utils/measure";

// Explications lisibles des statuts renvoyés par le backend.
const STATUS_MESSAGES = {
  NET_UNAVAILABLE_NO_CONSUMPTION_OR_STORAGE_DATA:
    "Not calculable: no consumption or storage data is available yet.",
};

// null veut dire "pas de source pour cette donnée", pas zéro.
function valueOrNotAvailable(value, unit) {
  return value === null || value === undefined ? "Not available" : formatMeasure(value, unit);
}

function SolarAvailabilityCard({ availability }) {
  const { unit, availableEnergy, calculationStatus } = availability;
  const timeZone = Intl.DateTimeFormat().resolvedOptions().timeZone || "local time";
  // On n'affiche une énergie nette que si le backend la fournit : aucun calcul côté front.
  const netText =
    availableEnergy === null || availableEnergy === undefined
      ? STATUS_MESSAGES[calculationStatus] ?? "Not calculable."
      : formatMeasure(availableEnergy, unit);

  return (
    <article className="solar-card" aria-labelledby="solar-availability-title">
      <h2 id="solar-availability-title">Energy over the period</h2>
      <p className="field-hint">
        {formatDateTime(availability.periodStart)} – {formatDateTime(availability.periodEnd)} (browser local time: {timeZone})
      </p>
      {availability.dataStatus && availability.dataStatus !== "AVAILABLE" && (
        <p className="solar-note">Solar measurement status: {availability.dataStatus.toLowerCase().replaceAll("_", " ")}.
          {availability.lastMeasuredAt ? ` Last reading: ${formatDateTime(availability.lastMeasuredAt)} (${timeZone}).` : ""}
        </p>
      )}
      <dl className="solar-stats">
        <div>
          <dt>Produced</dt>
          <dd className="solar-value">{formatMeasure(availability.producedEnergy, unit)}</dd>
        </div>
        <div>
          <dt>Consumed</dt>
          <dd>{valueOrNotAvailable(availability.consumedEnergy, unit)}</dd>
        </div>
        <div>
          <dt>Stored</dt>
          <dd>{valueOrNotAvailable(availability.storedEnergy, unit)}</dd>
        </div>
        <div>
          <dt>Net available energy</dt>
          <dd>{netText}</dd>
        </div>
      </dl>
    </article>
  );
}

export default SolarAvailabilityCard;