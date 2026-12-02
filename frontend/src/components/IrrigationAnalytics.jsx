import { useMemo, useState } from "react";
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";

const periods = [
  { id: "24h", label: "24 h", duration: 24 * 60 * 60 * 1000 },
  { id: "7d", label: "7 days", duration: 7 * 24 * 60 * 60 * 1000 },
  { id: "30d", label: "30 days", duration: 30 * 24 * 60 * 60 * 1000 },
  { id: "all", label: "All loaded", duration: null },
];

function asDate(value) {
  if (!value) return null;
  const text = String(value);
  const hasOffset = /(?:Z|[+-]\d{2}:?\d{2})$/i.test(text);
  const date = new Date(hasOffset ? text : `${text}Z`);
  return Number.isNaN(date.getTime()) ? null : date;
}

// loadedAt : moment où la page a reçu les données (fixé dans le chargement, pas pendant l'affichage).
function IrrigationAnalytics({ history, consumption = [], error = "", loadedAt = null }) {
  const [period, setPeriod] = useState("7d");
  const selected = periods.find((item) => item.id === period) ?? periods[1];
  const cutoff = selected.duration && loadedAt ? loadedAt - selected.duration : null;
  const operations = useMemo(() => (history?.operations ?? []).filter((item) => {
    const at = asDate(item.startedAt ?? item.scheduledAt);
    return at && (cutoff === null || at.getTime() >= cutoff);
  }), [history, cutoff]);
  const measured = useMemo(() => consumption.filter((item) => {
    const at = asDate(item.startedAt);
    return item.syncStatus === "SYNCHRONIZED" && Number.isFinite(item.consumedLiters)
      && at && (cutoff === null || at.getTime() >= cutoff);
  }), [consumption, cutoff]);
  const totalMinutes = operations.reduce((total, item) => total + (Number(item.durationMinutes) || 0), 0);
  const daysInPeriod = selected.duration ? selected.duration / (24 * 60 * 60 * 1000) : null;
  const operationsPerDay = daysInPeriod ? (operations.length / daysInPeriod).toFixed(1) : "—";
  const totalLiters = measured.reduce((total, item) => total + item.consumedLiters, 0);
  const chartData = useMemo(() => {
    const buckets = new Map();
    measured.forEach((item) => {
      const date = asDate(item.startedAt);
      if (!date) return;
      const label = date.toLocaleDateString();
      buckets.set(label, (buckets.get(label) ?? 0) + item.consumedLiters);
    });
    return [...buckets.entries()].map(([date, liters]) => ({ date, liters: Math.round(liters * 10) / 10 }));
  }, [measured]);
  const syncPending = consumption.filter((item) => item.syncStatus !== "SYNCHRONIZED").length;

  return (
    <section className="irrigation-card irrigation-analytics" aria-labelledby="irrigation-analytics-title">
      <div className="irrigation-section-heading">
        <div><p className="irrigation-kicker">ANALYTICS</p><h2 id="irrigation-analytics-title">Irrigation analytics</h2></div>
        <label className="irrigation-period">Period<select value={period} onChange={(event) => setPeriod(event.target.value)}>
          {periods.map((item) => <option key={item.id} value={item.id}>{item.label}</option>)}
        </select></label>
      </div>
      <div className="irrigation-analytics-metrics">
        <article><span>Operations in loaded history</span><strong>{operations.length}</strong></article>
        <article><span>Operations per day</span><strong>{operationsPerDay}</strong></article>
        <article><span>Recorded runtime</span><strong>{totalMinutes} min</strong></article>
        <article><span>Tank consumption during irrigation</span><strong>{measured.length ? `${totalLiters.toFixed(1)} L` : "Unavailable"}</strong></article>
      </div>
      {error && <p className="irrigation-muted" >Water consumption analytics unavailable: {error}</p>}
      {syncPending > 0 && <p className="irrigation-muted" >{syncPending} operation(s) have no measurable sensor window; their water volume is excluded.</p>}
      {chartData.length ? <div className="irrigation-analytics-chart" aria-label="Measured irrigation water consumption by day">
        <ResponsiveContainer width="100%" height="100%"><BarChart data={chartData} margin={{ top: 8, right: 12, left: 0, bottom: 4 }}>
          <CartesianGrid strokeDasharray="3 3" /><XAxis dataKey="date" /><YAxis unit=" L" /><Tooltip formatter={(value) => [`${Number(value).toFixed(1)} L`, "Water"]} />
          <Bar dataKey="liters" fill="#1683bd" radius={[4, 4, 0, 0]} />
        </BarChart></ResponsiveContainer>
      </div> : <p className="irrigation-muted">No measured irrigation water for this period. Volume is shown only when Water Service has enough sensor readings.</p>}
      {history?.totalElements > (history?.operations?.length ?? 0) && <p className="irrigation-muted">Operation metrics use the loaded history page ({history.operations.length} of {history.totalElements}); refresh or narrow the period for a bounded comparison.</p>}
      <p className="irrigation-muted">Dates are shown in your browser's local time. Durations come from completed operations. Water is estimated from tank consumption-rate readings during an operation, not measured directly at the pump.</p>
    </section>
  );
}

export default IrrigationAnalytics;
