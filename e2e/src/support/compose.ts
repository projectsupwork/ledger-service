import { execFileSync } from "node:child_process";
import path from "node:path";

/**
 * Directory holding docker-compose.yml. Playwright runs with the cwd set to /e2e,
 * so the repo root is one level up; overridable for unusual invocations.
 */
const COMPOSE_DIR = process.env["COMPOSE_DIR"] ?? path.resolve(process.cwd(), "..");

function compose(...args: readonly string[]): void {
  execFileSync("docker", ["compose", ...args], { cwd: COMPOSE_DIR, stdio: "pipe" });
}

export function stopService(service: string): void {
  compose("stop", service);
}

export function startService(service: string): void {
  compose("start", service);
}

/**
 * Polls until the API answers successfully again. Used after restoring a
 * dependency — the app recovers on its own, but not instantly.
 */
export async function waitForApiRecovery(baseUrl: string, timeoutMs = 60_000): Promise<void> {
  const deadline = Date.now() + timeoutMs;
  let lastError = "never attempted";

  while (Date.now() < deadline) {
    try {
      const response = await fetch(`${baseUrl}/actuator/health`);
      if (response.ok) {
        return;
      }
      lastError = `health returned ${response.status}`;
    } catch (error) {
      lastError = String(error);
    }
    await new Promise((resolve) => setTimeout(resolve, 500));
  }

  throw new Error(`API did not recover within ${timeoutMs}ms (last: ${lastError})`);
}
