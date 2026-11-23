import { useState } from "react";
import { formatDateTime } from "../utils/format";
import { formatMeasure } from "../utils/measure";

const PAGE_SIZE = 20;

// Regroupe la mesure POWER et la mesure ENERGY d'un même instant sur une seule ligne.
// Les mesures arrivent dans l'ordre chronologique : on inverse pour avoir la plus récente en premier.
function toRows(measurements) {
  const rows = new Map();
  measurements.forEach((measurement) => {
    const row = rows.get(measurement.measuredAt) ?? {
      measuredAt: measurement.measuredAt,
      power: null,
      energy: null,
    };
    if (measurement.measurementType === "POWER") row.power = measurement;
    if (measurement.measurementType === "ENERGY") row.energy = measurement;
    rows.set(measurement.measuredAt, row);
  });
  return [...rows.values()].reverse();
}

function cell(measurement) {
  return measurement ? formatMeasure(measurement.value, measurement.unit) : "—";
}

function SolarHistoryTable({ measurements }) {
  const [visible, setVisible] = useState(PAGE_SIZE);
  const rows = toRows(measurements);

  return (
    <>
      <div className="solar-table-scroll">
        <table className="solar-history" aria-label="Solar measurement history">
          <thead>
            <tr>
              <th scope="col">Time</th>
              <th scope="col">Power</th>
              <th scope="col">Energy (interval)</th>
            </tr>
          </thead>
          <tbody>
            {rows.slice(0, visible).map((row) => (
              <tr key={row.measuredAt}>
                <td>{formatDateTime(row.measuredAt)}</td>
                <td>{cell(row.power)}</td>
                <td>{cell(row.energy)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {visible < rows.length && (
        <button type="button" className="solar-button" onClick={() => setVisible((count) => count + PAGE_SIZE)}>
          Show more
        </button>
      )}
    </>
  );
}

export default SolarHistoryTable;