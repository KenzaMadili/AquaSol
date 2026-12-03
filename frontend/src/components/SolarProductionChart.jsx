import { Area, AreaChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import { formatDateTime, formatTime } from "../utils/format";
import { formatMeasure } from "../utils/measure";

// points : mesures POWER dans l'ordre chronologique ; unit : unité renvoyée par le backend.
// from / to : la période choisie ; l'axe couvre toute la période, même là où il n'y a pas encore de mesure.
function SolarProductionChart({ points, unit, from, to }) {
  // Axe du temps numérique : chaque point à sa vraie date, un trou de données reste visible.
  const data = points.map((point) => ({ time: new Date(point.measuredAt).getTime(), value: point.value }));
  const domain = from && to ? [new Date(from).getTime(), new Date(to).getTime()] : ["dataMin", "dataMax"];
  // 7 graduations régulières sur la période (sinon Recharts ne place qu'une heure près des mesures).
  const ticks = from && to ? Array.from({ length: 7 }, (_, i) => domain[0] + ((domain[1] - domain[0]) * i) / 6) : undefined;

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
            dataKey="time" type="number" scale="time" domain={domain} ticks={ticks} allowDataOverflow
            tickFormatter={(time) => formatTime(new Date(time).toISOString())}
            minTickGap={20} tick={{ fill: "#7b8a82", fontSize: 12 }} axisLine={false} tickLine={false}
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
