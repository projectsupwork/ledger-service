import { randomUUID } from "node:crypto";
import { expect, test } from "../../src/fixtures";
import {
  startService,
  stopService,
  terminateDatabaseConnections,
  waitForApiRecovery,
} from "../../src/support/compose";
import type { ProblemDetail } from "../../src/api/types";

const API_BASE_URL = process.env["API_BASE_URL"] ?? "http://localhost:8080";

/**
 * This suite kills a shared dependency, so it cannot run alongside anything else —
 * it lives in its own Playwright project with a single worker (see
 * playwright.config.ts) and is invoked separately from the main suite.
 */
test.describe.configure({ mode: "serial" });

test.describe("Database outage", () => {
  // Restores the database even when an assertion above fails, so a red test never
  // leaves the stack broken for whatever runs next.
  test.afterEach(async () => {
    startService("postgres");
    await waitForApiRecovery(API_BASE_URL);
  });

  test("degrades with 503 problem+json and leaves no partial writes", async ({ apiClient, seededAccountPair }) => {
    const [source, target] = seededAccountPair;

    stopService("postgres");

    const startedAt = Date.now();
    const response = await apiClient.raw().post("/transfers", {
      data: { sourceAccountId: source.id, targetAccountId: target.id, amount: 100 },
      headers: { "Idempotency-Key": randomUUID() },
    });
    const elapsedMs = Date.now() - startedAt;

    // Transient dependency failure, not a malformed request: clients and load
    // balancers must be told to retry.
    expect(response.status()).toBe(503);
    expect(response.headers()["content-type"]).toContain("application/problem+json");
    expect(response.headers()["retry-after"]).toBeDefined();

    const problem = (await response.json()) as ProblemDetail;
    expect(problem).toBeProblemDetail(503);
    expect(problem.type).toContain("database-unavailable");

    // Fail fast. Hikari's 30s default would pin a request thread per caller and
    // turn a brief outage into total unavailability.
    expect(elapsedMs).toBeLessThan(15_000);

    startService("postgres");
    await waitForApiRecovery(API_BASE_URL);

    // The invariant that matters: the failed transfer moved nothing at all.
    // No debit without its matching credit, no orphaned ledger entry.
    expect(await apiClient.getAccount(source.id)).toHaveBalance(source.balance);
    expect(await apiClient.getAccount(target.id)).toHaveBalance(target.balance);
    expect((await apiClient.getStatement(source.id)).content).toHaveLength(0);
    expect((await apiClient.getStatement(target.id)).content).toHaveLength(0);
  });

  /**
   * Regression test. A connection killed mid-transaction fails differently from a
   * stopped server: the rollback fails too, and Hibernate replaces the original
   * error — SQLState and all — with "Unable to rollback against JDBC Connection".
   * Classifying by SQLState alone reported this as 500, and only CI caught it,
   * because the same `docker compose stop` produces different driver errors on
   * Linux and on Windows.
   */
  test("classifies a connection killed mid-transaction as unavailable, not a server error", async ({
    apiClient,
    seededAccountPair,
  }) => {
    const [source, target] = seededAccountPair;

    // Warm the pool so the request below is handed an already-open connection.
    await apiClient.getAccount(source.id);
    terminateDatabaseConnections();

    const response = await apiClient.raw().post("/transfers", {
      data: { sourceAccountId: source.id, targetAccountId: target.id, amount: 100 },
      headers: { "Idempotency-Key": randomUUID() },
    });

    expect(response.status()).toBe(503);
    const problem = (await response.json()) as ProblemDetail;
    expect(problem.type).toContain("database-unavailable");

    // The server never went down, so nothing needs restarting — but nothing may
    // have been written either.
    await waitForApiRecovery(API_BASE_URL);
    expect(await apiClient.getAccount(source.id)).toHaveBalance(source.balance);
    expect((await apiClient.getStatement(source.id)).content).toHaveLength(0);
  });

  test("recovers on its own once the database returns", async ({ apiClient, seededAccountPair }) => {
    const [source, target] = seededAccountPair;

    stopService("postgres");
    const duringOutage = await apiClient.raw().get(`/accounts/${source.id}`);
    expect(duringOutage.status()).toBe(503);

    startService("postgres");
    await waitForApiRecovery(API_BASE_URL);

    // No restart, no manual intervention: the pool reconnects and traffic resumes.
    const transfer = await apiClient.transfer(
      { sourceAccountId: source.id, targetAccountId: target.id, amount: 50 },
      randomUUID(),
    );
    expect(transfer.amount).toBe(50);
    expect(await apiClient.getAccount(source.id)).toHaveBalance(source.balance - 50);
  });
});
