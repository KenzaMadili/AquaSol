import { ChartIcon } from "./dashboard/icons";
import { useMemo, useState } from "react";
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import useMotionOK from "./ui/useMotionOK";
import { chartTooltipProps } from "./ui/chartTheme";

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
  const motionOK = useMotionOK();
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
        <div className="irrigation-heading-title"><span className="irrigation-icon"><ChartIcon /></span><h2 id="irrigation-analytics-title">Irrigation analytics</h2></div>
        <label className="irrigation-period ui-fields">Period<select value={period} onChange={(event) => setPeriod(event.target.value)}>
          {periods.map((item) => <option key={item.id} value={item.id}>{item.label}</option>)}
        </select></label>
      </div>
      <div className="irrigation-analytics-metrics">
        <article><span>Operations</span><strong>{operations.length}</strong></article>
        <article><span>Per day</span><strong>{operationsPerDay}</strong></article>
        <article><span>Runtime</span><strong>{totalMinutes} min</strong></article>
        <article><span>Water used</span><strong>{measured.length ? `${totalLiters.toFixed(1)} L` : "Unavailable"}</strong></article>
      </div>
      {error && <p className="irrigation-muted" >Water consumption analytics unavailable: {error}</p>}
      {syncPending > 0 && <p className="irrigation-muted" >{syncPending} operation(s) without water data.</p>}
      {chartData.length ? <div className="irrigation-analytics-chart" aria-label="Measured irrigation water consumption by day">
        <ResponsiveContainer width="100%" height="100%"><BarChart data={chartData} margin={{ top: 8, right: 12, left: 0, bottom: 4 }}>
          <defs>
            <linearGradient id="irrigationBar" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stopColor="#18afc4" />
              <stop offset="100%" stopColor="#0b6b7b" />
            </linearGradient>
          </defs>
          <CartesianGrid stroke="#eee9de" vertical={false} />
          <XAxis dataKey="date" tick={{ fill: "#5e6c65", fontSize: 12 }} axisLine={false} tickLine={false} />
          <YAxis unit=" L" tick={{ fill: "#5e6c65", fontSize: 12 }} axisLine={false} tickLine={false} />
          <Tooltip {...chartTooltipProps} cursor={{ fill: "rgba(15, 143, 163, 0.08)" }} formatter={(value) => [`${Number(value).toFixed(1)} L`, "Water"]} />
          <Bar dataKey="liters" fill="url(#irrigationBar)" radius={[8, 8, 2, 2]} maxBarSize={44} isAnimationActive={motionOK} animationDuration={900} animationEasing="ease-out" />
        </BarChart></ResponsiveContainer>
      </div> : <p className="irrigation-muted">No measured water for this period.</p>}
      {history?.totalElements > (history?.operations?.length ?? 0) && <p className="irrigation-muted">Based on the {history.operations.length} latest of {history.totalElements} operations.</p>}
    </section>
  );
}

export default IrrigationAnalytics;
