export type CurrencyCode = string;

export interface AccountResponse {
  readonly id: string;
  readonly ownerName: string;
  readonly currency: CurrencyCode;
  readonly balance: number;
  readonly version: number;
}

export type LedgerDirection = "DEBIT" | "CREDIT";

export interface LedgerEntryResponse {
  readonly transferId: string;
  readonly accountId: string;
  readonly direction: LedgerDirection;
  readonly amount: number;
  readonly currency: CurrencyCode;
  readonly occurredAt: string;
}

export interface TransferResponse {
  readonly id: string;
  readonly idempotencyKey: string;
  readonly sourceAccountId: string;
  readonly targetAccountId: string;
  readonly amount: number;
  readonly currency: CurrencyCode;
  readonly createdAt: string;
}

export interface PageResponse<T> {
  readonly content: readonly T[];
  readonly page: number;
  readonly size: number;
  readonly totalElements: number;
  readonly totalPages: number;
}

export interface CreateAccountRequest {
  readonly ownerName: string;
  readonly currency: CurrencyCode;
  readonly initialBalance: number;
}

export interface TransferRequest {
  readonly sourceAccountId: string;
  readonly targetAccountId: string;
  readonly amount: number;
}

export interface ListTransfersFilter {
  readonly accountId?: string;
  readonly from?: string;
  readonly to?: string;
  readonly page?: number;
  readonly size?: number;
}

/** RFC 7807 error body, as returned by the backend's exception handler. */
export interface ProblemDetail {
  readonly type?: string;
  readonly title?: string;
  readonly status: number;
  readonly detail?: string;
  readonly instance?: string;
  readonly errors?: readonly string[];
}
