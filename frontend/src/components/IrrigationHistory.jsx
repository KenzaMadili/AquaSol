import { formatIrrigationDateTime } from "../utils/dateTime";

function IrrigationHistory({ history, waterConsumption = [], waterConsumptionError = "" }) {
  const operations = history?.operations ?? [];
  const waterByIrrigationId = new Map(waterConsumption.map((item) => [String(item.irrigationId), item]));

  function waterLabel(operation) {
    if (operation.waterVolume != null) return `${operation.waterVolume} L`;
    if (!operation.irrigationId) return "—";
    if (waterConsumptionError) return "Unavailable";
    const measurement = waterByIrrigationId.get(String(operation.irrigationId));
    if (!measurement) return "Not recorded";
    if (measurement.syncStatus === "NO_SENSOR_WINDOW") return "No sensor data";
    if (measurement.syncStatus === "SYNCHRONIZED" && Number.isFinite(Number(measurement.consumedLiters))) {
      return `${Number(measurement.consumedLiters).toFixed(1)} L`;
    }
    return "Not available";
  }

  return (
    <section className="irrigation-card" aria-labelledby="irrigation-history-title">
      <div className="irrigation-section-heading"><div><p className="irrigation-kicker">RECORD</p><h2 id="irrigation-history-title">Irrigation history</h2></div><span className="irrigation-muted">{history?.totalElements ?? 0} operations</span></div>
      {operations.length === 0 ? <p className="irrigation-muted">No irrigation history for this parcel yet.</p> : (
        <div className="irrigation-table-scroll"><table className="irrigation-table"><thead><tr><th>Operation</th><th>Status</th><th>Started</th><th>Duration</th><th>Water</th></tr></thead>
          <tbody>{operations.map((operation, index) => <tr key={operation.irrigationId ?? operation.scheduleId ?? index}>
            <td>{operation.operationType || (operation.scheduleId ? "Scheduled" : "Irrigation")}</td><td>{operation.status}</td>
            <td>{operation.startedAt ? formatIrrigationDateTime(operation.startedAt) : operation.scheduledAt ? formatIrrigationDateTime(operation.scheduledAt) : "—"}</td>
            <td>{operation.durationMinutes ?? operation.plannedDurationMinutes ? `${operation.durationMinutes ?? operation.plannedDurationMinutes} min` : "—"}</td>
            <td>{waterLabel(operation)}</td>
          </tr>)}</tbody></table></div>
      )}
      <p className="irrigation-muted">Water is estimated from tank consumption-rate readings during the operation, not measured directly at the pump. After a stop, synchronization may take a few seconds; missing readings do not mean 0 L.</p>
    </section>
  );
}

export default IrrigationHistory;
