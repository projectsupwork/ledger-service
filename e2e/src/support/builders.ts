import { randomUUID } from "node:crypto";
import type { CreateAccountRequest, TransferRequest } from "../api/types";

/** Short unique suffix for names that must not collide across parallel workers. */
function uniqueSuffix(): string {
  return randomUUID().slice(0, 8);
}

export function buildCreateAccountRequest(overrides: Partial<CreateAccountRequest> = {}): CreateAccountRequest {
  return {
    ownerName: `Test Owner ${uniqueSuffix()}`,
    currency: "USD",
    initialBalance: 1000,
    ...overrides,
  };
}

export function buildTransferRequest(overrides: Partial<TransferRequest> = {}): TransferRequest {
  return {
    sourceAccountId: randomUUID(),
    targetAccountId: randomUUID(),
    amount: 100,
    ...overrides,
  };
}

export function buildIdempotencyKey(): string {
  return randomUUID();
}
