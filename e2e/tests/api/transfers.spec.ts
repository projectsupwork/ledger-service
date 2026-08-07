import { randomUUID } from "node:crypto";
import { expect, test } from "../../src/fixtures";
import { buildCreateAccountRequest } from "../../src/support/builders";
import { expectApiError } from "../../src/support/expect-api-error";
import type { ProblemDetail } from "../../src/api/types";

test.describe("POST /transfers", () => {
  test("moves money from source to target and reflects it in both balances", async ({ apiClient, seededAccountPair }) => {
    const [source, target] = seededAccountPair;

    const transfer = await apiClient.transfer(
      { sourceAccountId: source.id, targetAccountId: target.id, amount: 250 },
      randomUUID(),
    );

    expect(transfer.amount).toBe(250);

    const updatedSource = await apiClient.getAccount(source.id);
    const updatedTarget = await apiClient.getAccount(target.id);
    expect(updatedSource).toHaveBalance(source.balance - 250);
    expect(updatedTarget).toHaveBalance(target.balance + 250);
  });

  test("rejects a request missing the Idempotency-Key header", async ({ apiClient, seededAccountPair }) => {
    const [source, target] = seededAccountPair;

    const response = await apiClient
      .raw()
      .post("/transfers", { data: { sourceAccountId: source.id, targetAccountId: target.id, amount: 10 } });

    expect(response.status()).toBe(400);
    const problem = (await response.json()) as ProblemDetail;
    expect(problem).toBeProblemDetail(400);
  });

  test("replaying the same Idempotency-Key returns the original transfer without a second entry", async ({
    apiClient,
    seededAccountPair,
  }) => {
    const [source, target] = seededAccountPair;
    const idempotencyKey = randomUUID();
    const body = { sourceAccountId: source.id, targetAccountId: target.id, amount: 75 };

    const first = await apiClient.transfer(body, idempotencyKey);
    const second = await apiClient.transfer(body, idempotencyKey);

    expect(second.id).toBe(first.id);

    const statement = await apiClient.getStatement(source.id);
    expect(statement.content).toHaveLength(1);
  });

  test("rejects a transfer between accounts with different currencies", async ({ apiClient }) => {
    const source = await apiClient.createAccount(buildCreateAccountRequest({ currency: "USD", initialBalance: 1000 }));
    const target = await apiClient.createAccount(buildCreateAccountRequest({ currency: "EUR", initialBalance: 0 }));

    const error = await expectApiError(
      apiClient.transfer({ sourceAccountId: source.id, targetAccountId: target.id, amount: 10 }, randomUUID()),
    );

    expect(error.problem).toBeProblemDetail(422);
  });

  test("rejects a transfer that would leave the source account negative", async ({ apiClient }) => {
    const source = await apiClient.createAccount(buildCreateAccountRequest({ initialBalance: 10 }));
    const target = await apiClient.createAccount(buildCreateAccountRequest({ currency: source.currency }));

    const error = await expectApiError(
      apiClient.transfer({ sourceAccountId: source.id, targetAccountId: target.id, amount: 20 }, randomUUID()),
    );

    expect(error.problem).toBeProblemDetail(422);

    const unchanged = await apiClient.getAccount(source.id);
    expect(unchanged).toHaveBalance(10);
  });

  // Bean Validation only rejects amounts <= 0, so an over-precise amount reaches the
  // domain untouched. It must still come back as problem+json: a 500 here would break
  // the RFC 7807 guarantee the API makes for every error.
  test("rejects an amount with more decimal places than the currency allows", async ({
    apiClient,
    seededAccountPair,
  }) => {
    const [source, target] = seededAccountPair;

    const error = await expectApiError(
      apiClient.transfer({ sourceAccountId: source.id, targetAccountId: target.id, amount: 10.005 }, randomUUID()),
    );

    expect(error.status).toBe(422);
    expect(error.problem).toBeProblemDetail(422);
    expect(error.problem.type).toContain("invalid-amount-scale");

    const unchanged = await apiClient.getAccount(source.id);
    expect(unchanged).toHaveBalance(source.balance);
  });

  test("rejects a non-positive amount", async ({ apiClient, seededAccountPair }) => {
    const [source, target] = seededAccountPair;

    const error = await expectApiError(
      apiClient.transfer({ sourceAccountId: source.id, targetAccountId: target.id, amount: 0 }, randomUUID()),
    );

    expect(error.problem).toBeProblemDetail(400);
  });
});

test.describe("GET /transfers", () => {
  test("filters by accountId and paginates", async ({ apiClient, seededAccountPair }) => {
    const [source, target] = seededAccountPair;
    await apiClient.transfer({ sourceAccountId: source.id, targetAccountId: target.id, amount: 10 }, randomUUID());
    await apiClient.transfer({ sourceAccountId: source.id, targetAccountId: target.id, amount: 20 }, randomUUID());

    const page = await apiClient.listTransfers({ accountId: source.id, size: 1 });

    expect(page.content).toHaveLength(1);
    expect(page.totalElements).toBeGreaterThanOrEqual(2);
    for (const transfer of page.content) {
      expect([transfer.sourceAccountId, transfer.targetAccountId]).toContain(source.id);
    }
  });
});
