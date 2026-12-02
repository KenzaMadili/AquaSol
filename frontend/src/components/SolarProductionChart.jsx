import { CartesianGrid, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import { formatDateTime, formatTime } from "../utils/format";
import { formatMeasure } from "../utils/measure";

const DAY_MS = 24 * 60 * 60 * 1000;

// Sur plus d'une journée, l'heure seule serait ambiguë : on affiche alors le jour.
function formatDayTick(time) {
  return new Date(time).toLocaleDateString("en-GB", { day: "numeric", month: "short" });
}

// points : mesures POWER triées dans l'ordre chronologique ; unit : unité renvoyée par le backend.
function SolarProductionChart({ points, unit }) {
  // Axe du temps numérique : chaque point est placé à sa vraie date, un trou de données reste visible.
  const data = points.map((point) => ({ time: new Date(point.measuredAt).getTime(), value: point.value }));
  const tickFormatter =
    data.at(-1).time - data[0].time > DAY_MS
      ? formatDayTick
      : (time) => formatTime(new Date(time).toISOString());

  const timeZone = Intl.DateTimeFormat().resolvedOptions().timeZone || "local time";

  return (
    <figure className="solar-chart" aria-label="Solar power over time">
      <figcaption>Power ({unit}) · browser local time: {timeZone}</figcaption>
      <ResponsiveContainer width="100%" height={260}>
        <LineChart data={data} margin={{ top: 8, right: 16, bottom: 8, left: 8 }}>
          <CartesianGrid strokeDasharray="3 3" />
          <XAxis
            dataKey="time"
            type="number"
            scale="time"
            domain={["dataMin", "dataMax"]}
            tickFormatter={tickFormatter}
            minTickGap={32}
          />
          <YAxis width={64} />
          <Tooltip
            labelFormatter={(time) => formatDateTime(new Date(time).toISOString())}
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