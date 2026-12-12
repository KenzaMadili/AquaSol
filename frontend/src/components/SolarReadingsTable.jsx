import { useEffect, useState } from "react";
import { getSolarHistoryPage } from "../services/solarApi";
import { formatDateTime } from "../utils/format";
import { formatMeasure } from "../utils/measure";

const ROWS_PER_PAGE = 10;
// Le simulateur envoie 4 mesures par relevé (puissance, énergie, consommation, batterie).
const MEASURES_PER_READING = 4;

// Regroupe les mesures d'un même instant en une ligne : heure, puissance, énergie, batterie.
function toRows(measurements) {
  const byTime = new Map();
  measurements.forEach((item) => {
    const row = byTime.get(item.measuredAt) ?? { measuredAt: item.measuredAt };
    row[item.measurementType] = item;
    byTime.set(item.measuredAt, row);
  });
  return [...byTime.values()];
}

// Historique des relevés de la période, du plus récent au plus ancien, page par page.
function SolarReadingsTable({ installationId, range }) {
  const [page, setPage] = useState(0);
  const [result, setResult] = useState({ page: null, rows: [], totalPages: 0, error: "" });

  useEffect(() => {
    const request = { active: true };
    getSolarHistoryPage(installationId, { ...range, page, size: ROWS_PER_PAGE * MEASURES_PER_READING })
      .then((data) => {
        if (request.active) setResult({ page, rows: toRows(data.measurements), totalPages: data.totalPages, error: "" });
      })
      .catch((error) => {
        if (request.active) setResult({ page, rows: [], totalPages: 0, error: error.message });
      });
    return () => { request.active = false; };
  }, [installationId, range, page]);

  const loading = result.page !== page;

  return (
    <section className="solar-card" aria-labelledby="solar-readings-title">
      <div className="solar-card-head">
        <h2 id="solar-readings-title">History</h2>
        {result.totalPages > 1 && (
          <div className="solar-pager">
            <button type="button" onClick={() => setPage((value) => value - 1)} disabled={page === 0 || loading}>Newer</button>
            <span>{page + 1} / {result.totalPages}</span>
            <button type="button" onClick={() => setPage((value) => value + 1)} disabled={page + 1 >= result.totalPages || loading}>Older</button>
          </div>
        )}
      </div>
      {result.error && <p className="page-error" role="alert">{result.error}</p>}
      <div className="solar-table-scroll ui-table-wrap">
        <table className="solar-table ui-table" aria-label="Solar readings">
          <thead>
            <tr><th scope="col">Time</th><th scope="col">Power</th><th scope="col">Energy</th><th scope="col">Battery</th></tr>
          </thead>
          <tbody>
            {result.rows.map((row) => (
              <tr key={row.measuredAt}>
                <td>{formatDateTime(row.measuredAt)}</td>
                <td>{formatMeasure(row.POWER?.value, row.POWER?.unit)}</td>
                <td>{formatMeasure(row.ENERGY?.value, row.ENERGY?.unit)}</td>
                <td>{formatMeasure(row.STORAGE?.value, row.STORAGE?.unit)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  );
}

export default SolarReadingsTable;
