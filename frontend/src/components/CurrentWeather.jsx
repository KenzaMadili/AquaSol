import { formatDateTime } from "../utils/format";
import { formatMeasure } from "../utils/measure";
import { isCached, minutesAgo, WEATHER_UNITS } from "../utils/weather";

// Bloc commun : source réelle, date de récupération, et indication de cache.
export function WeatherSource({ source, retrievedAt, loadedAt }) {
  const cached = isCached(retrievedAt, loadedAt);
  return (
    <p className="weather-source">
      Real data from <strong>{source || "unknown provider"}</strong>, retrieved{" "}
      {formatDateTime(retrievedAt)}
      {cached && (
        <span className="weather-cached-badge">
          Cached · retrieved {minutesAgo(retrievedAt, loadedAt)} min ago
        </span>
      )}
    </p>
  );
}

function CurrentWeather({ weather, loadedAt }) {
  return (
    <article className="weather-card" aria-labelledby="current-weather-title">
      <h2 id="current-weather-title">Current weather</h2>
      <p className="weather-location">
        {weather.location}
        <span className="field-hint">
          {" "}
          ({Number(weather.latitude).toFixed(2)}, {Number(weather.longitude).toFixed(2)})
        </span>
      </p>

      <div className="weather-now">
        <span className="weather-temperature">
          {formatMeasure(weather.temperature, WEATHER_UNITS.temperature)}
        </span>
        <span className="weather-condition">{weather.weatherCondition || "—"}</span>
      </div>

      <dl className="weather-stats">
        <div>
          <dt>Humidity</dt>
          <dd>{formatMeasure(weather.humidity, WEATHER_UNITS.percent)}</dd>
        </div>
        <div>
          <dt>Wind</dt>
          <dd>{formatMeasure(weather.windSpeed, WEATHER_UNITS.windSpeed)}</dd>
        </div>
        <div>
          <dt>Precipitation</dt>
          <dd>{formatMeasure(weather.precipitation, WEATHER_UNITS.precipitation)}</dd>
        </div>
      </dl>

      <p className="field-hint">Observed at {formatDateTime(weather.observedAt)}</p>
      <WeatherSource source={weather.source} retrievedAt={weather.retrievedAt} loadedAt={loadedAt} />
    </article>
  );
}

export default CurrentWeather;