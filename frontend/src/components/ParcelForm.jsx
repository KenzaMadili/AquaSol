import { useState } from "react";
import { createParcel, updateParcel } from "../services/parcelApi";
import { formatArea } from "../utils/format";

// Same rules as ParcelRequest in the Farm Service: positive, 10 digits, 2 decimals max
const AREA_PATTERN = /^\d{1,10}(\.\d{1,2})?$/;

function normalizeArea(value) {
  return value.trim().replace(",", ".");
}

function validate({ name, location, area }, maxArea) {
  const errors = {};

  if (!name.trim()) {
    errors.name = "Name is required.";
  } else if (name.trim().length > 100) {
    errors.name = "Name must not exceed 100 characters.";
  }

  if (!location.trim()) {
    errors.location = "Location is required.";
  } else if (location.trim().length > 255) {
    errors.location = "Location must not exceed 255 characters.";
  }

  const normalized = normalizeArea(area);
  if (!normalized) {
    errors.areaHectares = "Area is required.";
  } else if (!AREA_PATTERN.test(normalized) || Number(normalized) <= 0) {
    errors.areaHectares = "Area must be a positive number with at most 2 decimals.";
  } else if (Number(normalized) > maxArea) {
    errors.areaHectares = `Area cannot exceed the available ${formatArea(maxArea)}.`;
  }

  return errors;
}

function Field({ id, label, error, hint, children }) {
  return (
    <div className="form-field">
      <label htmlFor={id}>{label}</label>
      {children}
      {error ? (
        <p id={`${id}-error`} className="field-error">
          {error}
        </p>
      ) : (
        hint && (
          <p id={`${id}-hint`} className="field-hint">
            {hint}
          </p>
        )
      )}
    </div>
  );
}

function describedBy(id, error, hint) {
  if (error) return `${id}-error`;
  if (hint) return `${id}-hint`;
  return undefined;
}

function ParcelForm({ farmId, parcel, maxArea, onSaved, onCancel }) {
  const isEdit = Boolean(parcel);
  const [name, setName] = useState(parcel?.name ?? "");
  const [location, setLocation] = useState(parcel?.location ?? "");
  const [area, setArea] = useState(parcel ? String(parcel.areaHectares) : "");
  const [fieldErrors, setFieldErrors] = useState({});
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);

  const areaHint = `Available: ${formatArea(maxArea)}`;

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError("");

    const errors = validate({ name, location, area }, maxArea);
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) return;

    const body = {
      name: name.trim(),
      location: location.trim(),
      areaHectares: Number(normalizeArea(area)),
    };

    setSaving(true);
    try {
      const saved = isEdit
        ? await updateParcel(farmId, parcel.id, body)
        : await createParcel(farmId, body);
      onSaved(saved, isEdit);
    } catch (err) {
      setFieldErrors(err.details ?? {});
      setError(err.message || "Unable to save the parcel.");
    } finally {
      setSaving(false);
    }
  };

  return (
    <form className="parcel-form" onSubmit={handleSubmit} noValidate aria-labelledby="parcel-form-title">
      <h3 id="parcel-form-title">{isEdit ? `Edit ${parcel.name}` : "New parcel"}</h3>

      <div className="form-row">
        <Field id="parcel-name" label="Parcel name" error={fieldErrors.name}>
          <input
            id="parcel-name"
            value={name}
            onChange={(e) => setName(e.target.value)}
            maxLength={100}
            aria-invalid={fieldErrors.name ? true : undefined}
            aria-describedby={describedBy("parcel-name", fieldErrors.name)}
          />
        </Field>

        <Field id="parcel-location" label="Location" error={fieldErrors.location}>
          <input
            id="parcel-location"
            value={location}
            onChange={(e) => setLocation(e.target.value)}
            maxLength={255}
            aria-invalid={fieldErrors.location ? true : undefined}
            aria-describedby={describedBy("parcel-location", fieldErrors.location)}
          />
        </Field>

        <Field id="parcel-area" label="Area (hectares)" error={fieldErrors.areaHectares} hint={areaHint}>
          <input
            id="parcel-area"
            inputMode="decimal"
            value={area}
            onChange={(e) => setArea(e.target.value)}
            aria-invalid={fieldErrors.areaHectares ? true : undefined}
            aria-describedby={describedBy("parcel-area", fieldErrors.areaHectares, areaHint)}
          />
        </Field>
      </div>

      {error && (
        <div className="page-error form-message" role="alert">
          {error}
        </div>
      )}

      <div className="form-actions">
        <button type="button" className="secondary-button" onClick={onCancel} disabled={saving}>
          Cancel
        </button>
        <button type="submit" className="primary-button" disabled={saving}>
          {saving ? "Saving..." : isEdit ? "Save changes" : "Create parcel"}
        </button>
      </div>
    </form>
  );
}

export default ParcelForm;