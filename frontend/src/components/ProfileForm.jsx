import { useState } from "react";
import { updateMyProfile } from "../services/api";

function ProfileForm({ profile, onUpdated }) {
  const [firstName, setFirstName] = useState(profile.firstName);
  const [lastName, setLastName] = useState(profile.lastName);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");

  const trimmedFirstName = firstName.trim();
  const trimmedLastName = lastName.trim();
  const unchanged =
    trimmedFirstName === profile.firstName && trimmedLastName === profile.lastName;

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError("");
    setSuccess("");

    if (!trimmedFirstName || !trimmedLastName) {
      setError("First name and last name are required.");
      return;
    }

    setSaving(true);
    try {
      const updated = await updateMyProfile(trimmedFirstName, trimmedLastName);
      onUpdated(updated);
      setSuccess("Your profile has been updated.");
    } catch (err) {
      setError(err.message || "Unable to update your profile.");
    } finally {
      setSaving(false);
    }
  };

  return (
    <form className="profile-form" onSubmit={handleSubmit} noValidate>
      <h2>Personal information</h2>
      <p className="form-hint">Your email address can only be changed by an administrator.</p>

      <div className="form-row">
        <div className="form-field">
          <label htmlFor="firstName">First name</label>
          <input
            id="firstName"
            value={firstName}
            onChange={(e) => setFirstName(e.target.value)}
            autoComplete="given-name"
          />
        </div>

        <div className="form-field">
          <label htmlFor="lastName">Last name</label>
          <input
            id="lastName"
            value={lastName}
            onChange={(e) => setLastName(e.target.value)}
            autoComplete="family-name"
          />
        </div>
      </div>

      {error && <div className="profile-error" role="alert">{error}</div>}
      {success && <div className="profile-success" role="status">{success}</div>}

      <button type="submit" className="primary-button" disabled={saving || unchanged}>
        {saving ? "Saving..." : "Save changes"}
      </button>
    </form>
  );
}

export default ProfileForm;