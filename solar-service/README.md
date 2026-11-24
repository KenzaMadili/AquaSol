# Solar Service — AQUA-22/23/24

Consumes solar readings from the existing `simulation-service`, persists power and interval energy, and exposes current production, availability status, and paginated history.

## Source contract and mapping

`simulation-service` publishes `SolarReading` to RabbitMQ exchange `simulation.exchange`, routing key `simulation.solar`. The payload contains `systemId`, required `farmId`, `powerWatts`, `availableEnergyWh`, and `timestamp`. Here an **installation** is one monitored solar energy system (the ID for the group/device represented by the simulator); it is not necessarily one individual panel. Solar Service uses `systemId` as the installation's stable ID. Each event becomes two measurements at that timestamp: `POWER` in W and `ENERGY` in Wh. Events have no event ID; the service derives a stable event key from system ID and timestamp and uses deterministic measurement IDs to make repeated deliveries idempotent. It also rejects an event if an existing installation's farm association changes.

The simulator's power is a generated daylight curve, not a reading from a physical panel: it follows a half-sine from 06:00 to 18:00 UTC, peaks near the configured 5,000 W at noon with a random 0–10% reduction, and is zero at night. Every five seconds of real time, the simulation advances 15 simulated minutes by default. `availableEnergyWh` is that interval's generated energy: `powerWatts × 15/60`, rounded to 0.1 Wh. For example, 4,200 W for a simulated 15-minute interval produces 1,050 Wh. It is gross production, not stored battery energy or net energy after consumption. The required `SOLAR_FARM_ID` configures the simulator event's farm association. Without consumption and storage measurements, net available energy is `null` with status `NET_UNAVAILABLE_NO_CONSUMPTION_OR_STORAGE_DATA`.

## API

All `/api/solar/**` endpoints require an AquaSol JWT with role `AGRICULTEUR`. For every API request, Solar Service forwards that JWT to Farm Service. Farm Service returns only the caller's farms; Solar Service filters installation lists by those farm IDs and returns 404 for installations outside that list. Farm Service outages fail closed with 503. `FARM_SERVICE_URL` configures the Farm Service URL. Swagger is available at `/swagger-ui.html`; health at `/actuator/health`. Responses include `measuredAt`; missing data returns 404 for latest endpoints. The simulator advances observation time faster than wall time, so no wall-clock stale threshold is imposed here.

| Endpoint | Meaning |
|---|---|
| `GET /api/solar/installations` | Installations on the caller's farms ordered by first-seen time; each item includes `installationId`, `farmId`, and `firstSeenAt`. |
| `GET /api/solar/installations/{installationId}/production` | Latest power (W) and latest interval energy (Wh), each nullable when unavailable, plus observation time. |
| `GET /api/solar/installations/{installationId}/measurements/latest` | Latest individual POWER or ENERGY measurement with unit and timestamp. |
| `GET /api/solar/installations/{installationId}/availability?from={ISO-8601}&to={ISO-8601}` | Sum of recorded interval production (Wh) in the inclusive period. Consumption, storage, and net availability are null unless such sources are added. Omitted bounds use the available measurement range. |
| `GET /api/solar/installations/{installationId}/history?from={ISO-8601}&to={ISO-8601}&page=0&size=50&sort=measuredAt,asc&type=POWER` | Chronological, pageable history. `type` is optional and accepts `POWER` or `ENERGY`; without it, both types are returned. Maximum page size is 200. |

Invalid ranges, sort fields, and pagination return 400. An unknown installation or one with no requested readings returns 404. Empty history for a known installation returns an empty page.

**Existing database upgrade:** older rows may have `farm_id = NULL`. Before starting this version against an existing database, assign each installation its correct Farm Service ID, then make the column required (for example, `UPDATE solar_installations SET farm_id = <correct_id> WHERE installation_id = '<system_id>';` followed by `ALTER TABLE solar_installations ALTER COLUMN farm_id SET NOT NULL;`). Do not assign every historical installation to one farm unless that is its actual owner. Fresh databases require no manual migration.

## Run locally

Set `SOLAR_FARM_ID` to an existing farm ID when starting the simulation stack. Set the same non-`guest` RabbitMQ username and password in the simulation and solar `.env` files. RabbitMQ restricts the default `guest` user to local connections, so the Solar Service container cannot use it through `host.docker.internal`. Start Farm Service, then the RabbitMQ/simulation stack, followed by Solar Service:

```bash
copy .env.example .env
docker compose up --build
```

Service port: `8085`; PostgreSQL: `5436`. The simulator must publish to the same RabbitMQ broker and exchange. `JWT_SECRET` must match the User Service secret. Configure a valid Farm Service ID as `SOLAR_FARM_ID` for the simulator, and set `FARM_SERVICE_URL` for Solar Service when Farm Service is not at `http://localhost:8082`.

Run tests from this directory with `mvn test` (or `..\user-service\mvnw.cmd test`). Tests cover event validation, duplicate delivery, persistence, unit separation, period aggregation, pagination, and missing energy inputs.
