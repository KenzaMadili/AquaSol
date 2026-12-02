import {
  CartesianGrid,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import { formatDateTime, formatFlow, formatTime } from "../utils/format";

// Axe du temps numérique : chaque point est placé à sa vraie date, un trou de mesures reste visible
// (même principe que la courbe solaire).
function WaterConsumptionChart({ points }) {
  const data = points
    .map((point) => ({ ...point, time: Date.parse(point.timestamp) }))
    .filter((point) => Number.isFinite(point.time));
  return (
    <figure className="water-chart" aria-label="Water consumption over time">
      <figcaption>Consumption (L/h) · times shown in your local time zone</figcaption>
      <ResponsiveContainer width="100%" height={260}>
        <LineChart data={data} margin={{ top: 10, right: 16, bottom: 0, left: 0 }}>
          <CartesianGrid strokeDasharray="3 3" stroke="#e3eef4" />
          <XAxis
            dataKey="time"
            type="number"
            scale="time"
            domain={["dataMin", "dataMax"]}
            tickFormatter={formatTime}
            minTickGap={40}
            stroke="#84918a"
            fontSize={12}
          />
          <YAxis stroke="#84918a" fontSize={12} width={48} />
          <Tooltip
            labelFormatter={(value) => formatDateTime(value, { withSeconds: true })}
            formatter={(value) => [formatFlow(value), "Consumption"]}
          />
          <Line
            type="monotone"
            dataKey="consumptionLitersPerHour"
            name="Consumption"
            stroke="#1f7fb5"
            strokeWidth={2}
            dot={false}
            isAnimationActive={false}
          />
        </LineChart>
      </ResponsiveContainer>
    </figure>
  );
}

export default WaterConsumptionChart;
