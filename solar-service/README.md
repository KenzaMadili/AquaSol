# Solar Service — AQUA-22/23/24

Consumes solar readings from the existing `simulation-service`, persists power and interval energy, and exposes current production, availability status, and paginated history.

## Source contract and mapping

`simulation-service` publishes `SolarReading` to RabbitMQ exchange `simulation.exchange`, routing key `simulation.solar`. The payload contains `systemId`, `powerWatts`, `availableEnergyWh`, and `timestamp`. Solar Service treats `systemId` as `installationId`; each event becomes two measurements at the event timestamp: `POWER` in W and `ENERGY` in Wh. The simulator calculates `availableEnergyWh` for its simulation interval (`powerWatts × interval hours`), so it represents gross interval production, not stored or net available energy. Events have no event ID; the service derives a stable event key from system ID and timestamp and uses a deterministic measurement ID to make repeated deliveries idempotent.

The current simulator has no farm ID, consumption readings, or battery readings. An optional `SOLAR_FARM_ID` may associate all installations created by this service with one farm for a single-farm demo. It is not a Farm Service lookup. Without consumption and storage measurements, net available energy is returned as `null` with status `NET_UNAVAILABLE_NO_CONSUMPTION_OR_STORAGE_DATA`.

## API

All `/api/solar/**` endpoints require an AquaSol JWT with role `AGRICULTEUR` or `ADMIN`. Swagger is available at `/swagger-ui.html`; health at `/actuator/health`. Responses include `measuredAt`; a missing record is returned as 404 for the latest endpoints, and old records are not replaced with fabricated readings. The frontend can show the observation timestamp to make freshness visible. The simulator advances observation time faster than wall time, so no wall-clock stale threshold is imposed here.

| Endpoint | Meaning |
|---|---|
| `GET /api/solar/installations/{installationId}/production` | Latest power (W) and latest interval energy (Wh), each nullable when unavailable, plus observation time. |
| `GET /api/solar/installations/{installationId}/measurements/latest` | Latest individual POWER or ENERGY measurement with unit and timestamp. |
| `GET /api/solar/installations/{installationId}/availability?from={ISO-8601}&to={ISO-8601}` | Sum of recorded interval production (Wh) in the inclusive period. Consumption, storage, and net availability are null unless such sources are added. Omitted bounds use the available measurement range. |
| `GET /api/solar/installations/{installationId}/history?from={ISO-8601}&to={ISO-8601}&page=0&size=50&sort=measuredAt,asc` | Chronological, pageable POWER and ENERGY measurements; maximum page size is 200. |

Invalid ranges, sort fields, and pagination return 400. An unknown installation or one with no requested readings returns 404. Empty history for a known installation returns an empty page.

## Run locally

Set the same non-`guest` RabbitMQ username and password in both `simulation-service/.env` and `solar-service/.env`. RabbitMQ restricts the default `guest` user to local connections, so the Solar Service container cannot use it through `host.docker.internal`. Then start the RabbitMQ/simulation stack first, followed by Solar Service:

```bash
copy .env.example .env
docker compose up --build
```

Service port: `8085`; PostgreSQL: `5436`. The simulator must publish to the same RabbitMQ broker and exchange. `JWT_SECRET` must match the User Service secret. Set `SOLAR_FARM_ID` only when using the single-farm demo association.

Run tests from this directory with `mvn test` (or `..\user-service\mvnw.cmd test`). Tests cover event validation, duplicate delivery, persistence, unit separation, period aggregation, pagination, and missing energy inputs.
