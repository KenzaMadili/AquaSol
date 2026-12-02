import { formatDateTime, formatFlow, formatLiters } from "../utils/format";

function WaterAvailabilityCard({ availability }) {
  return (
    <section className="water-card" aria-labelledby="water-availability-title">
      <h2 id="water-availability-title">Availability & consumption</h2>

      <dl className="water-stats">
        <div>
          <dt>Available water</dt>
          <dd>{formatLiters(availability.availableLiters)}</dd>
        </div>
        <div>
          <dt>Current consumption</dt>
          <dd>{formatFlow(availability.consumptionLitersPerHour)}</dd>
        </div>
        <div>
          <dt>Consumed (last 24 h)</dt>
          <dd>{formatLiters(availability.consumedLitersLast24h)}</dd>
        </div>
        <div>
          <dt>Protected safety reserve</dt>
          <dd>{formatLiters(availability.safetyReserveLiters ?? 0)}</dd>
        </div>
      </dl>

      <p className="water-time">Consumption measured since {formatDateTime(availability.windowStart)}</p>
    </section>
  );
}

export default WaterAvailabilityCard;
