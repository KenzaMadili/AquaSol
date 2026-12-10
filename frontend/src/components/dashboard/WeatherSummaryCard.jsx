import DashboardCard from "../DashboardCard";
import WeatherIcon from "../WeatherIcon";
import AnimatedNumber from "../ui/AnimatedNumber";
import StatPill from "../ui/StatPill";
import { CloudIcon } from "./icons";
import { formatDateTime } from "../../utils/format";
import { formatMeasure } from "../../utils/measure";

// Unités du contrat weather-service (README) : °C, %, km/h, mm.
function WeatherSummaryCard({ section }) {
  return (
    <DashboardCard title="Weather" icon={<CloudIcon />} tone="weather" section={section} link={{ to: "/weather", label: "Forecast" }}>
      {(data) => (
        <>
          <div className="dashboard-weather">
            <div className="dashboard-weather-now">
              <span className="dashboard-weather-icon">
                <WeatherIcon condition={data.weatherCondition} size={76} />
              </span>
              <div>
                <p className="dashboard-big">
                  <AnimatedNumber value={data.temperature} format={(value) => formatMeasure(value, "°C")} />
                </p>
                <p className="dashboard-condition">{data.weatherCondition || "—"}</p>
              </div>
            </div>
            <dl className="dashboard-stats dashboard-stats--chips">
              <StatPill layout="pill" label="Humidity" value={formatMeasure(data.humidity, "%")} />
              <StatPill layout="pill" label="Wind" value={formatMeasure(data.windSpeed, "km/h")} />
              <StatPill layout="pill" label="Rain" value={formatMeasure(data.precipitation, "mm")} />
            </dl>
          </div>
          <p className="dashboard-source" title={`Observed ${formatDateTime(data.observedAt)}`}>
            Live data · {data.source || "unknown provider"}
          </p>
        </>
      )}
    </DashboardCard>
  );
}

export default WeatherSummaryCard;
