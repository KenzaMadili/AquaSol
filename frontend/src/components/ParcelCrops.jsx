
import { useCallback, useEffect, useState } from "react";
import {
  createParcelCrop,
  getParcelCrops,
  updateParcelCrop,
} from "../services/parcelApi";
import { formatDay } from "../utils/format";
import { SkeletonBlock } from "./ui/Skeleton";

function ParcelCrops({ farmId, parcelId, onChanged }) {
  const [crops, setCrops] = useState(null);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [formError, setFormError] = useState("");
  const [editingCrop, setEditingCrop] = useState(null);
  const [showForm, setShowForm] = useState(false);
  const [cropName, setCropName] = useState("");
  const [plantingDate, setPlantingDate] = useState("");
  const [expectedHarvestDate, setExpectedHarvestDate] = useState("");
  const [saving, setSaving] = useState(false);

  const loadCrops = useCallback(async () => {
    try {
      const data = await getParcelCrops(farmId, parcelId);
      setCrops(data ?? []);
      setError("");
    } catch (err) {
      setError(err.message || "Unable to load crops.");
    }
  }, [farmId, parcelId]);

  useEffect(() => {
    let ignore = false;

    getParcelCrops(farmId, parcelId)
      .then((data) => {
        if (!ignore) {
          setCrops(data ?? []);
          setError("");
        }
      })
      .catch((err) => {
        if (!ignore) {
          setError(err.message || "Unable to load crops.");
        }
      });

    return () => {
      ignore = true;
    };
  }, [farmId, parcelId]);

  function resetForm() {
    setShowForm(false);
    setEditingCrop(null);
    setCropName("");
    setPlantingDate("");
    setExpectedHarvestDate("");
    setFormError("");
  }

  function startCreate() {
    setNotice("");
    setFormError("");
    setEditingCrop(null);
    setCropName("");
    setPlantingDate("");
    setExpectedHarvestDate("");
    setShowForm(true);
  }

  function startEdit(crop) {
    setNotice("");
    setFormError("");
    setEditingCrop(crop);
    setCropName(crop.cropName ?? "");
    setPlantingDate(crop.plantingDate ?? "");
    setExpectedHarvestDate(crop.expectedHarvestDate ?? "");
    setShowForm(true);
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setFormError("");
    setNotice("");

    if (!cropName.trim()) {
      setFormError("Crop name is required.");
      return;
    }

    if (!plantingDate) {
      setFormError("Planting date is required.");
      return;
    }

    if (
      expectedHarvestDate &&
      expectedHarvestDate <= plantingDate
    ) {
      setFormError(
        "Expected harvest date must be after planting date.",
      );
      return;
    }

    const payload = {
      cropName: cropName.trim(),
      plantingDate,
      expectedHarvestDate: expectedHarvestDate || null,
      ...(editingCrop ? { status: editingCrop.status } : {}),
    };

    setSaving(true);

    try {
      if (editingCrop) {
        await updateParcelCrop(
          farmId,
          parcelId,
          editingCrop.id,
          payload,
        );
        setNotice("Crop information updated.");
      } else {
        await createParcelCrop(farmId, parcelId, payload);
        setNotice("Crop added successfully.");
      }

      resetForm();
      await loadCrops();
      onChanged?.(); // le seuil de sol de la parcelle dépend de sa culture
    } catch (err) {
      setFormError(err.message || "Unable to save the crop.");
    } finally {
      setSaving(false);
    }
  }

  async function handleHarvest(crop) {
    setSaving(true);
    setNotice("");
    setFormError("");

    try {
      await updateParcelCrop(farmId, parcelId, crop.id, {
        cropName: crop.cropName,
        plantingDate: crop.plantingDate,
        expectedHarvestDate: crop.expectedHarvestDate ?? null,
        status: "HARVESTED",
      });

      setNotice(`${crop.cropName} marked as harvested.`);
      await loadCrops();
      onChanged?.(); // le seuil de sol de la parcelle dépend de sa culture
    } catch (err) {
      setFormError(err.message || "Unable to update crop status.");
    } finally {
      setSaving(false);
    }
  }

  if (error && crops === null) {
    return (
      <div className="parcel-crops">
        <p className="crop-note">{error}</p>
        <button
          type="button"
          className="secondary-button"
          onClick={loadCrops}
        >
          Retry
        </button>
      </div>
    );
  }

  if (crops === null) {
    return <SkeletonBlock label="Loading crops..." lines={2} className="crop-skeleton" />;
  }

  const activeCrop = crops.find((crop) => crop.status === "ACTIVE");
  const pastCrops = crops.filter(
    (crop) => crop.status === "HARVESTED",
  );

  return (
    <div className="parcel-crops">
      <div className="crop-section-header">
        <h4>Crops</h4>

        {!activeCrop && !showForm && (
          <button
            type="button"
            className="secondary-button"
            onClick={startCreate}
            disabled={saving}
          >
            + Add crop
          </button>
        )}
      </div>

      {notice && (
        <p className="crop-success" role="status">
          {notice}
        </p>
      )}

      {error && (
        <p className="field-error" role="alert">
          {error}
        </p>
      )}

      {formError && (
        <p className="field-error" role="alert">
          {formError}
        </p>
      )}

      {activeCrop ? (
        <div className="crop-item">
          <div>
            <span className="crop-badge">Growing</span>
            <strong>{activeCrop.cropName}</strong>
          </div>

          <p className="crop-date">
            Planted: {formatDay(activeCrop.plantingDate)}
          </p>

          <p className="crop-date">
            Expected harvest:{" "}
            {formatDay(activeCrop.expectedHarvestDate)}
          </p>

          <div className="crop-actions">
            <button
              type="button"
              className="secondary-button"
              onClick={() => startEdit(activeCrop)}
              disabled={saving || showForm}
            >
              Edit
            </button>

            <button
              type="button"
              className="secondary-button"
              onClick={() => handleHarvest(activeCrop)}
              disabled={saving || showForm}
            >
              {saving ? "Updating..." : "Mark as harvested"}
            </button>
          </div>
        </div>
      ) : (
        <p className="crop-note">No active crop.</p>
      )}

      {showForm && (
        <form
          className="crop-form"
          onSubmit={handleSubmit}
          noValidate
        >
          <h5>{editingCrop ? "Edit crop" : "Add a new crop"}</h5>

          <div className="crop-form-grid">
            <div className="form-field">
              <label htmlFor={`crop-name-${parcelId}`}>
                Crop name
              </label>
              <input
                id={`crop-name-${parcelId}`}
                type="text"
                value={cropName}
                onChange={(event) => setCropName(event.target.value)}
                maxLength={100}
                disabled={saving}
                required
              />
            </div>

            <div className="form-field">
              <label htmlFor={`crop-planting-${parcelId}`}>
                Planting date
              </label>
              <input
                id={`crop-planting-${parcelId}`}
                type="date"
                value={plantingDate}
                onChange={(event) => setPlantingDate(event.target.value)}
                disabled={saving}
                required
              />
            </div>

            <div className="form-field">
              <label htmlFor={`crop-harvest-${parcelId}`}>
                Expected harvest date
              </label>
              <input
                id={`crop-harvest-${parcelId}`}
                type="date"
                value={expectedHarvestDate}
                onChange={(event) =>
                  setExpectedHarvestDate(event.target.value)
                }
                min={plantingDate || undefined}
                disabled={saving}
              />
            </div>
          </div>

          <div className="form-actions">
            <button
              type="button"
              className="secondary-button"
              onClick={resetForm}
              disabled={saving}
            >
              Cancel
            </button>

            <button
              type="submit"
              className="primary-button"
              disabled={saving}
            >
              {saving
                ? "Saving..."
                : editingCrop
                  ? "Save changes"
                  : "Add crop"}
            </button>
          </div>
        </form>
      )}

      {pastCrops.length > 0 && (
        <div className="crop-history-section">
          <h5>Crop history</h5>

          {pastCrops.map((crop) => (
            <div className="crop-history-item" key={crop.id}>
              <div>
                <span className="crop-history-badge">Harvested</span>
                <strong>{crop.cropName}</strong>
              </div>

              <p className="crop-date">
                Planted: {formatDay(crop.plantingDate)}
              </p>

              <p className="crop-date">
                Expected harvest:{" "}
                {formatDay(crop.expectedHarvestDate)}
              </p>

              <button
                type="button"
                className="secondary-button"
                onClick={() => startEdit(crop)}
                disabled={saving || showForm}
              >
                Edit
              </button>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}

export default ParcelCrops;
