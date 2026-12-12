import { useEffect, useState } from "react";
import SolarProductionChart from "../components/SolarProductionChart";
import SolarReadingsTable from "../components/SolarReadingsTable";
import { getFarms } from "../services/farmApi";
import {
  createSolarInstallation,
  getSolarAvailability,
  getSolarHistory,
  getSolarInstallations,
  getSolarProduction,
} from "../services/solarApi";
import { formatDateTime } from "../utils/format";
import { formatMeasure } from "../utils/measure";
import AnimatedNumber from "../components/ui/AnimatedNumber";
import { Skeleton, SkeletonBlock, SkeletonCards } from "../components/ui/Skeleton";
import "./SolarEnergy.css";

const HOUR_MS = 60 * 60 * 1000;

// Temps réel : une mesure par minute, la période se compte depuis maintenant.
const PERIODS = [
  { label: "1 h", ms: HOUR_MS },
  { label: "6 h", ms: 6 * HOUR_MS },
  { label: "24 h", ms: 24 * HOUR_MS },
];

const EMPTY_CURRENT = { key: null, installationId: null, production: null, noData: false, error: "" };
const EMPTY_PERIOD = { key: null, installationId: null, availability: null, history: null, error: "" };
const INITIAL_FORM = { installationId: "", farmId: "" };

// Au-delà de 1000 Wh, le kWh se lit mieux (34,210.4 Wh -> 34.2 kWh).
function formatEnergy(value, unit) {
  return unit === "Wh" && Math.abs(Number(value)) >= 1000 ? formatMeasure(Number(value) / 1000, "kWh") : formatMeasure(value, unit);
}

// Pastille d'état de la dernière mesure.
function statusChip(production) {
  if (!production) return null;
  const when = formatDateTime(production.measuredAt);
  switch (production.dataStatus) {
    case "STALE":
      return { tone: "warning", text: `No reading since ${when}` };
    case "INVALID_FUTURE_TIMESTAMP":
      return { tone: "warning", text: `Reading dated in the future (${when})` };
    case "PARTIAL":
      return { tone: "warning", text: "Incomplete reading" };
    default:
      return production.currentPower === 0
        ? { tone: "night", text: "No sun right now" }
        : { tone: "live", text: "Live" };
  }
}

function SolarEnergy() {
  const [installations, setInstallations] = useState({ loaded: false, list: [], error: "" });
  const [farms, setFarms] = useState({ loaded: false, list: [], error: "" });
  const [selectedInstallationId, setSelectedInstallationId] = useState(null);
  const [refreshKey, setRefreshKey] = useState(0);
  const [period, setPeriod] = useState(PERIODS[2].ms);
  const [current, setCurrent] = useState(EMPTY_CURRENT);
  const [periodResult, setPeriodResult] = useState(EMPTY_PERIOD);

  const [showForm, setShowForm] = useState(false);
  const [form, setForm] = useState(INITIAL_FORM);
  const [formErrors, setFormErrors] = useState({});
  const [formError, setFormError] = useState("");
  const [saving, setSaving] = useState(false);
  const [notice, setNotice] = useState("");

  // Installations et fermes de l'utilisateur.
  useEffect(() => {
    let ignore = false;
    getSolarInstallations()
      .then((list) => { if (!ignore) setInstallations({ loaded: true, list: list ?? [], error: "" }); })
      .catch((error) => {
        if (!ignore) setInstallations({ loaded: true, list: [], error: error.message || "Unable to load solar installations." });
      });
    getFarms()
      .then((list) => { if (!ignore) setFarms({ loaded: true, list: list ?? [], error: "" }); })
      .catch((error) => {
        if (!ignore) setFarms({ loaded: true, list: [], error: error.message || "Unable to load your farms." });
      });
    return () => { ignore = true; };
  }, []);

  const installationId = selectedInstallationId ?? installations.list[0]?.installationId ?? null;
  const currentKey = installationId === null ? null : `${installationId}|${refreshKey}`;

  // Dernière mesure : rechargée au changement d'installation et au Refresh.
  useEffect(() => {
    if (installationId === null) return undefined;
    let ignore = false;
    getSolarProduction(installationId)
      .then((production) => {
        if (ignore) return;
        const hasMeasurements = production?.measuredAt != null;
        setCurrent({ key: currentKey, installationId, production: hasMeasurements ? production : null, noData: !hasMeasurements, error: "" });
      })
      .catch((error) => {
        if (ignore) return;
        if (error.status === 404) {
          setCurrent({ key: currentKey, installationId, production: null, noData: true, error: "" });
        } else {
          setCurrent((previous) => ({
            key: currentKey,
            installationId,
            production: previous.installationId === installationId ? previous.production : null,
            noData: false,
            error: error.message,
          }));
        }
      });
    return () => { ignore = true; };
  }, [installationId, currentKey]);

  const loading = currentKey !== null && current.key !== currentKey;
  const production = current.installationId === installationId ? current.production : null;

  // Énergie et courbe de la période (depuis maintenant), rechargées avec le Refresh.
  const periodKey = production ? `${installationId}|${refreshKey}|${period}` : null;

  useEffect(() => {
    if (!periodKey) return undefined;
    const request = { active: true }; // objet modifiable : ignore une réponse arrivée trop tard
    const now = new Date();
    const range = { from: new Date(now.getTime() - period).toISOString(), to: now.toISOString() };

    Promise.all([
      getSolarAvailability(installationId, range),
      getSolarHistory(installationId, { ...range, type: "POWER" }),
    ])
      .then(([availability, history]) => {
        if (request.active) setPeriodResult({ key: periodKey, installationId, range, availability, history, error: "" });
      })
      .catch((error) => {
        if (request.active) setPeriodResult({ key: periodKey, installationId, range, availability: null, history: null, error: error.message });
      });
    return () => { request.active = false; };
  }, [installationId, period, periodKey]);

  const periodLoading = periodKey !== null && periodResult.key !== periodKey;
  const sameInstallation = periodResult.installationId === installationId;
  const availability = sameInstallation ? periodResult.availability : null;
  const history = sameInstallation ? periodResult.history : null;
  const powerPoints = history?.measurements ?? [];
  const chip = statusChip(production);
  const periodLabel = PERIODS.find((option) => option.ms === period).label;
  const canAdd = farms.loaded && !farms.error && farms.list.length > 0;

  function openForm() {
    setForm(INITIAL_FORM);
    setFormErrors({});
    setFormError("");
    setNotice("");
    setShowForm(true);
  }

  function handleFormChange(event) {
    const { name, value } = event.target;
    setForm((previous) => ({ ...previous, [name]: value }));
    setFormErrors((previous) => ({ ...previous, [name]: "" }));
    setFormError("");
    setNotice("");
  }

  function validateForm() {
    const errors = {};
    const installationValue = form.installationId.trim();
    if (!installationValue) errors.installationId = "Installation ID is required.";
    else if (installationValue.length > 120) errors.installationId = "Installation ID must not exceed 120 characters.";
    if (!form.farmId) errors.farmId = "Please select a farm.";
    else if (!farms.list.some((farm) => String(farm.id) === form.farmId)) errors.farmId = "Please select a valid farm.";
    return errors;
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setNotice("");
    setFormError("");
    const errors = validateForm();
    setFormErrors(errors);
    if (Object.keys(errors).length > 0) return;

    setSaving(true);
    try {
      const created = await createSolarInstallation({ installationId: form.installationId, farmId: form.farmId });
      const refreshed = await getSolarInstallations();
      setInstallations({ loaded: true, list: refreshed ?? [], error: "" });
      setSelectedInstallationId(created?.installationId ?? form.installationId.trim());
      setRefreshKey((key) => key + 1);
      setCurrent(EMPTY_CURRENT);
      setPeriodResult(EMPTY_PERIOD);
      setForm(INITIAL_FORM);
      setFormErrors({});
      setShowForm(false);
      setNotice("Solar installation registered.");
    } catch (error) {
      setFormError(error.message || "Unable to register the solar installation.");
      if (error.details && typeof error.details === "object") setFormErrors(error.details);
    } finally {
      setSaving(false);
    }
  }

  function cancelForm() {
    if (saving) return;
    setShowForm(false);
    setForm(INITIAL_FORM);
    setFormErrors({});
    setFormError("");
  }

  return (
    <main className="page-content solar-page">
      <section className="page-hero" aria-label="Solar overview">
        <div>
          <h1>Solar energy</h1>
          {chip && <p className="page-hero-chips solar-hero-chips"><span className={`solar-chip solar-chip-${chip.tone}`}>{chip.text}</span></p>}
        </div>
        <div className="solar-hero-actions">
          {installations.list.length > 1 && (
            <label className="page-hero-select solar-installation">
              <span>Installation</span>
              <select value={installationId ?? ""} onChange={(event) => setSelectedInstallationId(event.target.value)}>
                {installations.list.map((installation) => (
                  <option key={installation.installationId} value={installation.installationId}>
                    {installation.installationId} — farm #{installation.farmId}
                  </option>
                ))}
              </select>
            </label>
          )}
          <button type="button" className="ui-button ui-button--glass solar-add-button" onClick={openForm} disabled={!canAdd}>+ Add installation</button>
          <button type="button" className="page-hero-button" onClick={() => setRefreshKey((key) => key + 1)} disabled={installationId === null || loading}>
            {loading ? "Refreshing…" : "Refresh"}
          </button>
        </div>
      </section>

      {notice && <p className="page-success" role="status">{notice}</p>}
      {installations.error && <p className="page-error" role="alert">{installations.error}</p>}
      {farms.error && <p className="page-error" role="alert">{farms.error}</p>}
      {(!installations.loaded || !farms.loaded) && <SkeletonCards label="Loading…" variant="tiles" count={4} />}

      {showForm && (
        <section className="solar-card solar-form-card" aria-labelledby="solar-form-title">
          <h2 id="solar-form-title">New solar installation</h2>
          {formError && <p className="page-error" role="alert">{formError}</p>}
          <form onSubmit={handleSubmit} noValidate className="solar-form ui-fields">
            <div className="solar-form-field">
              <label htmlFor="solar-installation-id">Installation ID</label>
              <input
                id="solar-installation-id" name="installationId" type="text" value={form.installationId}
                onChange={handleFormChange} maxLength={120} placeholder="e.g. solar-system-2" required
                aria-invalid={Boolean(formErrors.installationId)}
                aria-describedby={formErrors.installationId ? "solar-installation-id-error" : undefined}
              />
              {formErrors.installationId && <p className="field-error" id="solar-installation-id-error">{formErrors.installationId}</p>}
            </div>
            <div className="solar-form-field">
              <label htmlFor="solar-farm-id">Farm</label>
              <select
                id="solar-farm-id" name="farmId" value={form.farmId} onChange={handleFormChange} required
                aria-invalid={Boolean(formErrors.farmId)}
                aria-describedby={formErrors.farmId ? "solar-farm-id-error" : undefined}
              >
                <option value="">Select a farm</option>
                {farms.list.map((farm) => <option key={farm.id} value={String(farm.id)}>{farm.name}</option>)}
              </select>
              {formErrors.farmId && <p className="field-error" id="solar-farm-id-error">{formErrors.farmId}</p>}
            </div>
            <div className="solar-form-actions">
              <button type="button" className="secondary-button" onClick={cancelForm} disabled={saving}>Cancel</button>
              <button type="submit" className="primary-button" disabled={saving || !canAdd}>
                {saving ? "Saving…" : "Register"}
              </button>
            </div>
          </form>
        </section>
      )}

      {farms.loaded && !farms.error && farms.list.length === 0 && (
        <section className="solar-card solar-empty"><h2>No farm yet</h2><p>Create a farm first.</p></section>
      )}

      {installations.loaded && !installations.error && installations.list.length === 0 && (
        <section className="solar-card solar-empty"><h2>No solar installation yet</h2><p>Add one to see its production.</p></section>
      )}

      {current.error && <p className="page-error" role="alert">{current.error}</p>}
      {loading && !production && !current.noData && installationId && <SkeletonCards label="Loading production…" variant="tiles" count={4} />}
      {current.noData && (
        <section className="solar-card solar-empty"><h2>No solar data yet</h2><p>Waiting for the first reading.</p></section>
      )}

      {production && (
        <>
          <dl className="solar-stats" aria-label="Solar figures">
            <div className="solar-stat solar-stat-main">
              <dt>Power now</dt>
              <dd><AnimatedNumber value={production.currentPower} format={(value) => formatMeasure(value, production.powerUnit)} /></dd>
            </div>
            <div className="solar-stat">
              <dt>Produced · {periodLabel}</dt>
              <dd>{formatEnergy(availability?.producedEnergy, availability?.unit)}</dd>
            </div>
            <div className="solar-stat">
              <dt>Battery</dt>
              <dd>{formatEnergy(availability?.storedEnergy, availability?.unit)}</dd>
            </div>
            <div className="solar-stat">
              <dt>Used by pump · {periodLabel}</dt>
              <dd>{formatEnergy(availability?.consumedEnergy, availability?.unit)}</dd>
            </div>
          </dl>

          <section className="solar-card solar-card--dark" aria-labelledby="solar-history-title">
            <div className="solar-card-head">
              <h2 id="solar-history-title">Production</h2>
              <div className="solar-periods ui-segmented ui-segmented--dark" role="group" aria-label="Period">
                {PERIODS.map((option) => (
                  <button key={option.ms} type="button" aria-pressed={period === option.ms} onClick={() => setPeriod(option.ms)}>
                    {option.label}
                  </button>
                ))}
              </div>
            </div>

            {periodResult.error && <p className="page-error" role="alert">{periodResult.error}</p>}
            {periodLoading && !history && <SkeletonBlock label="Loading…" className="solar-chart-skeleton"><Skeleton height={220} radius={16} /></SkeletonBlock>}
            {history && powerPoints.length === 0 && <p className="solar-muted">No measurements in this period.</p>}
            {powerPoints.length > 0 && (
              <SolarProductionChart points={powerPoints} unit={powerPoints[0].unit} from={periodResult.range.from} to={periodResult.range.to} />
            )}
          </section>

          {periodResult.range && powerPoints.length > 0 && (
            <SolarReadingsTable key={periodResult.key} installationId={installationId} range={periodResult.range} />
          )}
        </>
      )}
    </main>
  );
}

export default SolarEnergy;
