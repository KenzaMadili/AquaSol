import { setupServer } from "msw/node";

/**
 * Fake backend shared by all tests. Each test declares the responses it needs
 * with server.use(...); they are removed after each test.
 */
export const server = setupServer();