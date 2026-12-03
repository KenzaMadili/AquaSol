import { CalendarIcon } from "./dashboard/icons";
function IrrigationSchedules({ schedules, busy, onCancel }) {
  return (
    <section className="irrigation-card" aria-labelledby="irrigation-schedules-title">
      <div className="irrigation-section-heading"><div className="irrigation-heading-title"><span className="irrigation-icon"><CalendarIcon /></span><h2 id="irrigation-schedules-title">Scheduled operations</h2></div></div>
      {schedules.length === 0 ? <p className="irrigation-muted">Nothing scheduled.</p> : (
        <ul className="irrigation-list">
          {schedules.map((schedule) => <li key={schedule.id}>
            <div><strong>{new Date(schedule.scheduledAt).toLocaleString()}</strong><span>{schedule.durationMinutes} min · {schedule.status}</span></div>
            {schedule.status === "SCHEDULED" && <button type="button" className="danger-outline-button" disabled={busy} onClick={() => onCancel(schedule.id)}>Cancel</button>}
          </li>)}
        </ul>
      )}
    </section>
  );
}

export default IrrigationSchedules;
