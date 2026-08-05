import { randomUUID } from "node:crypto";
import { expect, test } from "../../src/fixtures";
import { LedgerApiError } from "../../src/api/ledger-api-client";
import { buildCreateAccountRequest } from "../../src/support/builders";

const CONCURRENT_DEBITS = 10;
const AMOUNT_PER_DEBIT = 100;

/**
 * The account aggregate uses optimistic locking (a version column) and the transfer
 * use case does not retry on conflict, so under real concurrency some debits are
 * expected to lose the race and come back as 409 concurrent-modification — that is
 * the invariant working as designed, not a bug. What must hold regardless of how many
 * individual requests win the race: the final balance exactly matches the sum of the
 * transfers that actually succeeded, and it never goes negative.
 */
test("concurrent debits on the same account never leave it negative or inconsistent", async ({ apiClient }) => {
  const source = await apiClient.createAccount(
    buildCreateAccountRequest({ initialBalance: CONCURRENT_DEBITS * AMOUNT_PER_DEBIT }),
  );
  const targets = await Promise.all(
    Array.from({ length: CONCURRENT_DEBITS }, () =>
      apiClient.createAccount(buildCreateAccountRequest({ currency: source.currency, initialBalance: 0 })),
    ),
  );

  const outcomes = await Promise.allSettled(
    targets.map((target) =>
      apiClient.transfer(
        { sourceAccountId: source.id, targetAccountId: target.id, amount: AMOUNT_PER_DEBIT },
        randomUUID(),
      ),
    ),
  );

  const succeeded = outcomes.filter((outcome) => outcome.status === "fulfilled");
  expect(succeeded.length).toBeGreaterThan(0);

  // Losers must lose *cleanly*: a retryable 409 naming the conflict, never a 500
  // and never a silent partial write.
  for (const outcome of outcomes) {
    if (outcome.status === "rejected") {
      const error = outcome.reason as LedgerApiError;
      expect(error).toBeInstanceOf(LedgerApiError);
      expect(error.status).toBe(409);
      expect(error.problem.type).toContain("concurrent-modification");
    }
  }

  const expectedBalance = source.balance - succeeded.length * AMOUNT_PER_DEBIT;
  const finalAccount = await apiClient.getAccount(source.id);

  expect(finalAccount).toHaveBalance(expectedBalance);
  expect(finalAccount.balance).toBeGreaterThanOrEqual(0);
});
