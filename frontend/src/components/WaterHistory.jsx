import { useState } from "react";
import { formatDateTime, formatFlow, formatLiters, formatPercent } from "../utils/format";

const PAGE_SIZE = 20;

function WaterHistory({ points }) {
  const [visibleCount, setVisibleCount] = useState(PAGE_SIZE);

  // Most recent measurements first
  const rows = [...points].reverse().slice(0, visibleCount);
  const remaining = points.length - rows.length;

  return (
    <div className="water-history">
      <div className="table-scroll">
        <table>
          <caption>Measurement history (most recent first; times shown in your local time zone)</caption>
          <thead>
            <tr>
              <th scope="col">Time</th>
              <th scope="col">Level</th>
              <th scope="col">Filling</th>
              <th scope="col">Available</th>
              <th scope="col">Consumption</th>
            </tr>
          </thead>
          <tbody>
            {rows.map((point) => (
              <tr key={point.timestamp}>
                <td>{formatDateTime(point.timestamp, { withSeconds: true })}</td>
                <td>{formatLiters(point.levelLiters)}</td>
                <td>{formatPercent(point.levelPercent)}</td>
                <td>{formatLiters(point.availableLiters)}</td>
                <td>{formatFlow(point.consumptionLitersPerHour)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {remaining > 0 && (
        <button
          type="button"
          className="secondary-button"
          onClick={() => setVisibleCount((count) => count + PAGE_SIZE)}
        >
          Show more ({remaining} remaining)
        </button>
      )}
    </div>
  );
}

export default WaterHistory;
