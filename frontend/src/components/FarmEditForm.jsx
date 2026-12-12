
import { useState } from "react";
import { updateFarm } from "../services/farmApi";

const AREA_PATTERN = /^\d{1,10}(\.\d{1,2})?$/;

function normalizeArea(value) {
    return value.trim().replace(",", ".");
}

function validate({ name, location, area }) {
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
    } else if (
        !AREA_PATTERN.test(normalized) ||
        Number(normalized) <= 0
    ) {
        errors.areaHectares =
            "Area must be positive, with at most 2 decimals.";
    }

    return errors;
}

function FarmEditForm({ farm, onSaved, onCancel }) {
    const [name, setName] = useState(farm.name ?? "");
    const [location, setLocation] = useState(farm.location ?? "");
    const [area, setArea] = useState(String(farm.areaHectares ?? ""));

    const [fieldErrors, setFieldErrors] = useState({});
    const [error, setError] = useState("");
    const [saving, setSaving] = useState(false);

    async function handleSubmit(event) {
        event.preventDefault();
        setError("");

        const errors = validate({ name, location, area });
        setFieldErrors(errors);

        if (Object.keys(errors).length > 0) return;

        setSaving(true);

        try {
            const saved = await updateFarm(farm.id, {
                name,
                location,
                areaHectares: normalizeArea(area),
            });

            onSaved(saved);
        } catch (err) {
            setFieldErrors(err.details ?? {});
            setError(err.message || "Unable to update the farm.");
        } finally {
            setSaving(false);
        }
    }

    return (
        <form
            className="farm-edit-form"
            onSubmit={handleSubmit}
            noValidate
            aria-labelledby="farm-edit-title"
        >
            <h2 id="farm-edit-title">Edit farm information</h2>

            <div className="farm-edit-grid">
                <div className="form-field">
                    <label htmlFor="farm-edit-name">Farm name</label>
                    <input
                        id="farm-edit-name"
                        type="text"
                        value={name}
                        onChange={(event) => setName(event.target.value)}
                        maxLength={100}
                        disabled={saving}
                        aria-invalid={Boolean(fieldErrors.name)}
                    />
                    {fieldErrors.name && (
                        <p className="field-error">{fieldErrors.name}</p>
                    )}
                </div>

                <div className="form-field">
                    <label htmlFor="farm-edit-location">Location</label>
                    <input
                        id="farm-edit-location"
                        type="text"
                        value={location}
                        onChange={(event) => setLocation(event.target.value)}
                        maxLength={255}
                        disabled={saving}
                        aria-invalid={Boolean(fieldErrors.location)}
                    />
                    {fieldErrors.location && (
                        <p className="field-error">{fieldErrors.location}</p>
                    )}
                </div>

                <div className="form-field">
                    <label htmlFor="farm-edit-area">Area (hectares)</label>
                    <input
                        id="farm-edit-area"
                        type="text"
                        inputMode="decimal"
                        value={area}
                        onChange={(event) => setArea(event.target.value)}
                        disabled={saving}
                        aria-invalid={Boolean(fieldErrors.areaHectares)}
                    />
                    {fieldErrors.areaHectares && (
                        <p className="field-error">
                            {fieldErrors.areaHectares}
                        </p>
                    )}
                </div>
            </div>

            {error && (
                <div className="page-error form-message" role="alert">
                    {error}
                </div>
            )}

            <div className="form-actions">
                <button
                    type="button"
                    className="secondary-button"
                    onClick={onCancel}
                    disabled={saving}
                >
                    Cancel
                </button>

                <button
                    type="submit"
                    className="primary-button"
                    disabled={saving}
                >
                    {saving ? "Saving..." : "Save changes"}
                </button>
            </div>
        </form>
    );
}

export default FarmEditForm;