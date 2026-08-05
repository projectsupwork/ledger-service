# 2. Optimistic locking for concurrent debits

- **Status**: accepted
- **Date**: 2026-08-05

## Context

Two transfers debiting the same account at the same moment are the canonical way a
ledger loses money. Both transactions read a balance of 100, both check that 100 ≥ 60,
both write 40, and the account has spent 120 it never had. The read-check-write in
`Account.debit` is only an invariant if something serialises it.

## Decision

Optimistic locking: `accounts` carries a `version` column, mapped with JPA's
`@Version` on the persistence entity. The loser of a race gets an
`OptimisticLockingFailureException`, which the exception handler maps to
`409 Conflict` with `type: .../problems/concurrent-modification` and a message telling
the caller to retry.

Conflict resolution is the client's job. The service does not retry internally.

## Consequences

- Under contention the API returns 409, not a wrong balance. The concurrency spec in
  `/e2e` fires ten simultaneous debits at one account and asserts both halves: every
  failure is a `409 concurrent-modification` (never a 500, never a silent partial
  write), and the closing balance equals the opening balance minus exactly the debits
  that succeeded, whichever ones those turn out to be.
- The 409 is a real part of the contract, so a caller that ignores it will drop
  transfers. That is a deliberate trade: an invisible internal retry would hide
  contention from the very tests meant to prove the invariant holds.
- One subtlety worth recording: `OptimisticLockingFailureException` is a
  `DataAccessException`, and this project later added a broad `DataAccessException`
  handler for database outages (see the resilience work). Spring resolves handlers by
  distance in the exception hierarchy rather than declaration order, so the 409
  survived — verified empirically rather than assumed, and pinned by a test.

## Alternatives considered

- **Pessimistic locking** (`SELECT ... FOR UPDATE` on both accounts). Correct, and
  arguably simpler to reason about, but it serialises unrelated transfers that happen
  to touch a busy account and invites deadlocks unless the lock order is globally
  fixed. Optimistic locking keeps the common, uncontended path lock-free.
- **A database `CHECK (balance >= 0)` constraint.** Kept as a backstop idea, rejected
  as the primary mechanism: the failure would surface as a constraint violation deep
  in the persistence layer, far from the domain rule it represents, and would produce
  a 500 rather than a meaningful business error.
- **Serializable isolation.** Rejected: a global answer to a local problem, at a cost
  paid by every query in the service.
