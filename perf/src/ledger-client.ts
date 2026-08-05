import http, { type RefinedResponse, type ResponseType } from "k6/http";
import { config } from "./config.ts";
import type { AccountResponse } from "./types.ts";

type Tags = Record<string, string>;

const JSON_HEADERS: Record<string, string> = { "Content-Type": "application/json" };

/**
 * Thin typed wrapper over k6/http, mirroring the role `LedgerApiClient` plays in
 * `/e2e`: the scenario file describes load shape and assertions, never URLs or
 * header plumbing. `name` tags keep k6's per-endpoint aggregation from exploding
 * into one row per account id.
 */
export const ledger = {
  createAccount(ownerName: string, initialBalance: number, tags: Tags = {}): AccountResponse {
    const response = http.post(
      `${config.baseUrl}/accounts`,
      JSON.stringify({ ownerName, currency: config.currency, initialBalance }),
      { headers: JSON_HEADERS, tags: { ...tags, name: "POST /accounts" } },
    );
    return expectStatus<AccountResponse>(response, 201, "create account");
  },

  getAccount(id: string, tags: Tags = {}): AccountResponse {
    const response = http.get(`${config.baseUrl}/accounts/${id}`, {
      tags: { ...tags, name: "GET /accounts/{id}" },
    });
    return expectStatus<AccountResponse>(response, 200, "get account");
  },

  /** Raw response on purpose: the scenario checks status and latency itself. */
  transfer(
    sourceAccountId: string,
    targetAccountId: string,
    amount: number,
    idempotencyKey: string,
    tags: Tags = {},
  ): RefinedResponse<ResponseType | undefined> {
    return http.post(
      `${config.baseUrl}/transfers`,
      JSON.stringify({ sourceAccountId, targetAccountId, amount }),
      {
        headers: { ...JSON_HEADERS, "Idempotency-Key": idempotencyKey },
        tags: { ...tags, name: "POST /transfers" },
      },
    );
  },
};

/** Parses a JSON body, or throws with the raw payload — a silent `null` here would
 * surface much later as an unreadable "cannot read property of null". */
export function parseJson<T>(response: RefinedResponse<ResponseType | undefined>, context: string): T {
  const body = response.body;
  if (typeof body !== "string") {
    throw new Error(`${context}: expected a text body, got ${typeof body}`);
  }
  return JSON.parse(body) as T;
}

function expectStatus<T>(
  response: RefinedResponse<ResponseType | undefined>,
  expected: number,
  context: string,
): T {
  if (response.status !== expected) {
    throw new Error(`${context}: expected ${expected}, got ${response.status} — ${String(response.body)}`);
  }
  return parseJson<T>(response, context);
}
