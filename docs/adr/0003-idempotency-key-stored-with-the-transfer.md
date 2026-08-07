# 3. Idempotency key stored with the transfer

- **Status**: accepted
- **Date**: 2026-08-05

## Context

`POST /transfers` is not safe to retry blindly, and it will be retried: a timeout, a
dropped connection or an impatient user double-clicking all produce a second request
for one intended transfer. The client cannot tell a lost request from a lost response.

## Decision

`Idempotency-Key` is a **required** header. The key is persisted on the `transfers`
row under a `UNIQUE` constraint and is part of the `Transfer` aggregate as an
`IdempotencyKey` value object. `TransferMoneyService` looks the key up before doing
any work; if a transfer already exists for it, that transfer is returned as-is and no
debit or credit is applied.

The lookup alone is check-then-act, so it only covers the sequential retry. Under real
concurrency every caller misses it and they collide on the `UNIQUE` constraint, which is
the layer that actually enforces the invariant. The loser of that collision does not get
an error: `TransferMoneyService` catches the constraint violation and reads the winning
transfer back. Recovery has to happen outside the transaction that failed — a
rollback-only transaction cannot be read from — so the write lives in its own
`TransferExecutor` bean and the service that orchestrates it is deliberately not
transactional.

A replay returns **`201 Created` with the original transfer body**, the same response
the first call received.

## Consequences

- Retrying is always safe, and the client gets back the transfer id it lost, which is
  the thing it actually needed.
- The header being required rather than optional means the API cannot be used
  incorrectly by omission. It also makes the requirement contract-visible: the pact in
  `web/src/api/client.pact.test.ts` includes the header, so a provider that stopped
  demanding it would break the contract build.
- Returning `201` on a replay is arguable — the resource was not created by *this*
  request. `200 OK` would be more literal. `201` was chosen so that a replay is
  byte-for-byte indistinguishable from the original response: a retrying client that
  branches on the status code then needs no special case, which is the entire point of
  making the call idempotent. The k6 load test asserts this under concurrency, and the
  API suite asserts that two calls with the same key produce one transfer and one pair
  of ledger entries.
- The uniqueness of the key is enforced by the database, not only by the lookup, so
  two simultaneous first-attempts with the same key cannot both win — and the one that
  loses is answered with the winner's transfer rather than an error, which is what makes
  the guarantee hold under concurrency and not just under retries.
- Adopting the winner is conditional, never automatic: a constraint violation or lock
  conflict is only treated as a lost race if a transfer really is present under that key.
  Otherwise the original exception is rethrown, so an unrelated failure cannot be
  laundered into a success. `tests/concurrency/concurrent-idempotency.spec.ts` fires five
  simultaneous requests with one key and asserts a single transfer id and a single debit
  entry.
- Keys are stored forever. A production system would need a retention policy and a
  scoping rule (per client, per endpoint); this one deliberately keeps the simplest
  thing that is still correct.

## Alternatives considered

- **Deriving the key from the request body.** Rejected: two genuinely separate
  transfers of the same amount between the same accounts are legitimate, and hashing
  the body would silently swallow the second one.
- **A separate idempotency table with cached responses.** More general — it works for
  every endpoint and stores the exact response — but it adds a store to keep
  consistent with the ledger. Keeping the key on the aggregate makes "the transfer
  exists" and "the key was used" the same fact, which cannot drift.
- **Optional header.** Rejected: an idempotency mechanism nobody is forced to use is
  an idempotency mechanism that is not used.
