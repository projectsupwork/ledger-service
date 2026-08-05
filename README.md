# ledger

[![CI](https://github.com/projectsupwork/ledger-service/actions/workflows/ci.yml/badge.svg)](https://github.com/projectsupwork/ledger-service/actions/workflows/ci.yml)

A double-entry ledger service and the test framework that proves it works.

A Java backend enforces real financial invariants — balances never go negative,
every transfer produces a debit and a credit that sum to zero, transfers are
idempotent, concurrent debits stay consistent — and a TypeScript + Playwright
framework verifies them through both the API and the browser.

## Layout

| Path | What it is |
|---|---|
| `backend/` | Java 21 + Spring Boot 3, hexagonal architecture, PostgreSQL + Flyway |
| `web/` | React + Vite + TypeScript, deliberately minimal — test surface for Playwright, and the Pact consumer |
| `e2e/` | TypeScript-strict Playwright framework: fixtures, typed API client, Page Objects |
| `perf/` | k6 load test for `POST /transfers`, in TypeScript, run on demand |
| `.github/workflows/` | CI: builds, tests, brings the stack up, runs the full suite |

## Running everything

```bash
docker compose up -d --build --wait   # postgres + backend + web
cd e2e && npm ci && npx playwright install --with-deps chromium
npm test
```

The web app is served at <http://localhost:5173> and the API at
<http://localhost:8080>.

See [`e2e/README.md`](e2e/README.md) for the test framework's design decisions.

## Contract testing

The frontend and the backend are verified against each other without ever running
them together, using [Pact](https://docs.pact.io):

```bash
cd web && npm ci && npm run test:pact   # consumer: writes web/pacts/*.json
cd ../backend && mvn -B -Ppact test     # provider: replays it against the controllers
```

The consumer test drives the *real* `web/src/api/client.ts` against a Pact mock
server, so the contract describes the code that actually ships. The provider test
(`LedgerApiProviderPactTest`) replays the resulting pact against the real controllers,
DTOs and RFC 7807 exception handler through MockMvc, with the application ports
mocked — the contract under test is the HTTP one, and that is decided entirely by the
web adapter.

Both halves run in one CI job, since the pact is the output of the first and the input
of the second. The provider test is excluded from the default `mvn test` and enabled
by the `pact` profile, so the ordinary unit-test run never depends on a file the
frontend has to generate first.

Verified non-vacuous: renaming `TransferResponse.idempotencyKey` on the provider makes
the verification fail with `Actual map is missing the following keys: idempotencyKey`.

## Load test

```bash
docker compose --profile perf run --rm k6 run scenarios/transfers.ts
```

Runs against the stack above and holds `POST /transfers` to p95/error-rate
thresholds while checking that idempotent replays and conservation of value survive
the load. See [`perf/README.md`](perf/README.md).
