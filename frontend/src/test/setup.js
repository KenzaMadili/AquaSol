import "@testing-library/jest-dom/vitest";
import { cleanup, configure } from "@testing-library/react";

// Machines plus lentes (et CI) : on laisse 5 s aux findBy* au lieu de 1 s, sinon des tests échouent au hasard.
configure({ asyncUtilTimeout: 5000 });
import { afterAll, afterEach, beforeAll, vi } from "vitest";
import { server } from "./server";

// jsdom does not measure elements: give charts a fixed size in tests
vi.mock("recharts", async (importOriginal) => {
  const actual = await importOriginal();
  const { cloneElement } = await import("react");
  return {
    ...actual,
    ResponsiveContainer: ({ children }) => cloneElement(children, { width: 800, height: 260 }),
  };
});

// Start the fake backend; any request without a declared response makes the test fail
beforeAll(() => server.listen({ onUnhandledRequest: "error" }));

afterEach(() => {
  cleanup();
  server.resetHandlers();
  localStorage.clear();
  vi.clearAllMocks();
  vi.unstubAllGlobals();
});

afterAll(() => server.close());