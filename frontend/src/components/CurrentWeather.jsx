import { formatTime } from "../utils/format";
import { formatMeasure } from "../utils/measure";
import { isCached, minutesAgo, WEATHER_UNITS } from "../utils/weather";
import WeatherIcon from "./WeatherIcon";
import AnimatedNumber from "./ui/AnimatedNumber";
import { weatherKind } from "../utils/weather";

// Source réelle et heure de récupération, avec un badge si la donnée sort du cache.
export function WeatherSource({ source, retrievedAt, loadedAt }) {
  const cached = isCached(retrievedAt, loadedAt);
  return (
    <p className="weather-source">
      <strong>{source || "unknown provider"}</strong> · {formatTime(retrievedAt)}
      {cached && <span className="weather-cached-badge">Cached · retrieved {minutesAgo(retrievedAt, loadedAt)} min ago</span>}
    </p>
  );
}

function CurrentWeather({ weather, loadedAt }) {
  return (
    <article className={`weather-card weather-now-card sky-${weatherKind(weather.weatherCondition)}`} aria-labelledby="current-weather-title">
      <h2 id="current-weather-title" className="visually-hidden">Current weather</h2>
      <div className="weather-now">
        <span className="weather-now-icon"><WeatherIcon condition={weather.weatherCondition} size={88} /></span>
        <div>
          <span className="weather-temperature">
            <AnimatedNumber value={weather.temperature} format={(value) => formatMeasure(value, WEATHER_UNITS.temperature)} />
          </span>
          <span className="weather-condition">{weather.weatherCondition || "—"}</span>
        </div>
      </div>
      <dl className="weather-stats">
        <div><dt>Humidity</dt><dd>{formatMeasure(weather.humidity, WEATHER_UNITS.percent)}</dd></div>
        <div><dt>Wind</dt><dd>{formatMeasure(weather.windSpeed, WEATHER_UNITS.windSpeed)}</dd></div>
        <div><dt>Rain</dt><dd>{formatMeasure(weather.precipitation, WEATHER_UNITS.precipitation)}</dd></div>
      </dl>
      <WeatherSource source={weather.source} retrievedAt={weather.retrievedAt} loadedAt={loadedAt} />
    </article>
  );
}

export default CurrentWeather;
