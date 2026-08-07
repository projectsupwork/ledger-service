import { defineConfig, devices } from "@playwright/test";

const WEB_BASE_URL = process.env["WEB_BASE_URL"] ?? "http://localhost:5173";
const API_BASE_URL = process.env["API_BASE_URL"] ?? "http://localhost:8080";
const CI = !!process.env["CI"];

export default defineConfig({
  testDir: "./tests",
  fullyParallel: true,
  forbidOnly: CI,
  retries: CI ? 2 : 0,
  workers: CI ? 4 : undefined,
  reporter: [["html", { open: "never" }], ["list"]],

  use: {
    trace: "on-first-retry",
    screenshot: "only-on-failure",
    video: "retain-on-failure",
  },

  projects: [
    {
      name: "api",
      testDir: "./tests/api",
      use: { baseURL: API_BASE_URL },
    },
    // Kills the database, so it must never run beside the others. Excluded from
    // the default run: invoke with `npm run test:resilience`.
    {
      name: "resilience",
      testDir: "./tests/resilience",
      fullyParallel: false,
      use: { baseURL: API_BASE_URL },
    },
    {
      name: "ui",
      testDir: "./tests",
      testMatch: [
        "ui/**/*.spec.ts",
        "integration/**/*.spec.ts",
        "concurrency/**/*.spec.ts",
        "a11y/**/*.spec.ts",
      ],
      use: { ...devices["Desktop Chrome"], baseURL: WEB_BASE_URL },
    },
    // The same functional flows on a phone viewport. Only the UI specs: the integration,
    // concurrency and a11y projects assert on behaviour that does not change with the
    // viewport, and running them twice would buy nothing but minutes.
    {
      name: "mobile",
      testDir: "./tests",
      testMatch: ["ui/**/*.spec.ts"],
      use: { ...devices["Pixel 5"], baseURL: WEB_BASE_URL },
    },
  ],
});
