import { useState } from "react";
import { changeMyPassword } from "../services/api";

const MIN_PASSWORD_LENGTH = 8;

function PasswordForm() {
  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");

  const validate = () => {
    if (!currentPassword || !newPassword || !confirmPassword) {
      return "Please fill in all password fields.";
    }
    if (newPassword.length < MIN_PASSWORD_LENGTH) {
      return `The new password must contain at least ${MIN_PASSWORD_LENGTH} characters.`;
    }
    if (newPassword !== confirmPassword) {
      return "The new passwords do not match.";
    }
    if (newPassword === currentPassword) {
      return "The new password must be different from the current one.";
    }
    return "";
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError("");
    setSuccess("");

    const validationError = validate();
    if (validationError) {
      setError(validationError);
      return;
    }

    setSaving(true);
    try {
      await changeMyPassword(currentPassword, newPassword);
      setCurrentPassword("");
      setNewPassword("");
      setConfirmPassword("");
      setSuccess("Your password has been changed.");
    } catch (err) {
      setError(err.message || "Unable to change your password.");
    } finally {
      setSaving(false);
    }
  };

  return (
    <form className="profile-form" onSubmit={handleSubmit} noValidate>
      <h2>Change password</h2>

      <div className="form-field">
        <label htmlFor="currentPassword">Current password</label>
        <input
          id="currentPassword"
          type="password"
          value={currentPassword}
          onChange={(e) => setCurrentPassword(e.target.value)}
          autoComplete="current-password"
        />
      </div>

      <div className="form-row">
        <div className="form-field">
          <label htmlFor="newPassword">New password</label>
          <input
            id="newPassword"
            type="password"
            value={newPassword}
            onChange={(e) => setNewPassword(e.target.value)}
            autoComplete="new-password"
            aria-describedby="password-rule"
          />
        </div>

        <div className="form-field">
          <label htmlFor="confirmPassword">Confirm new password</label>
          <input
            id="confirmPassword"
            type="password"
            value={confirmPassword}
            onChange={(e) => setConfirmPassword(e.target.value)}
            autoComplete="new-password"
          />
        </div>
      </div>

      <p id="password-rule" className="form-hint">
        At least {MIN_PASSWORD_LENGTH} characters.
      </p>

      {error && <div className="profile-error" role="alert">{error}</div>}
      {success && <div className="profile-success" role="status">{success}</div>}

      <button type="submit" className="primary-button" disabled={saving}>
        {saving ? "Updating..." : "Update password"}
      </button>
    </form>
  );
}

export default PasswordForm;