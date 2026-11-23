import { CartesianGrid, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import { formatDateTime, formatTime } from "../utils/format";
import { formatMeasure } from "../utils/measure";

const DAY_MS = 24 * 60 * 60 * 1000;

// Sur plus d'une journée, l'heure seule serait ambiguë : on affiche alors le jour.
function formatDayTick(value) {
  return new Date(value).toLocaleDateString("en-GB", { day: "numeric", month: "short" });
}

// points : mesures POWER triées dans l'ordre chronologique ; unit : unité renvoyée par le backend.
function SolarProductionChart({ points, unit }) {
  const first = new Date(points[0].measuredAt).getTime();
  const last = new Date(points.at(-1).measuredAt).getTime();
  const tickFormatter = last - first > DAY_MS ? formatDayTick : formatTime;

  return (
    <figure className="solar-chart" aria-label="Solar power over time">
      <figcaption>Power ({unit})</figcaption>
      <ResponsiveContainer width="100%" height={260}>
        <LineChart data={points} margin={{ top: 8, right: 16, bottom: 8, left: 8 }}>
          <CartesianGrid strokeDasharray="3 3" />
          <XAxis dataKey="measuredAt" tickFormatter={tickFormatter} minTickGap={32} />
          <YAxis width={64} />
          <Tooltip
            labelFormatter={(value) => formatDateTime(value)}
            formatter={(value) => [formatMeasure(value, unit), "Power"]}
          />
          <Line
            type="monotone"
            dataKey="value"
            stroke="#e0a100"
            strokeWidth={2}
            dot={false}
            isAnimationActive={false}
          />
        </LineChart>
      </ResponsiveContainer>
    </figure>
  );
}

export default SolarProductionChart;