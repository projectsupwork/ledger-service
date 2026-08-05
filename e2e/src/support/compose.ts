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
 * Kills every live connection to the ledger database, leaving the server itself
 * running. This is the failure a graceful database shutdown or a failover
 * actually produces, and it is *not* the same as stopping the container: the
 * pooled connection dies mid-transaction, so the rollback fails and the original
 * error is lost. Classifying that correctly is what this exercises.
 */
export function terminateDatabaseConnections(): void {
  compose(
    "exec",
    "-T",
    "postgres",
    "psql",
    "-U",
    "ledger",
    "-d",
    "ledger",
    "-c",
    "SELECT pg_terminate_backend(pid) FROM pg_stat_activity " +
      "WHERE datname = 'ledger' AND pid <> pg_backend_pid();",
  );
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
