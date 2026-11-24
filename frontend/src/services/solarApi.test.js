import { describe, expect, it } from "vitest";
import { http, HttpResponse } from "msw";
import { server } from "../test/server";
import { ApiError } from "./api";
import {
  getSolarAvailability,
  getSolarHistory,
  getSolarProduction,
  getSolarInstallations,
  HISTORY_PAGE_SIZE,
  MAX_HISTORY_PAGES,
} from "./solarApi";

const ID = "solar-system-1";
const BASE = `/api/solar/installations/${ID}`;

// Une mesure réaliste : intervalles de 15 min simulées, W pour POWER, Wh pour ENERGY.
function measurement(index, type) {
  return {
    measurementId: `${type}-${index}`,
    installationId: ID,
    value: type === "POWER" ? 4000 : 1000,
    measurementType: type,
    unit: type === "POWER" ? "W" : "Wh",
    measuredAt: new Date(Date.UTC(2026, 10, 22, 0, 15 * index)).toISOString(),
  };
}

// Faux backend paginé : trie du plus récent au plus ancien, découpe selon page/size,
// et garde les paramètres reçus pour qu'on puisse les vérifier.
function fakeHistory(intervals) {
  const all = [];
  for (let i = 0; i < intervals; i += 1) {
    all.push(measurement(i, "POWER"), measurement(i, "ENERGY"));
  }
  const newestFirst = [...all].reverse();
  const requests = [];
  server.use(
    http.get(`${BASE}/history`, ({ request }) => {
      const params = new URL(request.url).searchParams;
      requests.push(params);
      const page = Number(params.get("page"));
      const size = Number(params.get("size"));
      return HttpResponse.json({
        installationId: ID,
        measurements: newestFirst.slice(page * size, (page + 1) * size),
        totalElements: all.length,
        page,
        size,
        totalPages: Math.ceil(all.length / size),
      });
    }),
  );
  return { all, requests };
}

describe("solarApi", () => {
  it("encodes the installation id in the production URL", async () => {
    let path = "";
    server.use(
      http.get("/api/solar/installations/*", ({ request }) => {
        path = new URL(request.url).pathname;
        return HttpResponse.json({ installationId: "a b/1", currentPower: 4820.5 });
      }),
    );

    const production = await getSolarProduction("a b/1");

    expect(path).toBe("/api/solar/installations/a%20b%2F1/production");
    expect(production.currentPower).toBe(4820.5);
  });

  it("sends the period to the availability endpoint", async () => {
    let params;
    server.use(
      http.get(`${BASE}/availability`, ({ request }) => {
        params = new URL(request.url).searchParams;
        return HttpResponse.json({ installationId: ID, producedEnergy: 12000, unit: "Wh" });
      }),
    );

    await getSolarAvailability(ID, { from: "2026-11-21T00:00:00Z", to: "2026-11-22T00:00:00Z" });

    expect(params.get("from")).toBe("2026-11-21T00:00:00Z");
    expect(params.get("to")).toBe("2026-11-22T00:00:00Z");
  });

  it("loads every history page and returns the measurements in chronological order", async () => {
    const { all, requests } = fakeHistory(150); // 300 mesures, soit 2 pages

    const result = await getSolarHistory(ID, { to: "2026-11-23T00:00:00Z" });

    expect(requests).toHaveLength(2);
    expect(requests[0].get("sort")).toBe("measuredAt,desc");
    expect(requests[0].get("size")).toBe(String(HISTORY_PAGE_SIZE));
    expect(requests[0].get("to")).toBe("2026-11-23T00:00:00Z");
    expect(result.measurements).toEqual(all);
    expect(result.totalElements).toBe(300);
    expect(result.truncated).toBe(false);
  });

  it("stops at the page limit and keeps the most recent measurements", async () => {
    const limit = MAX_HISTORY_PAGES * HISTORY_PAGE_SIZE; // 2000
    const { all, requests } = fakeHistory(limit / 2 + 50); // 2100 mesures

    const result = await getSolarHistory(ID, { to: "2026-12-01T00:00:00Z" });

    expect(requests).toHaveLength(MAX_HISTORY_PAGES);
    expect(result.measurements).toHaveLength(limit);
    expect(result.measurements[0]).toEqual(all[100]); // les 100 plus anciennes sont écartées
    expect(result.measurements.at(-1)).toEqual(all.at(-1)); // la plus récente est gardée
    expect(result.truncated).toBe(true);
  });

  it("turns a 404 into an ApiError", async () => {
    server.use(
      http.get(`${BASE}/production`, () =>
        HttpResponse.json({ status: 404, message: "Solar installation not found" }, { status: 404 }),
      ),
    );

    const error = await getSolarProduction(ID).catch((caught) => caught);

    expect(error).toBeInstanceOf(ApiError);
    expect(error.status).toBe(404);
  });
  it("lists the installations of the user's farms", async () => {
    server.use(
      http.get("/api/solar/installations", () =>
        HttpResponse.json([{ installationId: "solar-system-1", farmId: 1, firstSeenAt: "2026-11-24T10:00:00Z" }]),
      ),
    );

    const installations = await getSolarInstallations();

    expect(installations).toHaveLength(1);
    expect(installations[0].farmId).toBe(1);
  });
});