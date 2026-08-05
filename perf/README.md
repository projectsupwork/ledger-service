# Performance tests

A [k6](https://k6.io) load test for `POST /transfers` — the only write path in the
ledger that has to hold an invariant (double entry, non-negative balance, idempotency)
while several requests are in flight at once.

Written in TypeScript, type-checked with the same `strict` settings as `/e2e` and
`/web`. k6 runs `.ts` files natively, so there is no build step; `npm run typecheck`
is what keeps the types honest, since k6 itself only strips them.

```
perf/
  scenarios/transfers.ts   load profile, thresholds, checks
  src/config.ts            every knob, read from the environment
  src/ledger-client.ts     typed wrapper over k6/http
  src/types.ts             the API payloads this test touches
```

## Running it

The stack must be up first. k6 runs as a profile-gated compose service, so it joins
the compose network and reaches the backend by service name — the same command works
on Windows and on a Linux CI runner:

```bash
docker compose up -d --build --wait
docker compose --profile perf run --rm k6 run scenarios/transfers.ts
```

Everything is overridable without touching the script:

```bash
VUS=25 DURATION=2m P95_MS=400 \
  docker compose --profile perf run --rm k6 run scenarios/transfers.ts
```

Add `--summary-export=summary.json` to get a machine-readable result (this is what
CI uploads as an artifact).

## Design decisions

**Two phases, only one measured.** A cold JVM would otherwise decide the p95. The
`warmup` scenario runs first at low concurrency and is untagged for thresholds; the
`steady` scenario starts after it, and *every* threshold is scoped to
`{phase:steady}`. The warm-up traffic still shows up in the totals, so it is visible,
just not judged.

**One account pair per VU.** This test measures the service's throughput, not lock
contention on a single row. Contention is a correctness property, and it is covered
deterministically by the concurrency specs in `/e2e` — a load test is the wrong tool
to assert it, because the failure rate depends on timing.

The pairs are sized to the *allocated* VU count, warm-up included. The first run of
this script sized them to the steady VU count alone; k6 numbers VUs across the whole
test, so the two highest-numbered VUs wrapped onto pairs that were already in use and
16% of iterations lost optimistic-lock races (`409`) against the test itself. The
`transfer_conflict` counter exists so that failure mode names itself next time instead
of hiding inside a generic error rate.

**Idempotency is exercised under load, not just in unit tests.** One iteration in ten
replays the previous key. The replay must come back with the same transfer; if it does
not, `idempotency_replay_mismatch` trips a `count==0` threshold with `abortOnFail`,
because that is a correctness bug and there is no point measuring latency after it.

**Teardown checks conservation of value.** Whatever the load did, `source + target`
must still equal the funded amount for every pair. A load test that moves money and
never checks the money is just a traffic generator.

**Keys are derived, not random.** `runId` (from `setup`) plus VU and iteration number
makes them unique across runs and within a run, with no crypto call and no shared
counter on the hot path.

## Thresholds

| Metric | Threshold | Why |
|---|---|---|
| `transfer_duration{phase:steady}` | `p(95) < 250ms`, `p(99) < 500ms` | Regression alarm, not a benchmark |
| `transfer_success{phase:steady}` | `rate > 0.99` | Under isolated load, transfers should simply succeed |
| `http_req_failed{phase:steady}` | `rate < 0.01` | Same bar, seen from the transport side |
| `idempotency_replay_mismatch` | `count == 0`, aborts the run | Correctness, not performance |

The latency numbers are deliberately loose relative to what the service actually does.
At the default profile (10 VUs, 30s), measured rather than guessed:

| Environment | p95 | p99 | Throughput | Errors |
|---|---|---|---|---|
| Laptop, whole stack in Docker Desktop | 9–73ms across runs | 16–88ms | 500–1200 /s | 0 |
| GitHub Actions `ubuntu-latest` | 39ms | 126ms | 654 /s | 0 |

That spread *is* the reason for the headroom: the same code measured eight times
faster on one run than another on the same machine, and a shared CI runner is noisier
still. A threshold that fails on a noisy neighbour teaches everyone to ignore the job.
These catch an order-of-magnitude regression, which is the regression worth catching
here.

## In CI

Performance runs on demand, not on every push: `.github/workflows/performance.yml` is
`workflow_dispatch`-only, with VUs, duration and thresholds as inputs. Load tests on a
shared runner produce numbers too noisy to gate a merge, and a gate people learn to
ignore is worse than no gate.

```bash
gh workflow run performance.yml -f vus=20 -f duration=1m
```
