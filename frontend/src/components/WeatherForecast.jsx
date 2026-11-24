import { useState } from "react";
import { formatTime } from "../utils/format";
import { formatMeasure } from "../utils/measure";
import { WEATHER_UNITS } from "../utils/weather";
import { WeatherSource } from "./CurrentWeather";

// Jour local au format AAAA-MM-JJ (le locale "en-CA" donne cet ordre), utilisé comme clé.
function dayKey(value) {
  return new Date(value).toLocaleDateString("en-CA");
}

function dayLabel(value) {
  return new Date(value).toLocaleDateString("en-GB", { weekday: "short", day: "numeric", month: "short" });
}

// Trie les prévisions horaires puis les regroupe par jour local.
function groupByDay(items) {
  const sorted = [...items].sort(
    (a, b) => new Date(a.forecastDateTime).getTime() - new Date(b.forecastDateTime).getTime(),
  );
  const days = new Map();
  sorted.forEach((item) => {
    const key = dayKey(item.forecastDateTime);
    if (!days.has(key)) days.set(key, { key, label: dayLabel(item.forecastDateTime), items: [] });
    days.get(key).items.push(item);
  });
  return [...days.values()];
}

function WeatherForecast({ forecast, loadedAt }) {
  const days = groupByDay(forecast.forecastItems ?? []);
  const [selectedKey, setSelectedKey] = useState(null);
  const day = days.find((candidate) => candidate.key === selectedKey) ?? days[0];

  return (
    <section className="weather-card" aria-labelledby="weather-forecast-title">
      <h2 id="weather-forecast-title">Forecast</h2>

      {days.length === 0 ? (
        <p className="empty-state">No forecast available right now.</p>
      ) : (
        <>
          <div className="weather-days" role="group" aria-label="Forecast day">
            {days.map((candidate) => (
              <button
                key={candidate.key}
                type="button"
                aria-pressed={candidate.key === day.key}
                onClick={() => setSelectedKey(candidate.key)}
              >
                {candidate.label}
              </button>
            ))}
          </div>
          <p className="field-hint">Hourly forecast, times shown in your local time zone.</p>

          <div className="weather-table-scroll">
            <table className="weather-forecast-table" aria-label={`Hourly forecast for ${day.label}`}>
              <thead>
                <tr>
                  <th scope="col">Time</th>
                  <th scope="col">Conditions</th>
                  <th scope="col">Temperature</th>
                  <th scope="col">Chance of rain</th>
                  <th scope="col">Rain</th>
                  <th scope="col">Wind</th>
                </tr>
              </thead>
              <tbody>
                {day.items.map((item) => (
                  <tr key={item.forecastDateTime}>
                    <td>{formatTime(item.forecastDateTime)}</td>
                    <td>{item.weatherCondition || "—"}</td>
                    <td>{formatMeasure(item.temperature, WEATHER_UNITS.temperature)}</td>
                    <td>{formatMeasure(item.precipitationProbability, WEATHER_UNITS.percent)}</td>
                    <td>{formatMeasure(item.precipitationAmount, WEATHER_UNITS.precipitation)}</td>
                    <td>{formatMeasure(item.windSpeed, WEATHER_UNITS.windSpeed)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </>
      )}

      <WeatherSource source={forecast.source} retrievedAt={forecast.retrievedAt} loadedAt={loadedAt} />
    </section>
  );
}

export default WeatherForecast;