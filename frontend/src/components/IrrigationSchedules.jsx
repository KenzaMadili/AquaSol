function IrrigationSchedules({ schedules, busy, onCancel }) {
  return (
    <section className="irrigation-card" aria-labelledby="irrigation-schedules-title">
      <div className="irrigation-section-heading"><div><p className="irrigation-kicker">PLANNING</p><h2 id="irrigation-schedules-title">Scheduled operations</h2></div></div>
      {schedules.length === 0 ? <p className="irrigation-muted">No scheduled irrigation for this parcel.</p> : (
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
