/**
 * Minimal, self-contained view of the ledger API payloads this load test touches.
 * Deliberately not shared with `/e2e`: k6 runs its own bundler and the two suites
 * should be independently runnable.
 */

export interface AccountResponse {
  readonly id: string;
  readonly ownerName: string;
  readonly currency: string;
  readonly balance: number;
  readonly version: number;
}

export interface TransferResponse {
  readonly id: string;
  readonly idempotencyKey: string;
  readonly sourceAccountId: string;
  readonly targetAccountId: string;
  readonly amount: number;
  readonly currency: string;
  readonly createdAt: string;
}

export interface AccountPair {
  readonly sourceId: string;
  readonly targetId: string;
}

/** Value returned by `setup()` and handed to every VU and to `teardown()`. */
export interface SetupData {
  /** Unique per run, so idempotency keys never collide with a previous run's rows. */
  readonly runId: string;
  readonly pairs: readonly AccountPair[];
}
