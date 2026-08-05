export type Currency = string;

export interface AccountResponse {
  readonly id: string;
  readonly ownerName: string;
  readonly currency: Currency;
  readonly balance: number;
  readonly version: number;
}

export type LedgerDirection = "DEBIT" | "CREDIT";

export interface LedgerEntryResponse {
  readonly transferId: string;
  readonly accountId: string;
  readonly direction: LedgerDirection;
  readonly amount: number;
  readonly currency: Currency;
  readonly occurredAt: string;
}

export interface TransferResponse {
  readonly id: string;
  readonly idempotencyKey: string;
  readonly sourceAccountId: string;
  readonly targetAccountId: string;
  readonly amount: number;
  readonly currency: Currency;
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
  readonly currency: Currency;
  readonly initialBalance: number;
}

export interface TransferRequest {
  readonly sourceAccountId: string;
  readonly targetAccountId: string;
  readonly amount: number;
}

export interface ProblemDetail {
  readonly type?: string;
  readonly title?: string;
  readonly status: number;
  readonly detail?: string;
  readonly instance?: string;
  readonly errors?: readonly string[];
}
