import { Area, AreaChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import { formatDateTime, formatTime } from "../utils/format";
import { formatMeasure } from "../utils/measure";

// points : mesures POWER dans l'ordre chronologique ; unit : unité renvoyée par le backend.
function SolarProductionChart({ points, unit }) {
  // Axe du temps numérique : chaque point à sa vraie date, un trou de données reste visible.
  const data = points.map((point) => ({ time: new Date(point.measuredAt).getTime(), value: point.value }));

  return (
    <figure className="solar-chart" aria-label="Solar power over time">
      <figcaption>Power ({unit})</figcaption>
      <ResponsiveContainer width="100%" height={260}>
        <AreaChart data={data} margin={{ top: 8, right: 12, bottom: 0, left: 0 }}>
          <defs>
            <linearGradient id="solarFill" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stopColor="#f2a900" stopOpacity={0.35} />
              <stop offset="100%" stopColor="#f2a900" stopOpacity={0.02} />
            </linearGradient>
          </defs>
          <CartesianGrid stroke="#eef3ef" vertical={false} />
          <XAxis
            dataKey="time" type="number" scale="time" domain={["dataMin", "dataMax"]}
            tickFormatter={(time) => formatTime(new Date(time).toISOString())}
            minTickGap={40} tick={{ fill: "#7b8a82", fontSize: 12 }} axisLine={false} tickLine={false}
          />
          <YAxis width={52} tick={{ fill: "#7b8a82", fontSize: 12 }} axisLine={false} tickLine={false} />
          <Tooltip
            labelFormatter={(time) => formatDateTime(new Date(time).toISOString())}
            formatter={(value) => [formatMeasure(value, unit), "Power"]}
          />
          <Area type="monotone" dataKey="value" stroke="#e09a00" strokeWidth={2} fill="url(#solarFill)" dot={false} isAnimationActive={false} />
        </AreaChart>
      </ResponsiveContainer>
    </figure>
  );
}

export default SolarProductionChart;
