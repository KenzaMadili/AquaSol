import { useEffect, useState } from "react";
import CurrentWeather from "../components/CurrentWeather";
import WeatherForecast from "../components/WeatherForecast";
import { getFarms } from "../services/farmApi";
import { getCurrentWeather, getWeatherForecast } from "../services/weatherApi";
import { SkeletonCards } from "../components/ui/Skeleton";
import "./Weather.css";

// Messages clairs pour les erreurs documentées par le weather-service (README).
// 401 et 403 sont déjà traités par apiRequest.
function weatherErrorMessage(error) {
  switch (error.status) {
    case 422:
      return "This farm has no location yet. Add one in My farms to see its weather.";
    case 503:
      // Le weather-service dit "Weather provider unavailable" quand le fournisseur est en panne.
      // Les autres 503 (gateway qui ne joint pas le service, farm-service indisponible)
      // gardent le message du backend, pour ne pas accuser le fournisseur à tort.
      return /provider/i.test(error.message)
        ? "The weather provider is unavailable right now. Please try again in a few minutes."
        : error.message || "The weather service is unavailable right now.";
    case 429:
      return "The daily weather request limit has been reached. Please try again later.";
    case 404:
      return "This farm could not be found.";
    default:
      return error.message;
  }
}

const EMPTY_FARMS = { loaded: false, list: [], error: "" };
const EMPTY_WEATHER = {
  key: null,
  farmId: null,
  current: null,
  forecast: null,
  currentError: "",
  forecastError: "",
  loadedAt: null,
};

function Weather() {
  const [farms, setFarms] = useState(EMPTY_FARMS);
  const [selectedFarmId, setSelectedFarmId] = useState(null);
  const [refreshKey, setRefreshKey] = useState(0);
  const [weather, setWeather] = useState(EMPTY_WEATHER);

  // 1) Les fermes de l'utilisateur : la météo se demande toujours pour une ferme.
  useEffect(() => {
    let ignore = false;
    getFarms()
      .then((list) => {
        if (!ignore) setFarms({ loaded: true, list, error: "" });
      })
      .catch((error) => {
        if (!ignore) setFarms({ loaded: true, list: [], error: error.message });
      });
    return () => {
      ignore = true;
    };
  }, []);

  const farmId = selectedFarmId ?? farms.list[0]?.id ?? null;
  const weatherKey = farmId === null ? null : `${farmId}|${refreshKey}`;

  // 2) Météo actuelle et prévisions, chargées ensemble mais indépendamment :
  //    si l'une échoue, l'autre reste affichée (allSettled au lieu de all).
  useEffect(() => {
    if (farmId === null) return undefined;
    let ignore = false;
    Promise.allSettled([getCurrentWeather(farmId), getWeatherForecast(farmId)]).then(([current, forecast]) => {
      if (ignore) return;
      const loadedAt = Date.now();
      setWeather((previous) => {
        // En cas d'erreur, on garde les dernières valeurs de la même ferme.
        const sameFarm = previous.farmId === farmId;
        return {
          key: weatherKey,
          farmId,
          loadedAt,
          current: current.status === "fulfilled" ? current.value : sameFarm ? previous.current : null,
          currentError: current.status === "rejected" ? weatherErrorMessage(current.reason) : "",
          forecast: forecast.status === "fulfilled" ? forecast.value : sameFarm ? previous.forecast : null,
          forecastError: forecast.status === "rejected" ? weatherErrorMessage(forecast.reason) : "",
        };
      });
    });
    return () => {
      ignore = true;
    };
  }, [farmId, weatherKey]);

  const weatherLoading = weatherKey !== null && weather.key !== weatherKey;
  const sameFarm = weather.farmId === farmId;
  const current = sameFarm ? weather.current : null;
  const forecast = sameFarm ? weather.forecast : null;
  // Si les deux appels échouent pour la même raison (ex. 503), un seul message suffit.
  const errors = sameFarm ? [...new Set([weather.currentError, weather.forecastError].filter(Boolean))] : [];

  const location = current?.location ?? forecast?.location ?? farms.list.find((farm) => farm.id === farmId)?.location;

  return (
    <main className="page-content weather-page">
      <section className="page-hero" aria-label="Weather overview">
        <div>
          <h1>Weather</h1>
          {location && <p className="weather-hero-location">{location}</p>}
        </div>
        <div className="weather-hero-actions">
          {farms.list.length > 1 && (
            <label className="page-hero-select weather-farm">
              <span>Farm</span>
              <select value={farmId} onChange={(event) => setSelectedFarmId(Number(event.target.value))}>
                {farms.list.map((farm) => <option key={farm.id} value={farm.id}>{farm.name}</option>)}
              </select>
            </label>
          )}
          <button type="button" className="page-hero-button" onClick={() => setRefreshKey((key) => key + 1)} disabled={farmId === null || weatherLoading}>
            {weatherLoading ? "Refreshing…" : "Refresh"}
          </button>
        </div>
      </section>

      {farms.error && <p className="page-error" role="alert">{farms.error}</p>}
      {!farms.loaded && <SkeletonCards label="Loading…" variant="stack" count={2} />}

      {farms.loaded && !farms.error && farms.list.length === 0 && (
        <section className="weather-card weather-empty"><h2>No farm yet</h2><p>Create a farm in My farms first.</p></section>
      )}

      {errors.map((message) => <p key={message} className="page-error" role="alert">{message}</p>)}
      {weatherLoading && !current && !forecast && <SkeletonCards label="Loading weather…" variant="stack" count={2} />}

      {current && <CurrentWeather weather={current} loadedAt={weather.loadedAt} />}
      {forecast && <WeatherForecast key={farmId} forecast={forecast} loadedAt={weather.loadedAt} />}
    </main>
  );
}

export default Weather;