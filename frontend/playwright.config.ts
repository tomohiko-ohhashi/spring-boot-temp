import { defineConfig, devices } from "@playwright/test";
import { existsSync } from "node:fs";

// Same local port overrides as Docker Compose (../.env, see ../.env.example).
if (existsSync("../.env")) {
  process.loadEnvFile("../.env");
}

/**
 * End-to-end tests against a running stack (frontend + backend + database):
 *   docker compose --profile app up -d --build && npm run e2e
 * Set E2E_BASE_URL to test somewhere else; FRONTEND_PORT in ../.env moves the local default.
 */
export default defineConfig({
  testDir: "./e2e",
  fullyParallel: true,
  retries: process.env.CI ? 2 : 0,
  reporter: process.env.CI ? [["github"], ["html", { open: "never" }]] : "list",
  use: {
    baseURL: process.env.E2E_BASE_URL ?? `http://localhost:${process.env.FRONTEND_PORT ?? "3000"}`,
    trace: "retain-on-failure",
    // Optional: use an already-installed Chromium instead of `npx playwright install`.
    launchOptions: { executablePath: process.env.PLAYWRIGHT_CHROMIUM_EXECUTABLE },
  },
  projects: [{ name: "chromium", use: { ...devices["Desktop Chrome"] } }],
});
