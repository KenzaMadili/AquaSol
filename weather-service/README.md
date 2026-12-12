# Weather Service — AQUA-44

Weather integration and management API using [WeatherAPI.com](https://www.weatherapi.com/). The protected AQUA-25/26 endpoints look up the requested farm through Farm Service, forward the caller's JWT so Farm Service enforces ownership, then query the provider using the farm's location text. For a class-project demo, use a descriptive location such as "Marrakech, Morocco". The provider resolves this to the returned latitude/longitude. Existing integration methods also accept coordinates for other backend callers.

## Provider and quota

WeatherAPI.com currently lists a free plan with 100,000 calls/month, current conditions, and up to a three-day forecast. This service requests no more than three forecast days by default. At AQUA-25's five-minute refresh cadence, one location would make about 8,640 current-condition requests in 30 days before cache hits; forecast lookups are cached for one hour. The provider advertises free use for commercial apps as well. Recheck the [current pricing and plan terms](https://www.weatherapi.com/pricing) before production use, since quotas and terms can change. The free plan is provider-managed and carries no AquaSol availability guarantee.

## Internal contract

- `WeatherService.getCurrentWeather(latitude, longitude)` returns `CurrentWeatherDTO`.
- `WeatherService.getForecast(latitude, longitude)` returns `WeatherForecastResultDTO` with hourly items within the provider's configured forecast days.
- Coordinates outside latitude `[-90, 90]` or longitude `[-180, 180]` are rejected.
- Provider temperatures are Celsius, wind is km/h, and precipitation is mm. Provider epochs are normalized to UTC `Instant` values.
- Missing optional provider fields remain null. Invalid/incomplete provider responses and HTTP/network/timeouts become a controlled `WeatherProviderException`; no synthetic weather fallback is generated.
- Successful responses are cached in process for the configured TTL (10 minutes for current conditions and 60 minutes for forecasts by default), keyed by coordinates or normalized location. Expired entries trigger a provider request; stale-on-error is not enabled. Use a shared cache if multiple replicas must share freshness or quota.
- The service allows at most 3,000 provider requests per UTC day per instance by default (configurable). This budgets up to 90,000 requests in 30 days for a single instance. With multiple replicas, configure a shared distributed limiter or reduce the per-instance limit so replicas together stay below the provider quota.
- Provider key is sent server-to-server and is not included in the internal DTOs or logs.

## Run locally

```powershell
$env:WEATHER_API_KEY = "your-key"
mvn spring-boot:run
```

The service listens on port 8084. Health check: `GET /actuator/health`. Add `WEATHER_API_KEY` to the deployment secret store; never commit a real key. See `.env.example` for non-secret settings.

## Weather management endpoints (AQUA-25/26)

Both routes require an `AGRICULTEUR` bearer token and only return weather when Farm Service confirms the farm is visible to that user:

- `GET /api/weather/current?farmId={id}` — current conditions, observation/retrieval timestamps, provider source, available fields, and a `cache` object.
- `GET /api/weather/forecast?farmId={id}&from={ISO-8601}&to={ISO-8601}` — hourly items filtered to the requested interval, with the same `cache` metadata. `from` and `to` are optional; the provider's actual three-day availability bounds the returned range.
- Swagger UI: `http://localhost:8084/swagger-ui.html`.
- `cache.status` is `MISS` when fetched into an empty cache, `HIT` when served from a valid entry, and `REFRESHED_AFTER_EXPIRY` when an expired entry was refreshed from the provider. `cache.retrievedAt`, `cache.expiresAt`, and `cache.ttlSeconds` describe the cache entry. An upstream failure is returned as an error; expired weather is never represented as current data.

Missing farm location returns 422, an inaccessible/unknown farm returns 404 from Farm Service, an unavailable dependency/provider returns 503, an invalid forecast range returns 400, and a local request-budget rejection returns 429. Weather is never fabricated when a provider call fails.

## Provider request details

Uses `GET /current.json` and `GET /forecast.json` with latitude/longitude coordinates. Timeouts default to 2 seconds to connect and 5 seconds to read. `WEATHER_FORECAST_DAYS` defaults to 3 to stay within the free-plan horizon. Provider errors are surfaced without returning raw provider bodies or credential-bearing URLs.

## Follow-up integration

AQUA-25/26 should call these internal methods after resolving the farm coordinates through the Farm Service contract, add the farm identifier and public DTOs, and expose protected `/api/weather/current` and `/api/weather/forecast` routes. The API Gateway can route those routes once that service contract is finalized.
