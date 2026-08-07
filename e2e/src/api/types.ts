import type { components } from "./schema";

/**
 * Names the API contract in the vocabulary the suite reads in, but every shape below is
 * derived from `schema.d.ts`, which is generated from the backend's own OpenAPI
 * description (see `openapi/generate-types.mjs`). Nothing here restates the contract, so
 * nothing here can quietly disagree with it: rename a field in a Java DTO and the next
 * generation makes this file's consumers stop compiling.
 *
 * `Readonly` is applied on the way out because responses are values to assert on, never
 * state to mutate — openapi-typescript does not emit modifiers of its own.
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

/**
 * The page envelope is generated once per element type (PageResponseAccountResponse and
 * friends), which cannot express `PageResponse<T>`. Taking the envelope's own fields from
 * one of them and re-opening `content` keeps the generic call sites while still sourcing
 * the pagination fields from the spec.
 */
export type PageResponse<T> = Readonly<Omit<Schemas["PageResponseAccountResponse"], "content">> & {
  readonly content: readonly T[];
};

/** Query parameters for GET /transfers. Client-side only — not part of a response body. */
export interface ListTransfersFilter {
  readonly accountId?: string;
  readonly from?: string;
  readonly to?: string;
  readonly page?: number;
  readonly size?: number;
}
