import { SprinklerIcon } from "./dashboard/icons";
import { formatIrrigationDateTime, getLocalDateTimeMinimum } from "../utils/dateTime";

function IrrigationControls({ farmId, parcelId, pumps, activeOperation, busy, onStart, onStop, onSchedule }) {
  const earliestScheduleTime = getLocalDateTimeMinimum();
  const pump = pumps.find((item) => String(item.associatedParcelId) === String(parcelId)) || pumps[0];
  const pumpRunning = pump?.status === "RUNNING";
  return (
    <section className="irrigation-card" aria-labelledby="irrigation-controls-title">
      <div className="irrigation-section-heading">
        <div className="irrigation-heading-title"><span className="irrigation-icon"><SprinklerIcon /></span><h2 id="irrigation-controls-title">Irrigation control</h2></div>
        <span className={`irrigation-status-badge ${pump?.status === "RUNNING" ? "is-running" : ""}`}>
          Pump: {pump?.status || "IDLE"}{pump?.stale ? " · status may be outdated" : ""}
        </span>
      </div>
      {pump?.message && <p className="irrigation-muted">{pump.message}</p>}
      {activeOperation ? (
        <div className="irrigation-active-operation">
          <p><strong>Running irrigation #{activeOperation.irrigationId}</strong></p>
          {activeOperation.startedAt && <p>Started {formatIrrigationDateTime(activeOperation.startedAt)}</p>}
          <button type="button" className="danger-button" disabled={busy} onClick={() => onStop(activeOperation.irrigationId)}>Stop irrigation</button>
        </div>
      ) : (
        <p className="irrigation-muted">No irrigation running.</p>
      )}
      <div className="irrigation-command-row">
        <button type="button" className="primary-button" disabled={busy || !farmId || !parcelId || Boolean(activeOperation) || pumpRunning} onClick={onStart}>Start irrigation</button>
      </div>
      <form className="irrigation-schedule-form" onSubmit={async (event) => {
        event.preventDefault();
        const formElement = event.currentTarget;
        const form = new FormData(formElement);
        const created = await onSchedule({ scheduledAt: new Date(String(form.get("scheduledAt"))).toISOString(), durationMinutes: Number(form.get("durationMinutes")) });
        if (created) formElement.reset();
      }}>
        <h3>Schedule an irrigation</h3>
        <label>Start date and time<input name="scheduledAt" type="datetime-local" required min={earliestScheduleTime} /></label>
        <label>Duration (minutes)<input name="durationMinutes" type="number" min="1" step="1" required /></label>
        <button type="submit" className="secondary-button" disabled={busy || !parcelId}>Create schedule</button>
      </form>
    </section>
  );
}

export default IrrigationControls;
