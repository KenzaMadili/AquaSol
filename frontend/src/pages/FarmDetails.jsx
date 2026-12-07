
import { useEffect, useRef, useState } from "react";
import { Link, useParams } from "react-router";
import { getFarm } from "../services/farmApi";
import { deleteParcel, getParcels } from "../services/parcelApi";
import { getSoilMoisture } from "../services/soilApi";
import { DropIcon, PinIcon, SproutIcon } from "../components/dashboard/icons";
import ParcelCrops from "../components/ParcelCrops";
import ParcelForm from "../components/ParcelForm";
import FarmEditForm from "../components/FarmEditForm";
import ConfirmDialog from "../components/ConfirmDialog";
import MiniFarm from "../components/MiniFarm";
import { formatArea } from "../utils/format";
import { SkeletonCards } from "../components/ui/Skeleton";
import "./FarmDetails.css";

function roundArea(value) {
  return Math.round(value * 100) / 100;
}

// Humidité du sol d'une parcelle : orange si elle est sous le seuil de la recommandation.
function SoilBadge({ reading }) {
  if (!reading || reading.moisturePercent === null || reading.moisturePercent === undefined) return null;
  const dry = reading.status === "DRY";
  return (
      <span className={`soil-badge ${dry ? "is-dry" : ""}`} title={reading.thresholdPercent != null ? `Too dry below ${reading.thresholdPercent} %` : undefined}>
        <DropIcon /> {reading.moisturePercent} %{dry ? " · needs water" : ""}
      </span>
  );
}

function FarmDetails() {
  const { farmId } = useParams();

  const [farm, setFarm] = useState(null);
  const [parcels, setParcels] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const [editingFarm, setEditingFarm] = useState(false);
  const [editing, setEditing] = useState(null);
  // Le formulaire s'ouvre au-dessus de la liste : on le fait défiler à l'écran (sinon « Edit » semble ne rien faire).
  const formRef = useRef(null);
  const [deleting, setDeleting] = useState(null);
  const [deleteBusy, setDeleteBusy] = useState(false);
  const [deleteError, setDeleteError] = useState("");
  const [notice, setNotice] = useState("");
  const [soil, setSoil] = useState({});
  // Incrémenté quand une culture change : le seuil de sol dépend de la culture, on recharge l'humidité.
  const [soilKey, setSoilKey] = useState(0);

  useEffect(() => {
    let ignore = false;

    Promise.all([getFarm(farmId), getParcels(farmId)])
        .then(([farmData, parcelData]) => {
          if (ignore) return;
          setFarm(farmData);
          setParcels(parcelData ?? []);
        })
        .catch((err) => {
          if (ignore) return;
          setError(
              err.status === 404
                  ? "This farm does not exist or does not belong to you."
                  : err.message || "Unable to load this farm.",
          );
        })
        .finally(() => {
          if (!ignore) setLoading(false);
        });

    return () => {
      ignore = true;
    };
  }, [farmId]);

  // Humidité du sol de chaque parcelle (facultatif : en cas d'échec, la page reste utilisable).
  useEffect(() => {
    let ignore = false;
    getSoilMoisture(farmId)
        .then((items) => {
          if (!ignore) setSoil(Object.fromEntries((items ?? []).map((item) => [item.parcelId, item])));
        })
        .catch(() => {});
    return () => {
      ignore = true;
    };
  }, [farmId, soilKey]);

  const usedArea = roundArea(
      parcels.reduce(
          (sum, parcel) => sum + Number(parcel.areaHectares),
          0,
      ),
  );

  const freeArea = farm
      ? Math.max(
          roundArea(Number(farm.areaHectares) - usedArea),
          0,
      )
      : 0;

  const maxAreaForForm =
      editing && editing !== "new"
          ? roundArea(freeArea + Number(editing.areaHectares))
          : freeArea;

  // Farm management
  const startFarmEdit = () => {
    setNotice("");
    setEditingFarm(true);
  };

  const handleFarmSaved = (savedFarm) => {
    setFarm(savedFarm);
    setEditingFarm(false);
    setNotice("Farm information updated.");
  };

  useEffect(() => {
    if (editing) formRef.current?.scrollIntoView?.({ behavior: "smooth", block: "center" });
  }, [editing]);

  // Parcel management
  const startCreate = () => {
    setNotice("");
    setEditing("new");
  };

  const startEdit = (parcel) => {
    setNotice("");
    setEditing(parcel);
  };

  const handleSaved = (saved, isEdit) => {
    setParcels((current) =>
        isEdit
            ? current.map((parcel) =>
                parcel.id === saved.id ? saved : parcel,
            )
            : [...current, saved],
    );

    setEditing(null);
    setNotice(isEdit ? "Parcel updated." : "Parcel created.");
  };

  const askDelete = (parcel) => {
    setNotice("");
    setDeleteError("");
    setDeleting(parcel);
  };

  const cancelDelete = () => {
    setDeleting(null);
    setDeleteError("");
  };

  const confirmDelete = async () => {
    setDeleteBusy(true);
    setDeleteError("");

    try {
      await deleteParcel(farm.id, deleting.id);

      setParcels((current) =>
          current.filter((parcel) => parcel.id !== deleting.id),
      );

      setNotice(`Parcel "${deleting.name}" deleted.`);
      setDeleting(null);
    } catch (err) {
      setDeleteError(
          err.message || "Unable to delete the parcel.",
      );
    } finally {
      setDeleteBusy(false);
    }
  };

  return (
      <main className="page-content farm-page">
        <Link to="/farms" className="back-link">
          ← Back to my farms
        </Link>

        {loading && <SkeletonCards label="Loading farm..." role="status" variant="stack" count={2} />}

        {error && (
            <div className="page-error" role="alert">
              {error}
            </div>
        )}

        {farm && (
            <>
              <section className="page-hero farm-hero" aria-label="Farm overview">
                <div className="farm-hero-text">
                  <h1>{farm.name}</h1>
                  <p className="farm-hero-place"><PinIcon /> {farm.location}</p>
                </div>
                <button
                    type="button"
                    className="ui-button ui-button--glass farm-hero-button"
                    onClick={startFarmEdit}
                    disabled={editingFarm || editing !== null}
                >
                  Edit farm
                </button>
                <div className="farm-hero-area">
                  <div className="farm-area-bar" aria-hidden="true">
                    <span style={{ width: `${farm.areaHectares > 0 ? Math.min(100, (usedArea / Number(farm.areaHectares)) * 100) : 0}%` }} />
                  </div>
                  <dl className="farm-summary">
                    <div>
                      <dt>Total area</dt>
                      <dd>{formatArea(farm.areaHectares)}</dd>
                    </div>
                    <div>
                      <dt>Used by parcels</dt>
                      <dd>{formatArea(usedArea)}</dd>
                    </div>
                    <div>
                      <dt>Available</dt>
                      <dd>{formatArea(freeArea)}</dd>
                    </div>
                  </dl>
                </div>
                <div className="farm-hero-scene">
                  <MiniFarm
                      variant="hero"
                      parcelCount={parcels.length}
                      dryCount={parcels.filter((parcel) => soil[parcel.id]?.status === "DRY").length}
                      usedShare={Number(farm.areaHectares) > 0 ? usedArea / Number(farm.areaHectares) : undefined}
                  />
                </div>
              </section>

              {editingFarm && (
                  <div className="farm-edit-card">
                    <FarmEditForm
                        key={farm.id}
                        farm={farm}
                        onSaved={handleFarmSaved}
                        onCancel={() => setEditingFarm(false)}
                    />
                  </div>
              )}

              {notice && (
                  <div className="page-success" role="status">
                    {notice}
                  </div>
              )}

              <section
                  className="parcels-section"
                  aria-labelledby="parcels-title"
              >
                <div className="section-header">
                  <h2 id="parcels-title">Parcels</h2>

                  <button
                      type="button"
                      className="primary-button"
                      onClick={startCreate}
                      disabled={
                          editing !== null ||
                          editingFarm ||
                          freeArea <= 0
                      }
                  >
                    <span aria-hidden="true">+&nbsp;</span>Add parcel
                  </button>
                </div>

                {freeArea <= 0 && (
                    <p className="field-hint section-hint">
                      The whole farm area is already used by parcels.
                      Reduce or delete a parcel to add a new one.
                    </p>
                )}

                {editing && (
                    <div className="parcel-form-card" ref={formRef}>
                      <ParcelForm
                          key={editing === "new" ? "new" : editing.id}
                          farmId={farm.id}
                          parcel={editing === "new" ? null : editing}
                          maxArea={maxAreaForForm}
                          onSaved={handleSaved}
                          onCancel={() => setEditing(null)}
                      />
                    </div>
                )}

                {parcels.length === 0 ? (
                    <div className="empty-state">
                      <h3>No parcel yet</h3>
                      <p>
                        Add a first parcel to start managing this farm.
                      </p>
                    </div>
                ) : (
                    <ul className="parcel-list">
                      {parcels.map((parcel) => (
                          <li key={parcel.id} className="parcel-card">
                            <div className="parcel-main">
                              <span className="parcel-icon"><SproutIcon /></span>
                              <div>
                                <h3>{parcel.name}</h3>
                                <p className="parcel-meta">
                                  {/* la ville de la parcelle n'est utile que si elle diffère de celle de la ferme */}
                                  {parcel.location && parcel.location !== farm.location ? `${parcel.location} · ` : ""}
                                  {formatArea(parcel.areaHectares)}
                                </p>
                              </div>
                              <SoilBadge reading={soil[parcel.id]} />
                            </div>

                            <ParcelCrops
                                farmId={farm.id}
                                parcelId={parcel.id}
                                onChanged={() => setSoilKey((key) => key + 1)}
                            />

                            <div className="parcel-actions">
                              <Link
                                  className="irrigate-button"
                                  to={`/irrigation?farmId=${farm.id}&parcelId=${parcel.id}`}
                                  aria-label={`Irrigate ${parcel.name}`}
                              >
                                <DropIcon /> Irrigate
                              </Link>
                              <button
                                  type="button"
                                  className="secondary-button"
                                  onClick={() => startEdit(parcel)}
                                  disabled={
                                      editing !== null || editingFarm
                                  }
                                  aria-label={`Edit ${parcel.name}`}
                              >
                                Edit
                              </button>

                              <button
                                  type="button"
                                  className="danger-outline-button"
                                  onClick={() => askDelete(parcel)}
                                  disabled={
                                      editing !== null || editingFarm
                                  }
                                  aria-label={`Delete ${parcel.name}`}
                              >
                                Delete
                              </button>
                            </div>
                          </li>
                      ))}
                    </ul>
                )}
              </section>
            </>
        )}

        {deleting && (
            <ConfirmDialog
                title="Delete this parcel?"
                message={`"${deleting.name}" (${formatArea(
                    deleting.areaHectares,
                )}) will be permanently deleted. This action cannot be undone.`}
                busy={deleteBusy}
                error={deleteError}
                onConfirm={confirmDelete}
                onCancel={cancelDelete}
            />
        )}
      </main>
  );
}

export default FarmDetails;