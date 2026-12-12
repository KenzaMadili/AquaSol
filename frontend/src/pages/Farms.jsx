
import { useEffect, useState } from "react";
import { Link } from "react-router";
import { createFarm, getFarms } from "../services/farmApi";
import { getParcels } from "../services/parcelApi";
import { getSoilMoisture } from "../services/soilApi";
import { ArrowIcon, PinIcon, SproutIcon } from "../components/dashboard/icons";
import MiniFarm from "../components/MiniFarm";
import { formatArea } from "../utils/format";
import { SkeletonCards } from "../components/ui/Skeleton";
import "./Farms.css";

const INITIAL_FORM = {
  name: "",
  location: "",
  areaHectares: "",
};

// Occupation de la ferme et état du sol, d'après ses parcelles.
function FarmUsage({ farm, details }) {
  if (!details || details.parcelCount === null) return null;
  const total = Number(farm.areaHectares) || 0;
  const used = Math.round((details.usedArea ?? 0) * 100) / 100;
  const percent = total > 0 ? Math.min(100, (used / total) * 100) : 0;
  return (
      <div className="farm-usage">
        <div className="farm-usage-row">
          <span>{details.parcelCount} parcel{details.parcelCount === 1 ? "" : "s"}</span>
          <span>{formatArea(used)} used</span>
        </div>
        <div className="farm-usage-bar" aria-hidden="true"><span style={{ width: `${percent}%` }} /></div>
        {details.dryCount > 0 && (
            <span className="farm-soil is-dry">
              {details.dryCount} parcel{details.dryCount > 1 ? "s" : ""} need{details.dryCount > 1 ? "" : "s"} water
            </span>
        )}
        {details.dryCount === 0 && details.parcelCount > 0 && <span className="farm-soil">Soil OK</span>}
      </div>
  );
}

function Farms() {
  const [farms, setFarms] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const [showForm, setShowForm] = useState(false);
  const [form, setForm] = useState(INITIAL_FORM);
  const [formErrors, setFormErrors] = useState({});
  const [formError, setFormError] = useState("");
  const [saving, setSaving] = useState(false);
  const [notice, setNotice] = useState("");
  // Résumé par ferme (parcelles, surface utilisée, sol) : chargé à part, une erreur n'empêche pas la liste.
  const [details, setDetails] = useState({});

  useEffect(() => {
    let ignore = false;

    getFarms()
        .then((data) => {
          if (!ignore) setFarms(data ?? []);
        })
        .catch((err) => {
          if (!ignore) setError(err.message || "Unable to load your farms.");
        })
        .finally(() => {
          if (!ignore) setLoading(false);
        });

    return () => {
      ignore = true;
    };
  }, []);

  const farmIds = farms.map((farm) => farm.id).join(",");

  useEffect(() => {
    if (!farmIds) return undefined;
    const request = { active: true }; // objet muté au nettoyage (pas de variable réassignée)
    const ids = farmIds.split(",");
    Promise.all(ids.map((id) => Promise.allSettled([getParcels(id), getSoilMoisture(id)])))
        .then((results) => {
          if (!request.active) return;
          const next = {};
          results.forEach(([parcels, soil], index) => {
            const list = parcels.status === "fulfilled" ? parcels.value ?? [] : null;
            const readings = soil.status === "fulfilled" ? soil.value ?? [] : null;
            next[ids[index]] = {
              parcelCount: list ? list.length : null,
              usedArea: list ? list.reduce((sum, parcel) => sum + Number(parcel.areaHectares || 0), 0) : null,
              dryCount: readings ? readings.filter((reading) => reading.status === "DRY").length : null,
            };
          });
          setDetails(next);
        });
    return () => {
      request.active = false;
    };
  }, [farmIds]);

  const totalArea = farms.reduce((sum, farm) => sum + Number(farm.areaHectares || 0), 0);
  const totalParcels = Object.values(details).reduce((sum, item) => sum + (item.parcelCount ?? 0), 0);

  function handleChange(event) {
    const { name, value } = event.target;

    setForm((current) => ({
      ...current,
      [name]: value,
    }));

    setFormErrors((current) => ({
      ...current,
      [name]: "",
    }));

    setFormError("");
    setNotice("");
  }

  function validateForm() {
    const errors = {};
    const area = Number(form.areaHectares);

    if (!form.name.trim()) {
      errors.name = "Farm name is required.";
    } else if (form.name.trim().length > 100) {
      errors.name = "Farm name must not exceed 100 characters.";
    }

    if (!form.location.trim()) {
      errors.location = "Location is required.";
    } else if (form.location.trim().length > 255) {
      errors.location = "Location must not exceed 255 characters.";
    }

    if (form.areaHectares === "") {
      errors.areaHectares = "Farm area is required.";
    } else if (!Number.isFinite(area) || area <= 0) {
      errors.areaHectares = "Farm area must be greater than zero.";
    } else if (!/^\d+(\.\d{1,2})?$/.test(form.areaHectares.trim())) {
      errors.areaHectares = "Use at most two decimal places.";
    }

    return errors;
  }

  async function handleSubmit(event) {
    event.preventDefault();

    setNotice("");
    setFormError("");

    const validationErrors = validateForm();
    setFormErrors(validationErrors);

    if (Object.keys(validationErrors).length > 0) {
      return;
    }

    setSaving(true);

    try {
      const createdFarm = await createFarm(form);

      setFarms((current) => [
        createdFarm,
        ...current.filter((farm) => farm.id !== createdFarm.id),
      ]);

      setForm(INITIAL_FORM);
      setFormErrors({});
      setShowForm(false);
      setNotice("Farm created successfully.");
    } catch (err) {
      setFormError(err.message || "Unable to create the farm.");

      if (err.details && typeof err.details === "object") {
        setFormErrors(err.details);
      }
    } finally {
      setSaving(false);
    }
  }

  function cancelCreation() {
    if (saving) return;

    setShowForm(false);
    setForm(INITIAL_FORM);
    setFormErrors({});
    setFormError("");
  }

  return (
      <main className="page-content farms-page">
        <section className="page-hero farms-hero" aria-label="My farms overview">
          <div>
            <h1>My farms</h1>
            {farms.length > 0 && (
                <p className="page-hero-chips farms-hero-stats">
                  <span>{farms.length} farm{farms.length > 1 ? "s" : ""}</span>
                  <span>{formatArea(Math.round(totalArea * 100) / 100)} in total</span>
                  {totalParcels > 0 && <span>{totalParcels} parcel{totalParcels > 1 ? "s" : ""}</span>}
                </p>
            )}
          </div>
          {!showForm && (
              <button
                  type="button"
                  className="page-hero-button"
                  onClick={() => {
                    setShowForm(true);
                    setNotice("");
                    setError("");
                  }}
              >
                + Create farm
              </button>
          )}
        </section>

        {loading && <SkeletonCards label="Loading your farms..." role="status" count={2} />}

        {error && (
            <div className="page-error" role="alert">
              {error}
            </div>
        )}

        {notice && (
            <div className="page-success" role="status">
              {notice}
            </div>
        )}

        {showForm && (
            <section className="farm-form-card" aria-labelledby="create-farm-title">
              <div className="farm-form-header">
                <div>
                  <h2 id="create-farm-title">Create a new farm</h2>
                  <p>Enter the information about your agricultural farm.</p>
                </div>
              </div>

              {formError && (
                  <div className="page-error form-message" role="alert">
                    {formError}
                  </div>
              )}

              <form onSubmit={handleSubmit} noValidate>
                <div className="farm-form-grid">
                  <div className="form-field">
                    <label htmlFor="farm-name">Farm name</label>
                    <input
                        id="farm-name"
                        name="name"
                        type="text"
                        value={form.name}
                        onChange={handleChange}
                        maxLength={100}
                        required
                        aria-invalid={Boolean(formErrors.name)}
                        aria-describedby={formErrors.name ? "farm-name-error" : undefined}
                        placeholder="e.g. AquaSol Demo Farm"
                    />
                    {formErrors.name && (
                        <p className="field-error" id="farm-name-error">
                          {formErrors.name}
                        </p>
                    )}
                  </div>

                  <div className="form-field">
                    <label htmlFor="farm-location">Location</label>
                    <input
                        id="farm-location"
                        name="location"
                        type="text"
                        value={form.location}
                        onChange={handleChange}
                        maxLength={255}
                        required
                        aria-invalid={Boolean(formErrors.location)}
                        aria-describedby={formErrors.location ? "farm-location-error" : undefined}
                        placeholder="e.g. Marrakech"
                    />
                    {formErrors.location && (
                        <p className="field-error" id="farm-location-error">
                          {formErrors.location}
                        </p>
                    )}
                  </div>

                  <div className="form-field">
                    <label htmlFor="farm-area">Total area (hectares)</label>
                    <input
                        id="farm-area"
                        name="areaHectares"
                        type="number"
                        value={form.areaHectares}
                        onChange={handleChange}
                        min="0.01"
                        step="0.01"
                        required
                        aria-invalid={Boolean(formErrors.areaHectares)}
                        aria-describedby={formErrors.areaHectares ? "farm-area-error" : undefined}
                        placeholder="e.g. 10"
                    />
                    {formErrors.areaHectares && (
                        <p className="field-error" id="farm-area-error">
                          {formErrors.areaHectares}
                        </p>
                    )}
                  </div>
                </div>

                <div className="farm-form-actions">
                  <button
                      type="button"
                      className="secondary-button"
                      onClick={cancelCreation}
                      disabled={saving}
                  >
                    Cancel
                  </button>

                  <button
                      type="submit"
                      className="primary-button"
                      disabled={saving}
                  >
                    {saving ? "Creating..." : "Create farm"}
                  </button>
                </div>
              </form>
            </section>
        )}

        {!loading && !error && farms.length === 0 && !showForm && (
            <div className="empty-state">
              <h2>No farm yet</h2>
              <p>Your farms will appear here once they have been created.</p>
              <button
                  type="button"
                  className="primary-button"
                  onClick={() => setShowForm(true)}
              >
                Create your first farm
              </button>
            </div>
        )}

        {farms.length > 0 && (
            <ul className="farm-grid">
              {farms.map((farm) => (
                  <li key={farm.id}>
                    <Link to={`/farms/${farm.id}`} className="farm-card">
                      <MiniFarm
                        parcelCount={details[farm.id]?.parcelCount}
                        dryCount={details[farm.id]?.dryCount}
                        usedShare={Number(farm.areaHectares) > 0 ? (details[farm.id]?.usedArea ?? 0) / Number(farm.areaHectares) : undefined}
                      />
                      <div className="farm-card-top">
                        <span className="farm-card-icon"><SproutIcon /></span>
                        <h2>{farm.name}</h2>
                      </div>
                      <p className="farm-location">
                        <PinIcon /> {farm.location}
                      </p>
                      <p className="farm-area">
                        {formatArea(farm.areaHectares)}
                      </p>
                      <FarmUsage farm={farm} details={details[farm.id]} />
                      <span className="farm-link">Open farm <ArrowIcon /></span>
                    </Link>
                  </li>
              ))}
            </ul>
        )}
      </main>
  );
}

export default Farms;