import type { components } from "./schema";

/**
 * Derived from `schema.d.ts`, which is generated from the backend's OpenAPI description
 * (see `openapi/generate-types.mjs`). This file names the contract; it does not restate
 * it, so it cannot drift from the server or from the identical facade in /e2e.
 */
type Schemas = components["schemas"];

export type AccountResponse = Readonly<Schemas["AccountResponse"]>;
export type LedgerEntryResponse = Readonly<Schemas["LedgerEntryResponse"]>;
export type TransferResponse = Readonly<Schemas["TransferResponse"]>;
export type CreateAccountRequest = Readonly<Schemas["CreateAccountRequest"]>;
export type TransferRequest = Readonly<Schemas["TransferRequest"]>;
/** RFC 7807 error body, declared on every operation by the backend's OpenAPI customizer. */
export type ProblemDetail = Readonly<Schemas["ProblemDetail"]>;

export type CurrencyCode = Schemas["AccountResponse"]["currency"];
export type LedgerDirection = Schemas["LedgerEntryResponse"]["direction"];

/** See the /e2e facade: the generated page envelope is per-element-type, so `content` is re-opened. */
export type PageResponse<T> = Readonly<Omit<Schemas["PageResponseAccountResponse"], "content">> & {
  readonly content: readonly T[];
};
