import { useEffect, useState } from "react";
import { associateReservoir, configureReservoir, getIrrigationWaterConsumption, getReservoirs, getWaterAvailability, getWaterHistory, getWaterLevel, getWaterPumpStatus, startWaterPump, stopWaterPump } from "../services/waterApi";
import { getFarms } from "../services/farmApi";
import WaterLevelCard from "../components/WaterLevelCard";
import WaterAvailabilityCard from "../components/WaterAvailabilityCard";
import WaterConsumptionChart from "../components/WaterConsumptionChart";
import { formatDateTime } from "../utils/format";
import WaterHistory from "../components/WaterHistory";
import { SkeletonCards } from "../components/ui/Skeleton";
import "./WaterManagement.css";

const MINUTE = 60 * 1000;
const PERIODS = [
  { label: "Last 15 minutes", value: 15 * MINUTE },
  { label: "Last hour", value: 60 * MINUTE },
  { label: "Last 6 hours", value: 6 * 60 * MINUTE },
  { label: "Last 24 hours", value: 24 * 60 * MINUTE },
  { label: "Last 7 days", value: 7 * 24 * 60 * MINUTE },
  { label: "Last 30 days", value: 30 * 24 * 60 * MINUTE },
];
// Maximum accepted by the Water Service
const HISTORY_LIMIT = 1000;

const EMPTY_CURRENT = { key: -1, level: null, availability: null, error: "", noData: false, loadedAt: null };
const EMPTY_HISTORY = { key: null, data: null, error: "" };

function WaterManagement() {
  const [refreshKey, setRefreshKey] = useState(0);
  const [current, setCurrent] = useState(EMPTY_CURRENT);
  const [period, setPeriod] = useState(PERIODS[1].value);
  const [historyResult, setHistoryResult] = useState(EMPTY_HISTORY);
  const [farms, setFarms] = useState([]);
  const [selectedFarmId, setSelectedFarmId] = useState("");
  const [reservoir, setReservoir] = useState(null);
  const [reserveError, setReserveError] = useState("");
  const [savingReservoir, setSavingReservoir] = useState(false);
  const [pumpBusy, setPumpBusy] = useState(false);
  const [pumpMessage, setPumpMessage] = useState("");
  const [pumpRunning, setPumpRunning] = useState(false);
  const [storedEnergyWh, setStoredEnergyWh] = useState(null);
  const [irrigationConsumption, setIrrigationConsumption] = useState([]);
  const { level, availability, error, noData, loadedAt } = current;
  const loading = current.key !== refreshKey;
  const hasData = level && availability;

  useEffect(() => {
    let ignore = false; // la page a pu être quittée avant la réponse : on ignore alors le résultat
    getFarms().then((items) => { if (ignore) return; setFarms(items); if (items.length) setSelectedFarmId(String(items[0].id)); }).catch(() => {});
    return () => { ignore = true; };
  }, []);
  useEffect(() => {
    if (!selectedFarmId) return undefined;
    let ignore = false; // même principe : pas de mise à jour si la page ou la ferme a changé entre-temps
    getReservoirs(selectedFarmId)
      .then((items) => { if (!ignore) setReservoir(items.find((item) => item.tankId === level?.tankId) ?? items[0] ?? null); })
      .catch(() => { if (!ignore) setReservoir(null); });
    return () => { ignore = true; };
  }, [selectedFarmId, level?.tankId, refreshKey]);
  useEffect(() => {
    if (!selectedFarmId) return undefined;
    let ignore = false; // pas de mise à jour si la page ou la ferme a changé entre-temps
    getIrrigationWaterConsumption(selectedFarmId)
      .then((items) => { if (!ignore) setIrrigationConsumption(items); })
      .catch(() => { if (!ignore) setIrrigationConsumption([]); });
    return () => { ignore = true; };
  }, [selectedFarmId, refreshKey]);

  async function saveReservoir(event) {
    event.preventDefault();
    if (!level?.tankId || !selectedFarmId) return;
    const form = new FormData(event.currentTarget);
    setSavingReservoir(true); setReserveError("");
    try {
      if (!reservoir?.farmId) await associateReservoir(level.tankId, Number(selectedFarmId));
      const updated = await configureReservoir(level.tankId, form.get("capacity"), form.get("reserve"));
      setReservoir(updated);
      setRefreshKey((key) => key + 1);
    } catch (error) { setReserveError(error.message); }
    finally { setSavingReservoir(false); }
  }

  async function controlPump(action) {
    setPumpBusy(true); setPumpMessage("");
    try {
      await (action === "start" ? startWaterPump() : stopWaterPump());
      setPumpRunning(action === "start");
      setPumpMessage(action === "start" ? "Pump started using stored solar energy." : "Pump stopped.");
      setRefreshKey((key) => key + 1);
    } catch (err) { setPumpMessage(err.message || "Unable to control the pump."); }
    finally { setPumpBusy(false); }
  }

  useEffect(() => {
    if (!pumpRunning) return undefined;
    const timer = window.setInterval(async () => {
      try {
        const status = await getWaterPumpStatus();
        if (!status?.pumping) {
          setPumpRunning(false);
          setPumpMessage("The pump stopped automatically: the reservoir is full or solar energy is depleted.");
        }
        setRefreshKey((key) => key + 1);
      } catch (err) { setPumpMessage(err.message || "Unable to read pump status."); }
    }, 5000);
    return () => window.clearInterval(timer);
  }, [pumpRunning]);

  // État réel de la pompe (elle peut avoir démarré seule sous 30 %) et énergie solaire stockée.
  useEffect(() => {
    let ignore = false;
    getWaterPumpStatus()
      .then((status) => {
        if (ignore || !status) return;
        setPumpRunning(Boolean(status.pumping));
        setStoredEnergyWh(Number.isFinite(Number(status.storedEnergyWh)) ? Number(status.storedEnergyWh) : null);
      })
      .catch(() => {});
    return () => {
      ignore = true;
    };
  }, [refreshKey]);

  // Current level and availability, reloaded by the Refresh button.
  // State is only updated when the response arrives: "loading" is derived below.
  useEffect(() => {
    let ignore = false;

    Promise.all([getWaterLevel(), getWaterAvailability()])
      .then(([level, availability]) => {
        if (ignore) return;
        setCurrent({ key: refreshKey, level, availability, error: "", noData: false, loadedAt: Date.now() });
      })
      .catch((err) => {
        if (ignore) return;
        if (err.status === 404) {
          // The Water Service answers 404 when no measurement has been received yet
          setCurrent({ ...EMPTY_CURRENT, key: refreshKey, noData: true });
        } else {
          // Keep the previous values on screen and show the error
          setCurrent((previous) => ({
            ...previous,
            key: refreshKey,
            error: err.message || "Unable to load water data.",
          }));
        }
      });

    return () => {
      ignore = true;
    };
  }, [refreshKey]);

  // History: the period is counted back from the latest measurement (simulation time),
  // like the backend does, not from the computer clock
  const lastTimestamp = level?.timestamp;
  const historyKey = lastTimestamp ? `${lastTimestamp}|${period}` : null;

  useEffect(() => {
    if (!lastTimestamp) return undefined;
    let ignore = false;
    const key = `${lastTimestamp}|${period}`;
    const from = new Date(new Date(lastTimestamp).getTime() - period).toISOString();

    getWaterHistory({ from, limit: HISTORY_LIMIT })
      .then((data) => {
        if (!ignore) setHistoryResult({ key, data, error: "" });
      })
      .catch((err) => {
        if (!ignore) setHistoryResult({ key, data: null, error: err.message || "Unable to load the history." });
      });

    return () => {
      ignore = true;
    };
  }, [lastTimestamp, period]);

  const historyLoading = historyKey !== null && historyResult.key !== historyKey;
  const history = historyResult.data;
  const historyError = historyResult.key === historyKey ? historyResult.error : "";
  const points = history?.points ?? [];

  return (
    <main className="page-content water-page">
      <section className="page-hero water-hero" aria-label="Water overview">
        <div>
          <h1>Water management</h1>
          <p className="water-hero-chips">
            <span className={pumpRunning ? "is-on" : ""}>{pumpRunning ? "Refill pump running" : "Refill pump idle"}</span>
            {storedEnergyWh !== null && <span>{Math.round(storedEnergyWh).toLocaleString("en-GB")} Wh solar stored</span>}
          </p>
        </div>
        <button
          type="button"
          className="page-hero-button"
          onClick={() => setRefreshKey((key) => key + 1)}
          disabled={loading}
        >
          {loading ? "Refreshing..." : "Refresh"}
        </button>
      </section>

      {loading && !hasData && !error && !noData && (
        <SkeletonCards label="Loading water data..." role="status" count={2} />
      )}

      {error && (
        <div className="page-error" role="alert">
          {error}
        </div>
      )}

      {noData && (
        <div className="empty-state">
          <h2>No water measurement yet</h2>
          <p>Measurements will appear here as soon as the tank sends its first data.</p>
        </div>
      )}

      {hasData && (
        <>
          <div className="water-grid">
            <WaterLevelCard level={level} loadedAt={loadedAt} />
            <WaterAvailabilityCard availability={availability} />
          </div>

          <section className="water-card" aria-labelledby="pump-title">
            <div className="water-card-header">
              <div>
                <h2 id="pump-title">Reservoir pump</h2>
                <p className="field-hint">Auto below 30 %</p>
              </div>
              <span className={`pump-state ${pumpRunning ? "is-on" : ""}`}>{pumpRunning ? "Running" : "Idle"}</span>
            </div>
            <div className="pump-actions">
              <button type="button" className="primary-button" disabled={pumpBusy || pumpRunning || Number(level.levelPercent) >= 100} onClick={() => controlPump("start")}>{pumpBusy ? "Working..." : "Start refill"}</button>
              <button type="button" className="secondary-button" disabled={pumpBusy || !pumpRunning} onClick={() => controlPump("stop")}>Stop pump</button>
            </div>
            {pumpMessage && <p role="status">{pumpMessage}</p>}
          </section>

          <section className="water-card reservoir-settings" aria-labelledby="reservoir-title">
            <div className="water-card-header"><div><h2 id="reservoir-title">Farm reservoir & safety reserve</h2></div></div>
            {farms.length > 0 && <form key={`${selectedFarmId}-${reservoir?.tankId ?? "none"}-${reservoir?.updatedAt ?? ""}`} onSubmit={saveReservoir} className="reservoir-form ui-fields">
              <label>Farm<select aria-label="Reservoir farm" value={selectedFarmId} onChange={(event) => setSelectedFarmId(event.target.value)}>{farms.map((farm) => <option key={farm.id} value={farm.id}>{farm.name}</option>)}</select></label>
              <label>Capacity (L)<input name="capacity" type="number" min="0.01" step="0.1" required defaultValue={reservoir?.capacityLiters ?? level.capacityLiters}/></label>
              <label>Protected safety reserve (L)<input name="reserve" type="number" min="0" step="0.1" required defaultValue={reservoir?.safetyReserveLiters ?? availability.safetyReserveLiters ?? Math.max(0, level.levelLiters - availability.availableLiters)}/></label>
              <button type="submit" className="primary-button" disabled={savingReservoir}>{savingReservoir ? "Saving..." : reservoir?.farmId ? "Save configuration" : "Associate & configure"}</button>
            </form>}
            {reserveError && <p className="page-error" role="alert">{reserveError}</p>}
          </section>

          <section className="water-card" aria-labelledby="irrigation-water-title">
            <div className="water-card-header"><div><h2 id="irrigation-water-title">Irrigation water usage</h2></div></div>
            {irrigationConsumption.length === 0 ? <p className="water-time">No irrigation yet.</p> : <div className="table-scroll water-history ui-table-wrap"><table className="ui-table"><thead><tr><th>Operation</th><th>Started</th><th>Stopped</th><th>Measured water</th><th>Status</th></tr></thead><tbody>{irrigationConsumption.map((item) => <tr key={item.irrigationId}><td>#{item.irrigationId}</td><td>{formatDateTime(item.startedAt)}</td><td>{formatDateTime(item.stoppedAt)}</td><td>{item.consumedLiters == null ? "No sensor data" : `${Number(item.consumedLiters).toFixed(1)} L`}</td><td>{item.syncStatus}</td></tr>)}</tbody></table></div>}
          </section>

          <section className="water-card" aria-labelledby="water-history-title">
            <div className="water-card-header">
              <h2 id="water-history-title">History</h2>
              <div className="period-filter ui-fields">
                <label htmlFor="water-period">Period</label>
                <select
                  id="water-period"
                  value={period}
                  onChange={(e) => setPeriod(Number(e.target.value))}
                >
                  {PERIODS.map((option) => (
                    <option key={option.value} value={option.value}>
                      {option.label}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            {historyLoading && !history && <SkeletonCards label="Loading history..." variant="rows" count={3} />}

            {historyError && (
              <div className="page-error history-message" role="alert">
                {historyError}
              </div>
            )}

            {!historyLoading && history && points.length === 0 && (
              <p className="page-status history-message">No measurement in this period.</p>
            )}

            {points.length > 0 && (
              <>
                {history.sampled && (
                  <p className="field-hint history-message">
                    {points.length.toLocaleString("en-GB")} of{" "}
                    {Number(history.totalInPeriod).toLocaleString("en-GB")} measurements shown, evenly spread over
                    the period.
                  </p>
                )}
                <WaterConsumptionChart points={points} />
                <WaterHistory key={period} points={points} />
              </>
            )}
          </section>
        </>
      )}
    </main>
  );
}

export default WaterManagement;
