
import { useEffect, useState } from "react";
import SolarAvailabilityCard from "../components/SolarAvailabilityCard";
import SolarHistoryTable from "../components/SolarHistoryTable";
import SolarProductionCard from "../components/SolarProductionCard";
import SolarProductionChart from "../components/SolarProductionChart";
import { getFarms } from "../services/farmApi";
import {
  createSolarInstallation,
  getSolarAvailability,
  getSolarHistory,
  getSolarInstallations,
  getSolarProduction,
} from "../services/solarApi";
import "./SolarEnergy.css";

const HOUR_MS = 60 * 60 * 1000;

const PERIODS = [
  { label: "6 h", ms: 6 * HOUR_MS },
  { label: "24 h", ms: 24 * HOUR_MS },
  { label: "3 days", ms: 72 * HOUR_MS },
  { label: "7 days", ms: 168 * HOUR_MS },
];

const EMPTY_INSTALLATIONS = { loaded: false, list: [], error: "" };
const EMPTY_CURRENT = {
  key: null,
  installationId: null,
  production: null,
  noData: false,
  error: "",
};
const EMPTY_PERIOD = {
  key: null,
  installationId: null,
  availability: null,
  history: null,
  error: "",
};
const INITIAL_FORM = { installationId: "", farmId: "" };

function SolarEnergy() {
  const [installations, setInstallations] = useState(EMPTY_INSTALLATIONS);
  const [farms, setFarms] = useState({ loaded: false, list: [], error: "" });
  const [selectedInstallationId, setSelectedInstallationId] = useState(null);
  const [refreshKey, setRefreshKey] = useState(0);
  const [period, setPeriod] = useState(PERIODS[1].ms);
  const [current, setCurrent] = useState(EMPTY_CURRENT);
  const [periodResult, setPeriodResult] = useState(EMPTY_PERIOD);

  const [showForm, setShowForm] = useState(false);
  const [form, setForm] = useState(INITIAL_FORM);
  const [formErrors, setFormErrors] = useState({});
  const [formError, setFormError] = useState("");
  const [saving, setSaving] = useState(false);
  const [notice, setNotice] = useState("");

  // Chargement des installations et des fermes de l'utilisateur.
  useEffect(() => {
    let ignore = false;

    getSolarInstallations()
        .then((list) => {
          if (!ignore) {
            setInstallations({ loaded: true, list: list ?? [], error: "" });
          }
        })
        .catch((error) => {
          if (!ignore) {
            setInstallations({
              loaded: true,
              list: [],
              error: error.message || "Unable to load solar installations.",
            });
          }
        });

    getFarms()
        .then((list) => {
          if (!ignore) {
            setFarms({ loaded: true, list: list ?? [], error: "" });
          }
        })
        .catch((error) => {
          if (!ignore) {
            setFarms({
              loaded: true,
              list: [],
              error: error.message || "Unable to load your farms.",
            });
          }
        });

    return () => {
      ignore = true;
    };
  }, []);

  const installationId =
      selectedInstallationId ?? installations.list[0]?.installationId ?? null;

  // Production actuelle : rechargée au changement d'installation et au Refresh.
  const currentKey =
      installationId === null ? null : `${installationId}|${refreshKey}`;

  useEffect(() => {
    if (installationId === null) return undefined;

    let ignore = false;

    getSolarProduction(installationId)
        .then((production) => {
          if (!ignore) {
            const hasMeasurements = production?.measuredAt != null;
            setCurrent({
              key: currentKey,
              installationId,
              production: hasMeasurements ? production : null,
              noData: !hasMeasurements,
              error: "",
            });
          }
        })
        .catch((error) => {
          if (ignore) return;

          if (error.status === 404) {
            setCurrent({
              key: currentKey,
              installationId,
              production: null,
              noData: true,
              error: "",
            });
          } else {
            setCurrent((previous) => ({
              key: currentKey,
              installationId,
              production:
                  previous.installationId === installationId
                      ? previous.production
                      : null,
              noData: false,
              error: error.message,
            }));
          }
        });

    return () => {
      ignore = true;
    };
  }, [installationId, currentKey]);

  const loading = currentKey !== null && current.key !== currentKey;
  const production =
      current.installationId === installationId ? current.production : null;
  const lastTimestamp = production?.measuredAt ?? null;

  // Disponibilité et historique de la période.
  const periodKey = lastTimestamp
      ? `${installationId}|${lastTimestamp}|${period}`
      : null;

  useEffect(() => {
    if (!lastTimestamp) return undefined;

    let ignore = false;

    const range = {
      from: new Date(
          new Date(lastTimestamp).getTime() - period,
      ).toISOString(),
      to: lastTimestamp,
    };

    Promise.all([
      getSolarAvailability(installationId, range),
      getSolarHistory(installationId, range),
    ])
        .then(([availability, history]) => {
          if (!ignore) {
            setPeriodResult({
              key: periodKey,
              installationId,
              availability,
              history,
              error: "",
            });
          }
        })
        .catch((error) => {
          if (!ignore) {
            setPeriodResult({
              key: periodKey,
              installationId,
              availability: null,
              history: null,
              error: error.message,
            });
          }
        });

    return () => {
      ignore = true;
    };
  }, [installationId, lastTimestamp, period, periodKey]);

  const periodLoading =
      periodKey !== null && periodResult.key !== periodKey;
  const sameInstallation = periodResult.installationId === installationId;
  const availability = sameInstallation ? periodResult.availability : null;
  const history = sameInstallation ? periodResult.history : null;
  const powerPoints = history
      ? history.measurements.filter((measurement) => measurement.measurementType === "POWER")
      : [];
  const powerUnit = powerPoints[0]?.unit ?? production?.powerUnit;

  function openForm() {
    setForm(INITIAL_FORM);
    setFormErrors({});
    setFormError("");
    setNotice("");
    setShowForm(true);
  }

  function handleFormChange(event) {
    const { name, value } = event.target;

    setForm((previous) => ({
      ...previous,
      [name]: value,
    }));

    setFormErrors((previous) => ({
      ...previous,
      [name]: "",
    }));

    setFormError("");
    setNotice("");
  }

  function validateForm() {
    const errors = {};
    const installationValue = form.installationId.trim();

    if (!installationValue) {
      errors.installationId = "Installation ID is required.";
    } else if (installationValue.length > 120) {
      errors.installationId = "Installation ID must not exceed 120 characters.";
    }

    if (!form.farmId) {
      errors.farmId = "Please select a farm.";
    } else if (!farms.list.some((farm) => String(farm.id) === form.farmId)) {
      errors.farmId = "Please select a valid farm.";
    }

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
      const createdInstallation = await createSolarInstallation({
        installationId: form.installationId,
        farmId: form.farmId,
      });

      const refreshedInstallations = await getSolarInstallations();

      setInstallations({
        loaded: true,
        list: refreshedInstallations ?? [],
        error: "",
      });

      const newInstallationId =
          createdInstallation?.installationId ?? form.installationId.trim();

      setSelectedInstallationId(newInstallationId);
      setRefreshKey((key) => key + 1);
      setCurrent(EMPTY_CURRENT);
      setPeriodResult(EMPTY_PERIOD);

      setForm(INITIAL_FORM);
      setFormErrors({});
      setShowForm(false);
      setNotice("Solar installation registered successfully.");
    } catch (error) {
      setFormError(
          error.message || "Unable to register the solar installation.",
      );

      if (error.details && typeof error.details === "object") {
        setFormErrors(error.details);
      }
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
        <div className="solar-title-row">
          <div>
            <p className="page-eyebrow">Energy</p>
            <h1>Solar energy</h1>
          </div>

          <div className="solar-header-actions">
            <button
                type="button"
                className="solar-button solar-add-button"
                onClick={openForm}
                disabled={!farms.loaded || Boolean(farms.error) || farms.list.length === 0}
            >
              + Add Solar Installation
            </button>

            <button
                type="button"
                className="solar-button"
                onClick={() => setRefreshKey((key) => key + 1)}
                disabled={installationId === null || loading}
            >
              {loading ? "Refreshing..." : "Refresh"}
            </button>
          </div>
        </div>

        {notice && (
            <p className="page-success" role="status">
              {notice}
            </p>
        )}

        {installations.error && (
            <p className="page-error" role="alert">
              {installations.error}
            </p>
        )}

        {!installations.loaded && (
            <p className="page-status">Loading solar installations...</p>
        )}

        {farms.error && (
            <p className="page-error" role="alert">
              {farms.error}
            </p>
        )}

        {!farms.loaded && (
            <p className="page-status">Loading your farms...</p>
        )}

        {farms.loaded && !farms.error && farms.list.length === 0 && (
            <section className="empty-state">
              <h2>No farm available</h2>
              <p>You need to create a farm before registering a solar installation.</p>
            </section>
        )}

        {showForm && (
            <section className="solar-card solar-form-card" aria-labelledby="solar-form-title">
              <div className="solar-form-heading">
                <div>
                  <h2 id="solar-form-title">Register a solar installation</h2>
                  <p className="field-hint">
                    Enter the installation identifier and select the farm it belongs to.
                  </p>
                </div>
              </div>

              {formError && (
                  <p className="page-error" role="alert">
                    {formError}
                  </p>
              )}

              <form onSubmit={handleSubmit} noValidate>
                <div className="solar-form-grid">
                  <div className="solar-form-field">
                    <label htmlFor="solar-installation-id">Installation ID</label>
                    <input
                        id="solar-installation-id"
                        name="installationId"
                        type="text"
                        value={form.installationId}
                        onChange={handleFormChange}
                        maxLength={120}
                        placeholder="e.g. SOLAR-INSTALLATION-001"
                        required
                        aria-invalid={Boolean(formErrors.installationId)}
                        aria-describedby={
                          formErrors.installationId
                              ? "solar-installation-id-error"
                              : undefined
                        }
                    />
                    {formErrors.installationId && (
                        <p className="field-error" id="solar-installation-id-error">
                          {formErrors.installationId}
                        </p>
                    )}
                  </div>

                  <div className="solar-form-field">
                    <label htmlFor="solar-farm-id">Associated farm</label>
                    <select
                        id="solar-farm-id"
                        name="farmId"
                        value={form.farmId}
                        onChange={handleFormChange}
                        required
                        aria-invalid={Boolean(formErrors.farmId)}
                        aria-describedby={
                          formErrors.farmId ? "solar-farm-id-error" : undefined
                        }
                    >
                      <option value="">Select a farm</option>
                      {farms.list.map((farm) => (
                          <option key={farm.id} value={String(farm.id)}>
                            {farm.name} (#{farm.id})
                          </option>
                      ))}
                    </select>
                    {formErrors.farmId && (
                        <p className="field-error" id="solar-farm-id-error">
                          {formErrors.farmId}
                        </p>
                    )}
                  </div>
                </div>

                <div className="solar-form-actions">
                  <button
                      type="button"
                      className="solar-button"
                      onClick={cancelForm}
                      disabled={saving}
                  >
                    Cancel
                  </button>

                  <button
                      type="submit"
                      className="solar-button solar-submit-button"
                      disabled={saving || !farms.loaded || farms.list.length === 0}
                  >
                    {saving ? "Registering..." : "Register installation"}
                  </button>
                </div>
              </form>
            </section>
        )}

        {installations.loaded &&
            !installations.error &&
            installations.list.length === 0 && (
                <section className="empty-state">
                  <h2>No solar installation yet</h2>
                  <p>No solar installation is linked to your farms yet.</p>
                  {farms.list.length > 0 && !showForm && (
                      <button
                          type="button"
                          className="solar-button solar-submit-button"
                          onClick={openForm}
                      >
                        Register your first installation
                      </button>
                  )}
                </section>
            )}

        {installations.list.length > 0 && (
            <>
              <label className="solar-installation">
                Installation
                <select
                    value={installationId ?? ""}
                    onChange={(event) =>
                        setSelectedInstallationId(event.target.value)
                    }
                >
                  {installations.list.map((installation) => (
                      <option
                          key={installation.installationId}
                          value={installation.installationId}
                      >
                        {installation.installationId} — farm #{installation.farmId}
                      </option>
                  ))}
                </select>
              </label>

              {current.error && (
                  <p className="page-error" role="alert">
                    {current.error}
                  </p>
              )}

              {loading && !production && !current.noData && (
                  <p className="page-status">Loading production...</p>
              )}

              {current.noData && (
                  <section className="empty-state">
                    <h2>No solar data yet</h2>
                    <p>
                      Measurements will appear after this installation sends its first solar reading.
                    </p>
                  </section>
              )}

              {production && (
                  <>
                    <div className="solar-grid">
                      <SolarProductionCard production={production} />
                      {availability && (
                          <SolarAvailabilityCard availability={availability} />
                      )}
                    </div>

                    <section
                        className="solar-card"
                        aria-labelledby="solar-history-title"
                    >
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

                      <p className="field-hint">
                        Simulated time: the period is counted back from the latest
                        measurement.
                      </p>

                      {periodResult.error && (
                          <p className="page-error" role="alert">
                            {periodResult.error}
                          </p>
                      )}

                      {periodLoading && !history && (
                          <p className="page-status">Loading history...</p>
                      )}

                      {history && powerPoints.length === 0 && (
                          <p className="empty-state">No measurements in this period.</p>
                      )}

                      {history?.truncated && (
                          <p className="field-hint">
                            {history.measurements.length.toLocaleString("en-GB")} of{" "}
                            {Number(history.totalElements).toLocaleString("en-GB")}{" "}
                            measurements shown (most recent).
                          </p>
                      )}

                      {powerPoints.length > 0 && (
                          <>
                            <SolarProductionChart
                                points={powerPoints}
                                unit={powerUnit}
                            />
                            <SolarHistoryTable
                                key={periodKey}
                                measurements={history.measurements}
                            />
                          </>
                      )}
                    </section>
                  </>
              )}
            </>
        )}
      </main>
  );
}

export default SolarEnergy;