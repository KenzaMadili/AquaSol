import {
  Area,
  AreaChart,
  CartesianGrid,
  Line,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import { formatDateTime, formatFlow, formatTime } from "../utils/format";
import useMotionOK from "./ui/useMotionOK";
import { chartTooltipProps } from "./ui/chartTheme";

// Axe du temps numérique : chaque point est placé à sa vraie date, un trou de mesures reste visible
// (même principe que la courbe solaire).
// Le tracé se dessine une fois (seulement si l'utilisateur accepte les animations).
function WaterConsumptionChart({ points }) {
  const motionOK = useMotionOK();
  const data = points
    .map((point) => ({ ...point, time: Date.parse(point.timestamp) }))
    .filter((point) => Number.isFinite(point.time));
  return (
    <figure className="water-chart" aria-label="Water consumption over time">
      <figcaption>Consumption (L/h)</figcaption>
      <ResponsiveContainer width="100%" height={260}>
        <AreaChart data={data} margin={{ top: 10, right: 16, bottom: 0, left: 0 }}>
          <defs>
            <linearGradient id="waterFill" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stopColor="#18afc4" stopOpacity={0.28} />
              <stop offset="100%" stopColor="#18afc4" stopOpacity={0} />
            </linearGradient>
          </defs>
          <CartesianGrid stroke="#eee9de" vertical={false} />
          <XAxis
            dataKey="time"
            type="number"
            scale="time"
            domain={["dataMin", "dataMax"]}
            tickFormatter={formatTime}
            minTickGap={40}
            tick={{ fill: "#5e6c65", fontSize: 12 }}
            axisLine={false}
            tickLine={false}
          />
          <YAxis tick={{ fill: "#5e6c65", fontSize: 12 }} axisLine={false} tickLine={false} width={48} />
          <Tooltip
            {...chartTooltipProps}
            labelFormatter={(value) => formatDateTime(value, { withSeconds: true })}
            formatter={(value) => [formatFlow(value), "Consumption"]}
          />
          <Area type="monotone" dataKey="consumptionLitersPerHour" stroke="none" fill="url(#waterFill)" isAnimationActive={motionOK} animationDuration={900} animationEasing="ease-out" tooltipType="none" />
          <Line
            type="monotone"
            dataKey="consumptionLitersPerHour"
            name="Consumption"
            stroke="#0f8fa3"
            strokeWidth={2.4}
            dot={false}
            activeDot={{ r: 5, fill: "#ffffff", stroke: "#0b6b7b", strokeWidth: 2.5 }}
            isAnimationActive={motionOK}
            animationDuration={900}
            animationEasing="ease-out"
          />
        </AreaChart>
      </ResponsiveContainer>
    </figure>
  );
}

export default WaterConsumptionChart;
