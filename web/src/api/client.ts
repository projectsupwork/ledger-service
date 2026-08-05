import type {
  AccountResponse,
  CreateAccountRequest,
  LedgerEntryResponse,
  PageResponse,
  ProblemDetail,
  TransferRequest,
  TransferResponse,
} from "./types";

const BASE_URL = import.meta.env.VITE_API_BASE_URL ?? "http://localhost:8080";

export class ApiError extends Error {
  readonly problem: ProblemDetail;

  constructor(problem: ProblemDetail) {
    super(problem.detail ?? problem.title ?? `request failed with status ${problem.status}`);
    this.problem = problem;
  }
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch(`${BASE_URL}${path}`, {
    ...init,
    headers: {
      "Content-Type": "application/json",
      ...init?.headers,
    },
  });

  if (!response.ok) {
    const problem: ProblemDetail = await response.json().catch(() => ({ status: response.status }));
    throw new ApiError(problem);
  }

  if (response.status === 204) {
    return undefined as T;
  }

  return (await response.json()) as T;
}

export function createAccount(body: CreateAccountRequest): Promise<AccountResponse> {
  return request<AccountResponse>("/accounts", {
    method: "POST",
    body: JSON.stringify(body),
  });
}

export function listAccounts(page = 0, size = 20): Promise<PageResponse<AccountResponse>> {
  return request<PageResponse<AccountResponse>>(`/accounts?page=${page}&size=${size}`);
}

export function getAccount(id: string): Promise<AccountResponse> {
  return request<AccountResponse>(`/accounts/${id}`);
}

export function getStatement(id: string, page = 0, size = 20): Promise<PageResponse<LedgerEntryResponse>> {
  return request<PageResponse<LedgerEntryResponse>>(`/accounts/${id}/statement?page=${page}&size=${size}`);
}

export function transferMoney(body: TransferRequest, idempotencyKey: string): Promise<TransferResponse> {
  return request<TransferResponse>("/transfers", {
    method: "POST",
    headers: { "Idempotency-Key": idempotencyKey },
    body: JSON.stringify(body),
  });
}
