import type { APIRequestContext, APIResponse } from "@playwright/test";
import type {
  AccountResponse,
  CreateAccountRequest,
  LedgerEntryResponse,
  ListTransfersFilter,
  PageResponse,
  ProblemDetail,
  TransferRequest,
  TransferResponse,
} from "./types";

/** Thrown by the typed methods when the backend responds with a non-2xx status. */
export class LedgerApiError extends Error {
  constructor(
    readonly status: number,
    readonly problem: ProblemDetail,
  ) {
    super(problem.detail ?? problem.title ?? `request failed with status ${status}`);
    this.name = "LedgerApiError";
  }
}

/**
 * Typed wrapper around the ledger REST API, built on Playwright's APIRequestContext
 * so calls share tracing/reporting with the rest of the run. Used both by API-level
 * tests and to seed state for UI tests, per the "no seeding by clicking" rule.
 */
export class LedgerApiClient {
  constructor(private readonly request: APIRequestContext) {}

  /** Low-level escape hatch for negative-path tests that need the raw response. */
  raw(): APIRequestContext {
    return this.request;
  }

  async createAccount(body: CreateAccountRequest): Promise<AccountResponse> {
    const response = await this.request.post("/accounts", { data: body });
    return this.unwrap<AccountResponse>(response);
  }

  async listAccounts(page = 0, size = 20): Promise<PageResponse<AccountResponse>> {
    const response = await this.request.get("/accounts", { params: { page, size } });
    return this.unwrap<PageResponse<AccountResponse>>(response);
  }

  async getAccount(id: string): Promise<AccountResponse> {
    const response = await this.request.get(`/accounts/${id}`);
    return this.unwrap<AccountResponse>(response);
  }

  async getStatement(id: string, page = 0, size = 20): Promise<PageResponse<LedgerEntryResponse>> {
    const response = await this.request.get(`/accounts/${id}/statement`, { params: { page, size } });
    return this.unwrap<PageResponse<LedgerEntryResponse>>(response);
  }

  async transfer(body: TransferRequest, idempotencyKey: string): Promise<TransferResponse> {
    const response = await this.request.post("/transfers", {
      data: body,
      headers: { "Idempotency-Key": idempotencyKey },
    });
    return this.unwrap<TransferResponse>(response);
  }

  async listTransfers(filter: ListTransfersFilter = {}): Promise<PageResponse<TransferResponse>> {
    const response = await this.request.get("/transfers", {
      params: { page: 0, size: 20, ...filter },
    });
    return this.unwrap<PageResponse<TransferResponse>>(response);
  }

  private async unwrap<T>(response: APIResponse): Promise<T> {
    if (!response.ok()) {
      const problem = (await response.json().catch(() => ({ status: response.status() }))) as ProblemDetail;
      throw new LedgerApiError(response.status(), problem);
    }
    return (await response.json()) as T;
  }
}
