import { randomUUID } from "node:crypto";
import { expect, test } from "../../src/fixtures";
import { buildCreateAccountRequest } from "../../src/support/builders";
import { expectApiError } from "../../src/support/expect-api-error";

test.describe("POST /accounts", () => {
  test("creates an account with the given owner, currency and initial balance", async ({ apiClient }) => {
    const request = buildCreateAccountRequest({ ownerName: "Ada Lovelace", currency: "USD", initialBalance: 500 });

    const account = await apiClient.createAccount(request);

    expect(account.ownerName).toBe("Ada Lovelace");
    expect(account.currency).toBe("USD");
    expect(account).toHaveBalance(500);
    expect(account.version).toBe(0);
  });

  test("rejects a blank owner name with a 400 problem detail", async ({ apiClient }) => {
    const error = await expectApiError(apiClient.createAccount(buildCreateAccountRequest({ ownerName: "" })));

    expect(error.problem).toBeProblemDetail(400);
  });

  test("rejects a currency that is not a 3-letter ISO code", async ({ apiClient }) => {
    const error = await expectApiError(apiClient.createAccount(buildCreateAccountRequest({ currency: "US" })));

    expect(error.problem).toBeProblemDetail(400);
  });

  test("rejects a negative initial balance", async ({ apiClient }) => {
    const error = await expectApiError(apiClient.createAccount(buildCreateAccountRequest({ initialBalance: -1 })));

    expect(error.problem).toBeProblemDetail(400);
  });
});

test.describe("GET /accounts", () => {
  test("lists accounts with pagination metadata", async ({ apiClient }) => {
    await apiClient.createAccount(buildCreateAccountRequest());
    await apiClient.createAccount(buildCreateAccountRequest());

    const page = await apiClient.listAccounts(0, 1);

    expect(page.content).toHaveLength(1);
    expect(page.size).toBe(1);
    expect(page.totalElements).toBeGreaterThanOrEqual(2);
    expect(page.totalPages).toBeGreaterThanOrEqual(2);
  });
});

test.describe("GET /accounts/{id}", () => {
  test("returns the account by id", async ({ apiClient, seededAccount }) => {
    const account = await apiClient.getAccount(seededAccount.id);

    expect(account.id).toBe(seededAccount.id);
    expect(account).toHaveBalance(seededAccount.balance);
  });

  test("returns 404 for an id that does not exist", async ({ apiClient }) => {
    const error = await expectApiError(apiClient.getAccount(randomUUID()));

    expect(error.problem).toBeProblemDetail(404);
  });
});

test.describe("GET /accounts/{id}/statement", () => {
  test("returns an empty page for a fresh account", async ({ apiClient, seededAccount }) => {
    const statement = await apiClient.getStatement(seededAccount.id);

    expect(statement.content).toHaveLength(0);
    expect(statement.totalElements).toBe(0);
  });

  test("lists one debit and one credit entry after a transfer", async ({ apiClient, seededAccountPair }) => {
    const [source, target] = seededAccountPair;
    await apiClient.transfer({ sourceAccountId: source.id, targetAccountId: target.id, amount: 50 }, randomUUID());

    const sourceStatement = await apiClient.getStatement(source.id);
    const targetStatement = await apiClient.getStatement(target.id);

    expect(sourceStatement.content).toHaveLength(1);
    expect(sourceStatement.content[0]?.direction).toBe("DEBIT");
    expect(targetStatement.content).toHaveLength(1);
    expect(targetStatement.content[0]?.direction).toBe("CREDIT");
  });
});
