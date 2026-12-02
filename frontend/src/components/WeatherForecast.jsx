import { useState } from "react";
import { formatTime } from "../utils/format";
import { formatMeasure } from "../utils/measure";
import { WEATHER_UNITS } from "../utils/weather";
import { WeatherSource } from "./CurrentWeather";
import WeatherIcon from "./WeatherIcon";

// Jour local au format AAAA-MM-JJ (le locale "en-CA" donne cet ordre), utilisé comme clé.
function dayKey(value) {
  return new Date(value).toLocaleDateString("en-CA");
}

function dayLabel(value) {
  return new Date(value).toLocaleDateString("en-GB", { weekday: "short", day: "numeric" });
}

function rounded(value) {
  return `${Math.round(value)}°`;
}

// Trie les prévisions horaires, les regroupe par jour local, et garde le min / max du jour.
function groupByDay(items) {
  const sorted = [...items].sort((a, b) => new Date(a.forecastDateTime) - new Date(b.forecastDateTime));
  const days = new Map();
  sorted.forEach((item) => {
    const key = dayKey(item.forecastDateTime);
    if (!days.has(key)) days.set(key, { key, label: dayLabel(item.forecastDateTime), items: [] });
    days.get(key).items.push(item);
  });
  return [...days.values()].map((day) => {
    const temperatures = day.items.map((item) => item.temperature).filter(Number.isFinite);
    return { ...day, min: Math.min(...temperatures), max: Math.max(...temperatures) };
  });
}

function WeatherForecast({ forecast, loadedAt }) {
  const days = groupByDay(forecast.forecastItems ?? []);
  const [selectedKey, setSelectedKey] = useState(null);
  const day = days.find((candidate) => candidate.key === selectedKey) ?? days[0];

  return (
    <section className="weather-card" aria-labelledby="weather-forecast-title">
      <div className="weather-card-head">
        <h2 id="weather-forecast-title">Forecast</h2>
        <WeatherSource source={forecast.source} retrievedAt={forecast.retrievedAt} loadedAt={loadedAt} />
      </div>

      {days.length === 0 ? (
        <p className="weather-muted">No forecast available right now.</p>
      ) : (
        <>
          <div className="weather-days" role="group" aria-label="Forecast day">
            {days.map((candidate) => (
              <button key={candidate.key} type="button" aria-pressed={candidate.key === day.key} onClick={() => setSelectedKey(candidate.key)}>
                <span>{candidate.label}</span>
                {Number.isFinite(candidate.min) && <small>{rounded(candidate.min)} / {rounded(candidate.max)}</small>}
              </button>
            ))}
          </div>

          <ul className="weather-hours" aria-label={`Hourly forecast for ${day.label}`}>
            {day.items.map((item) => {
              const rainy = Number(item.precipitationProbability) >= 30;
              return (
                <li key={item.forecastDateTime} className={rainy ? "is-rainy" : ""}>
                  <time>{formatTime(item.forecastDateTime)}</time>
                  <WeatherIcon condition={item.weatherCondition} size={30} />
                  <strong>{formatMeasure(item.temperature, WEATHER_UNITS.temperature)}</strong>
                  <span className="weather-hour-condition">{item.weatherCondition || "—"}</span>
                  <span className="weather-hour-rain" title="Chance of rain">{formatMeasure(item.precipitationProbability, WEATHER_UNITS.percent)}</span>
                  {Number(item.precipitationAmount) > 0 && (
                    <span className="weather-hour-amount" title="Rain">{formatMeasure(item.precipitationAmount, WEATHER_UNITS.precipitation)}</span>
                  )}
                  <span className="weather-hour-wind">{formatMeasure(item.windSpeed, WEATHER_UNITS.windSpeed)}</span>
                </li>
              );
            })}
          </ul>
        </>
      )}
    </section>
  );
}

export default WeatherForecast;
