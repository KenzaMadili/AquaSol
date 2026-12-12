import { useEffect, useRef } from "react";

function ConfirmDialog({ title, message, children, confirmLabel = "Delete", busyLabel = "Deleting...", busy = false, error = "", onConfirm, onCancel }) {
  const cancelRef = useRef(null);

  // Put the keyboard focus on "Cancel" when the dialog opens: the safe choice
  useEffect(() => {
    cancelRef.current?.focus();
  }, []);

  // Close the dialog with the Escape key
  useEffect(() => {
    const handleKeyDown = (e) => {
      if (e.key === "Escape" && !busy) onCancel();
    };
    document.addEventListener("keydown", handleKeyDown);
    return () => document.removeEventListener("keydown", handleKeyDown);
  }, [busy, onCancel]);

  return (
    <div className="dialog-backdrop">
      <div
        className="dialog"
        role="alertdialog"
        aria-modal="true"
        aria-labelledby="confirm-title"
        aria-describedby="confirm-message"
      >
        <h2 id="confirm-title">{title}</h2>
        <p id="confirm-message">{message}</p>
        {children}

        {error && (
          <div className="page-error form-message" role="alert">
            {error}
          </div>
        )}

        <div className="form-actions">
          <button ref={cancelRef} type="button" className="secondary-button" onClick={onCancel} disabled={busy}>
            Cancel
          </button>
          <button type="button" className="danger-button" onClick={onConfirm} disabled={busy}>
            {busy ? busyLabel : confirmLabel}
          </button>
        </div>
      </div>
    </div>
  );
}

export default ConfirmDialog;
