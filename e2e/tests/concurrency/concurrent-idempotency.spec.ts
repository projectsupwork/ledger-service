import { randomUUID } from "node:crypto";
import { expect, test } from "../../src/fixtures";
import { LedgerApiError } from "../../src/api/ledger-api-client";

const CONCURRENT_REQUESTS = 5;
const AMOUNT = 30;

/**
 * The idempotency test in tests/api/transfers.spec.ts awaits the first call before making
 * the second, so it only proves the lookup short-circuits a retry. It cannot fail on the
 * race, where every request misses the lookup at the same instant and they collide on the
 * database's UNIQUE constraint instead.
 *
 * The promise being tested is not "one of them wins" but "none of them can tell": every
 * caller gets the same transfer back, and the ledger records the debit once.
 */
test("concurrent requests with the same Idempotency-Key produce one transfer, not five", async ({
  apiClient,
  seededAccountPair,
}) => {
  const [source, target] = seededAccountPair;
  const idempotencyKey = randomUUID();
  const body = { sourceAccountId: source.id, targetAccountId: target.id, amount: AMOUNT };

  const outcomes = await Promise.allSettled(
    Array.from({ length: CONCURRENT_REQUESTS }, () => apiClient.transfer(body, idempotencyKey)),
  );

  // A rejection is never silently tolerated here: naming the status is the difference
  // between this test catching the 500 regression and shrugging at it.
  for (const outcome of outcomes) {
    if (outcome.status === "rejected") {
      const error = outcome.reason as LedgerApiError;
      const status = error instanceof LedgerApiError ? error.status : "not a LedgerApiError";
      throw new Error(
        `every concurrent request sharing an Idempotency-Key must succeed, but one failed with ${status}: ${String(outcome.reason)}`,
      );
    }
  }

  const transferIds = new Set(
    outcomes.map((outcome) => (outcome as PromiseFulfilledResult<{ id: string }>).value.id),
  );
  expect(transferIds.size).toBe(1);

  // The assertion that actually protects the money: the debit landed once.
  const statement = await apiClient.getStatement(source.id);
  const debits = statement.content.filter((entry) => entry.direction === "DEBIT");
  expect(debits).toHaveLength(1);

  const updatedSource = await apiClient.getAccount(source.id);
  expect(updatedSource).toHaveBalance(source.balance - AMOUNT);
});
