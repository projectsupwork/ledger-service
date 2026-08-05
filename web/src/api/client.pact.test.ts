import path from "node:path";
import { MatchersV3, PactV3, SpecificationVersion } from "@pact-foundation/pact";
import { afterEach, describe, expect, it, vi } from "vitest";

/**
 * Consumer contract for the ledger API.
 *
 * These are not tests of the backend — nothing here asserts that a transfer moves
 * money. They pin down the far narrower thing a contract test is for: the shape of
 * the requests this frontend actually sends, and the parts of the response it
 * actually reads. The generated pact is then replayed against the real provider in
 * `backend/.../LedgerApiProviderPactTest`, so a rename on either side breaks a build
 * instead of a screen.
 *
 * Every interaction drives the *real* `src/api/client.ts`. Hand-writing `fetch` calls
 * here would produce a contract for code nobody ships.
 */

const { atLeastOneLike, decimal, integer, regex, string, uuid } = MatchersV3;

const SOURCE_ID = "3f2a1b4c-5d6e-4f70-8a91-b2c3d4e5f601";
const TARGET_ID = "3f2a1b4c-5d6e-4f70-8a91-b2c3d4e5f602";
const TRANSFER_ID = "3f2a1b4c-5d6e-4f70-8a91-b2c3d4e5f603";

const JSON_CONTENT_TYPE = regex("application/json(;.*)?", "application/json");
const PROBLEM_CONTENT_TYPE = regex("application/problem\\+json(;.*)?", "application/problem+json");
/** Jackson renders Instant as ISO-8601 UTC, with or without a fractional part. */
const ISO_INSTANT = regex("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z", "2026-08-05T10:15:30Z");

const accountBody = {
  id: uuid(SOURCE_ID),
  ownerName: string("Ada Lovelace"),
  currency: regex("[A-Z]{3}", "USD"),
  balance: decimal(1000.0),
  version: integer(3),
};

const pact = new PactV3({
  consumer: "ledger-web",
  provider: "ledger-api",
  dir: path.resolve(process.cwd(), "pacts"),
  spec: SpecificationVersion.SPECIFICATION_VERSION_V3,
  logLevel: "warn",
});

/**
 * Re-imports the client bound to the mock server's (random) port. The base URL is
 * read once at module load, so the module registry has to be reset per interaction —
 * this keeps the production code free of a test-only injection seam.
 */
async function clientAgainst(baseUrl: string): Promise<typeof import("./client")> {
  vi.stubEnv("VITE_API_BASE_URL", baseUrl);
  vi.resetModules();
  return import("./client");
}

afterEach(() => {
  vi.unstubAllEnvs();
});

describe("ledger API consumer contract", () => {
  it("lists the first page of accounts", async () => {
    await pact
      .given("two accounts exist")
      .uponReceiving("a request for the first page of accounts")
      .withRequest({ method: "GET", path: "/accounts", query: { page: "0", size: "20" } })
      .willRespondWith({
        status: 200,
        headers: { "Content-Type": JSON_CONTENT_TYPE },
        body: {
          content: atLeastOneLike(accountBody),
          page: integer(0),
          size: integer(20),
          totalElements: integer(2),
          totalPages: integer(1),
        },
      })
      .executeTest(async (mockServer) => {
        const { listAccounts } = await clientAgainst(mockServer.url);
        const result = await listAccounts();

        expect(result.content[0]?.ownerName).toBe("Ada Lovelace");
        expect(result.totalElements).toBe(2);
      });
  });

  it("fetches a single account", async () => {
    await pact
      .given("an account exists", { id: SOURCE_ID })
      .uponReceiving("a request for one account")
      .withRequest({ method: "GET", path: `/accounts/${SOURCE_ID}` })
      .willRespondWith({
        status: 200,
        headers: { "Content-Type": JSON_CONTENT_TYPE },
        body: accountBody,
      })
      .executeTest(async (mockServer) => {
        const { getAccount } = await clientAgainst(mockServer.url);
        const account = await getAccount(SOURCE_ID);

        expect(account.id).toBe(SOURCE_ID);
      });
  });

  it("fetches an account statement", async () => {
    await pact
      .given("an account has a ledger entry", { id: SOURCE_ID })
      .uponReceiving("a request for an account statement")
      .withRequest({
        method: "GET",
        path: `/accounts/${SOURCE_ID}/statement`,
        query: { page: "0", size: "20" },
      })
      .willRespondWith({
        status: 200,
        headers: { "Content-Type": JSON_CONTENT_TYPE },
        body: {
          content: atLeastOneLike({
            transferId: uuid(TRANSFER_ID),
            accountId: uuid(SOURCE_ID),
            // The UI branches on this value, so it is pinned to the two legal ones.
            direction: regex("DEBIT|CREDIT", "DEBIT"),
            amount: decimal(25.5),
            currency: regex("[A-Z]{3}", "USD"),
            occurredAt: ISO_INSTANT,
          }),
          page: integer(0),
          size: integer(20),
          totalElements: integer(1),
          totalPages: integer(1),
        },
      })
      .executeTest(async (mockServer) => {
        const { getStatement } = await clientAgainst(mockServer.url);
        const statement = await getStatement(SOURCE_ID);

        expect(statement.content[0]?.direction).toBe("DEBIT");
      });
  });

  it("creates an account", async () => {
    await pact
      .given("the ledger accepts new accounts")
      .uponReceiving("a request to open an account")
      .withRequest({
        method: "POST",
        path: "/accounts",
        headers: { "Content-Type": "application/json" },
        body: { ownerName: "Ada Lovelace", currency: "USD", initialBalance: 1000 },
      })
      .willRespondWith({
        status: 201,
        headers: { "Content-Type": JSON_CONTENT_TYPE },
        body: accountBody,
      })
      .executeTest(async (mockServer) => {
        const { createAccount } = await clientAgainst(mockServer.url);
        const account = await createAccount({
          ownerName: "Ada Lovelace",
          currency: "USD",
          initialBalance: 1000,
        });

        expect(account.version).toBe(3);
      });
  });

  it("transfers money, carrying the idempotency key", async () => {
    await pact
      .given("two accounts exist with funds", { sourceId: SOURCE_ID, targetId: TARGET_ID })
      .uponReceiving("a transfer request")
      .withRequest({
        method: "POST",
        path: "/transfers",
        // The header is the whole point of the endpoint's contract: without it the
        // backend rejects the request, so it belongs in the pact.
        headers: { "Content-Type": "application/json", "Idempotency-Key": "e2e-key-1" },
        body: { sourceAccountId: SOURCE_ID, targetAccountId: TARGET_ID, amount: 25.5 },
      })
      .willRespondWith({
        status: 201,
        headers: { "Content-Type": JSON_CONTENT_TYPE },
        body: {
          id: uuid(TRANSFER_ID),
          idempotencyKey: string("e2e-key-1"),
          sourceAccountId: uuid(SOURCE_ID),
          targetAccountId: uuid(TARGET_ID),
          amount: decimal(25.5),
          currency: regex("[A-Z]{3}", "USD"),
          createdAt: ISO_INSTANT,
        },
      })
      .executeTest(async (mockServer) => {
        const { transferMoney } = await clientAgainst(mockServer.url);
        const transfer = await transferMoney(
          { sourceAccountId: SOURCE_ID, targetAccountId: TARGET_ID, amount: 25.5 },
          "e2e-key-1",
        );

        expect(transfer.id).toBe(TRANSFER_ID);
      });
  });

  it("surfaces an RFC 7807 problem when the source account is short", async () => {
    await pact
      .given("the source account has insufficient funds", { sourceId: SOURCE_ID, targetId: TARGET_ID })
      .uponReceiving("a transfer request for more than the balance")
      .withRequest({
        method: "POST",
        path: "/transfers",
        headers: { "Content-Type": "application/json", "Idempotency-Key": "e2e-key-2" },
        body: { sourceAccountId: SOURCE_ID, targetAccountId: TARGET_ID, amount: 999999 },
      })
      .willRespondWith({
        status: 422,
        headers: { "Content-Type": PROBLEM_CONTENT_TYPE },
        body: {
          type: regex("https://ledger\\.portfolio\\.dev/problems/.+", "https://ledger.portfolio.dev/problems/insufficient-balance"),
          title: string("Unprocessable Entity"),
          status: integer(422),
          detail: string("account 3f2a1b4c-5d6e-4f70-8a91-b2c3d4e5f601 has insufficient balance"),
        },
      })
      .executeTest(async (mockServer) => {
        const { ApiError, transferMoney } = await clientAgainst(mockServer.url);

        // The UI renders `problem.detail`, so the error path is part of the contract
        // just as much as the happy path.
        await expect(
          transferMoney(
            { sourceAccountId: SOURCE_ID, targetAccountId: TARGET_ID, amount: 999999 },
            "e2e-key-2",
          ),
        ).rejects.toBeInstanceOf(ApiError);
      });
  });
});
