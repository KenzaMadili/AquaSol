import DashboardCard from "../DashboardCard";
import { CloudIcon } from "./icons";
import { formatDateTime } from "../../utils/format";
import { formatMeasure } from "../../utils/measure";

// Unités du contrat weather-service (README) : °C, %, km/h, mm.
function WeatherSummaryCard({ section }) {
  return (
    <DashboardCard title="Weather" icon={<CloudIcon />} tone="weather" section={section} link={{ to: "/weather", label: "Forecast" }}>
      {(data) => (
        <>
          <p className="dashboard-big">
            {formatMeasure(data.temperature, "°C")}{" "}
            <span className="dashboard-condition">{data.weatherCondition || "—"}</span>
          </p>
          <dl className="dashboard-stats">
            <div>
              <dt>Humidity</dt>
              <dd>{formatMeasure(data.humidity, "%")}</dd>
            </div>
            <div>
              <dt>Wind</dt>
              <dd>{formatMeasure(data.windSpeed, "km/h")}</dd>
            </div>
            <div>
              <dt>Rain</dt>
              <dd>{formatMeasure(data.precipitation, "mm")}</dd>
            </div>
          </dl>
          <p className="dashboard-source" title={`Observed ${formatDateTime(data.observedAt)}`}>
            Live data · {data.source || "unknown provider"}
          </p>
        </>
      )}
    </DashboardCard>
  );
}

export default WeatherSummaryCard;