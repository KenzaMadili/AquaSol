import { useEffect, useState } from "react";
import SolarAvailabilityCard from "../components/SolarAvailabilityCard";
import SolarHistoryTable from "../components/SolarHistoryTable";
import SolarProductionCard from "../components/SolarProductionCard";
import SolarProductionChart from "../components/SolarProductionChart";
import {
  getSolarAvailability,
  getSolarHistory,
  getSolarProduction,
  KNOWN_INSTALLATIONS,
} from "../services/solarApi";
import "./SolarEnergy.css";

const HOUR_MS = 60 * 60 * 1000;

// Périodes en temps simulé, comptées à rebours depuis la dernière mesure
// (le simulateur avance de 15 min toutes les 5 s, l'horloge réelle ne sert donc à rien ici).
const PERIODS = [
  { label: "6 h", ms: 6 * HOUR_MS },
  { label: "24 h", ms: 24 * HOUR_MS },
  { label: "3 days", ms: 72 * HOUR_MS },
  { label: "7 days", ms: 168 * HOUR_MS },
];

const EMPTY_CURRENT = { key: null, installationId: null, production: null, noData: false, error: "" };
const EMPTY_PERIOD = { key: null, installationId: null, availability: null, history: null, error: "" };

function SolarEnergy() {
  const [installationId, setInstallationId] = useState(KNOWN_INSTALLATIONS[0]);
  const [refreshKey, setRefreshKey] = useState(0);
  const [period, setPeriod] = useState(PERIODS[1].ms);
  const [current, setCurrent] = useState(EMPTY_CURRENT);
  const [periodResult, setPeriodResult] = useState(EMPTY_PERIOD);

  // 1) Production actuelle : rechargée au changement d'installation et à chaque "Refresh".
  const currentKey = `${installationId}|${refreshKey}`;

  useEffect(() => {
    let ignore = false;
    getSolarProduction(installationId)
      .then((production) => {
        if (!ignore) setCurrent({ key: currentKey, installationId, production, noData: false, error: "" });
      })
      .catch((error) => {
        if (ignore) return;
        if (error.status === 404) {
          setCurrent({ key: currentKey, installationId, production: null, noData: true, error: "" });
        } else {
          // Une erreur ne doit pas effacer les dernières valeurs connues de la même installation.
          setCurrent((previous) => ({
            key: currentKey,
            installationId,
            production: previous.installationId === installationId ? previous.production : null,
            noData: false,
            error: error.message,
          }));
        }
      });
    return () => {
      ignore = true;
    };
  }, [installationId, currentKey]);

  const loading = current.key !== currentKey;
  const production = current.installationId === installationId ? current.production : null;
  const lastTimestamp = production?.measuredAt ?? null;

  // 2) Disponibilité et historique de la période, calculés depuis la dernière mesure.
  const periodKey = lastTimestamp ? `${installationId}|${lastTimestamp}|${period}` : null;

  useEffect(() => {
    if (!lastTimestamp) return undefined;
    let ignore = false;
     // "to" est renvoyé tel quel : convertir en Date JS tronquerait les microsecondes
    // et exclurait la dernière mesure de la période.
    const range = {
      from: new Date(new Date(lastTimestamp).getTime() - period).toISOString(),
      to: lastTimestamp,
    };

    Promise.all([getSolarAvailability(installationId, range), getSolarHistory(installationId, range)])
      .then(([availability, history]) => {
        if (!ignore) setPeriodResult({ key: periodKey, installationId, availability, history, error: "" });
      })
      .catch((error) => {
        if (!ignore) {
          setPeriodResult({ key: periodKey, installationId, availability: null, history: null, error: error.message });
        }
      });
    return () => {
      ignore = true;
    };
  }, [installationId, lastTimestamp, period, periodKey]);

  const periodLoading = periodKey !== null && periodResult.key !== periodKey;
  const sameInstallation = periodResult.installationId === installationId;
  const availability = sameInstallation ? periodResult.availability : null;
  const history = sameInstallation ? periodResult.history : null;
  const powerPoints = history ? history.measurements.filter((m) => m.measurementType === "POWER") : [];
  const powerUnit = powerPoints[0]?.unit ?? production?.powerUnit;

  return (
    <main className="page-content solar-page">
      <div className="solar-title-row">
        <div>
          <p className="page-eyebrow">Energy</p>
          <h1>Solar energy</h1>
        </div>
        <button
          type="button"
          className="solar-button"
          onClick={() => setRefreshKey((key) => key + 1)}
          disabled={loading}
        >
          {loading ? "Refreshing..." : "Refresh"}
        </button>
      </div>

      <label className="solar-installation">
        Installation
        <select value={installationId} onChange={(event) => setInstallationId(event.target.value)}>
          {KNOWN_INSTALLATIONS.map((id) => (
            <option key={id} value={id}>
              {id}
            </option>
          ))}
        </select>
      </label>

      {current.error && (
        <p className="page-error" role="alert">
          {current.error}
        </p>
      )}

      {loading && !production && !current.noData && <p className="page-status">Loading...</p>}

      {current.noData && (
        <section className="empty-state">
          <h2>No solar data yet</h2>
          <p>This installation has not sent any measurement. Check that the simulation service is running.</p>
        </section>
      )}

      {production && (
        <>
          <div className="solar-grid">
            <SolarProductionCard production={production} />
            {availability && <SolarAvailabilityCard availability={availability} />}
          </div>

          <section className="solar-card" aria-labelledby="solar-history-title">
            <div className="solar-title-row">
              <h2 id="solar-history-title">Production history</h2>
              <div className="solar-periods" role="group" aria-label="Period">
                {PERIODS.map((option) => (
                  <button
                    key={option.ms}
                    type="button"
                    aria-pressed={period === option.ms}
                    onClick={() => setPeriod(option.ms)}
                  >
                    {option.label}
                  </button>
                ))}
              </div>
            </div>
            <p className="field-hint">Simulated time: the period is counted back from the latest measurement.</p>

            {periodResult.error && (
              <p className="page-error" role="alert">
                {periodResult.error}
              </p>
            )}
            {periodLoading && !history && <p className="page-status">Loading history...</p>}
            {history && powerPoints.length === 0 && (
              <p className="empty-state">No measurements in this period.</p>
            )}
            {history?.truncated && (
              <p className="field-hint">
                {history.measurements.length.toLocaleString("en-GB")} of{" "}
                {Number(history.totalElements).toLocaleString("en-GB")} measurements shown (most recent).
              </p>
            )}
            {powerPoints.length > 0 && (
              <>
                <SolarProductionChart points={powerPoints} unit={powerUnit} />
                <SolarHistoryTable key={periodKey} measurements={history.measurements} />
              </>
            )}
          </section>
        </>
      )}
    </main>
  );
}

export default SolarEnergy;