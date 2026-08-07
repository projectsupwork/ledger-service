# ledger

[![CI](https://github.com/projectsupwork/ledger-service/actions/workflows/ci.yml/badge.svg)](https://github.com/projectsupwork/ledger-service/actions/workflows/ci.yml)

**A double-entry ledger service and the test framework that proves it works.**

A Java backend enforces real financial invariants — balances never go negative, every
transfer produces a debit and a credit that sum to zero, transfers are idempotent,
concurrent debits stay consistent — and a TypeScript + Playwright framework verifies
them through both the API and the browser. The interesting part is not the CRUD; it is
that every rule above is asserted by a test that fails when the rule is removed.

## Architecture

```mermaid
flowchart LR
    subgraph tests["Verification"]
        pw["Playwright<br/>API · UI · concurrency · a11y · resilience"]
        pact["Pact<br/>consumer + provider"]
        k6["k6<br/>load"]
    end

    subgraph runtime["docker compose"]
        web["web<br/>React + Vite + TS<br/>:5173"]
        api["backend<br/>Java 21 + Spring Boot 3<br/>:8080"]
        db[("PostgreSQL 16<br/>+ Flyway")]
    end

    web -->|"REST, application/json"| api
    api --> db

    pw --> web
    pw --> api
    k6 --> api
    pact -. "contract, no running stack" .-> web
    pact -. "replayed against controllers" .-> api
```

The backend is hexagonal, and the boundary is load-bearing rather than decorative:

```mermaid
flowchart TB
    subgraph in["adapter/in/web"]
        ctrl["Controllers · DTOs<br/>RFC 7807 handler"]
    end
    subgraph app["application"]
        uc["Use case services<br/>@Transactional"]
    end
    subgraph dom["domain"]
        model["Account · Transfer · LedgerEntry<br/>Money · AccountId · IdempotencyKey"]
    end
    subgraph out["adapter/out/persistence"]
        jpa["JPA entities · repositories"]
    end

    ctrl --> uc
    uc --> model
    uc -->|"port/out interfaces"| jpa
    jpa -->|"maps to/from"| model
```

`domain/` carries no framework annotations at all, so the invariants cannot be
bypassed by the ORM — see [ADR 0001](docs/adr/0001-hexagonal-architecture-with-a-framework-free-domain.md).

## Running everything

```bash
docker compose up -d --build --wait      # postgres + backend + web, waits for health
cd e2e && npm ci && npx playwright install --with-deps chromium && npm test
```

The web app is served at <http://localhost:5173> and the API at
<http://localhost:8080>. `npx playwright show-report` opens the run above.

## Testing strategy

The suite is a framework, not a folder of scripts. The decisions behind it:

**Page Objects hold no assertions.** A page object exposes locators and actions —
`accountsListPage.rowFor(id)`, `transferPage.submit(...)` — and returns state. Every
`expect` lives in the spec. Assertions inside page objects make failures read as
"something in the page object broke" and quietly prevent one page from being reused by
a test with different expectations.

**Test data is seeded through the API, never through the UI.** Creating an account by
filling in a form makes every unrelated test depend on the create-account screen, and
turns a one-line failure into a cascade. The `seededAccount` and `seededAccountPair`
fixtures call the typed API client directly; the UI is exercised only by the assertions
that are actually about the UI.

**Isolation comes from unique data, not from cleanup.** Every fixture creates its own
accounts with fresh UUIDs, so specs share a database without sharing state and the
suite runs fully parallel. There is no truncate-between-tests step to forget, and a
failed test leaves its data behind for inspection instead of racing a teardown.

**The API client is typed and shared.** `LedgerApiClient` wraps Playwright's
`APIRequestContext`, so API calls appear in traces and reports like any other step, and
the response shapes are checked by the compiler rather than by `as any`. Its `raw()`
escape hatch exists for negative-path tests that need the untyped response.

**Custom matchers carry the domain vocabulary.** `expect(account).toHaveBalance(120)`
and `expect(problem).toBeProblemDetail(422, "insufficient balance")` produce failure
messages in the language of the ledger, and stop RFC 7807 assertions from being
re-hand-rolled in fifteen specs.

**Idempotency is verified by its effects, not by its response.** The API suite sends the
same `Idempotency-Key` twice and asserts both halves: the second call returns the *same*
transfer id, and the source account's statement still holds exactly one entry — a
replay that returned the right id while writing a second ledger entry would pass the
obvious assertion and still be a bug. The load test re-asserts it under concurrency:
one iteration in ten is a deliberate replay.

**Concurrency is asserted from both sides.** Ten simultaneous debits on one account: the
closing balance must equal the opening balance minus exactly the debits that succeeded,
and every failure must be a retryable `409`, never a `500` and never a partial write.
The test does not assume *how many* win, because that would be asserting the scheduler.

**Projects separate what must not share a runner.** The `api` project needs no browser
and points at the API's base URL; the `ui` project runs the UI, integration,
concurrency and accessibility specs in Chromium. Both run in parallel. `resilience` is
a third project with `fullyParallel: false`, excluded from the default run, because it
stops the database and would take every other test down with it. A fourth, `mobile`,
replays the UI specs on a Pixel 5 viewport.

**Mobile-web is a viewport, not a copy of the suite.** The `mobile` project reruns the
UI specs only — the integration, concurrency and accessibility specs assert on behaviour
that does not change with screen width. Rerunning flows on a phone would prove little on
its own, though: a locator can be visible and still sit off the side of the screen behind
a sideways scroll. So the UI specs also carry a layout assertion that measures the
document against the viewport and names the elements sticking out.

**Every scan is proved non-vacuous.** The accessibility scans reported zero violations
on the first run, which is exactly when a scan is worth distrusting — so violations
were injected into the DOM to confirm they were caught. The layout check passed on every
screen at 393px, so a 1200px block was injected to watch it fail and name the culprit.
Same for the contract test: the provider was deliberately broken to watch the
verification fail.

![Playwright HTML report](docs/images/playwright-report.png)

## Layout

| Path | What it is |
|---|---|
| `backend/` | Java 21 + Spring Boot 3, hexagonal architecture, PostgreSQL + Flyway |
| `web/` | React + Vite + TypeScript, deliberately minimal — test surface for Playwright, and the Pact consumer |
| `e2e/` | TypeScript-strict Playwright framework: fixtures, typed API client, Page Objects |
| `perf/` | k6 load test for `POST /transfers`, in TypeScript, run on demand |
| `openapi/` | The backend's OpenAPI description, plus the generator that turns it into the TypeScript types `web/` and `e2e/` share |
| `docs/adr/` | The three architectural decisions that were genuinely arguable |
| `.github/workflows/` | CI: builds, tests, brings the stack up, runs the full suite |

## API

| Endpoint | Notes |
|---|---|
| `POST /accounts` | Opens an account with an initial balance |
| `GET /accounts?page=&size=` | Paginated, newest first |
| `GET /accounts/{id}` | |
| `GET /accounts/{id}/statement?page=&size=` | Ledger entries for the account |
| `POST /transfers` | `Idempotency-Key` header **required** ([ADR 0003](docs/adr/0003-idempotency-key-stored-with-the-transfer.md)) |
| `GET /transfers?accountId=&from=&to=&page=&size=` | |
| `GET /actuator/health` | |

Business failures respond as `application/problem+json` (RFC 7807), including during a
database outage — the one moment a client is most likely to be handed an unparseable
error body.

### Shared types, generated not written

`web/` and `e2e/` used to describe the same HTTP contract in two hand-written files, and
had already started to disagree — the same field was `CurrencyCode` in one and `Currency`
in the other. Both now derive their types from the backend's own OpenAPI description,
published by springdoc at `/v3/api-docs`:

```bash
docker compose up -d --wait                 # the spec comes from a running backend
cd e2e && npm run generate:types            # → openapi/openapi.json, e2e/src/api/schema.d.ts
cd ../web && npm run generate:types         # → web/src/api/schema.d.ts
```

The spec and the generated types are committed, and CI regenerates them against the stack
it has just started and fails on any diff. So the contract cannot change on one side
without the other side's build saying so.

`src/api/types.ts` survives in each package as a thin facade that names the shapes and
adds `readonly`; it restates nothing. Errors are in the description too — an OpenAPI
customizer declares the RFC 7807 `ProblemDetail` on every operation, because the error
shape is part of this API's contract rather than a footnote to it.

## Contract testing

The frontend and the backend are verified against each other without ever running them
together, using [Pact](https://docs.pact.io):

```bash
cd web && npm ci && npm run test:pact   # consumer: writes web/pacts/*.json
cd ../backend && mvn -B -Ppact test     # provider: replays it against the controllers
```

The consumer test drives the *real* `web/src/api/client.ts` against a Pact mock server,
so the contract describes the code that actually ships. The provider test replays the
resulting pact against the real controllers, DTOs and exception handler through
MockMvc, with the application ports mocked — the contract under test is the HTTP one,
and that is decided entirely by the web adapter. Both halves run in one CI job, since
the pact is the output of the first and the input of the second.

## Load test

```bash
docker compose --profile perf run --rm k6 run scenarios/transfers.ts
```

Holds `POST /transfers` to p95 and error-rate thresholds while checking that idempotent
replays and conservation of value survive the load. On demand only — load numbers from
a shared CI runner are too noisy to gate a merge. See [`perf/README.md`](perf/README.md).

## Resilience

```bash
cd e2e && npm run test:resilience        # stops the database mid-flight
```

Kills PostgreSQL underneath a running API and asserts that the service degrades into a
retryable `503` with an intact problem+json body instead of hanging or corrupting
state. Writing it surfaced three real defects in the backend: a 30-second hang on a
dead pool, a `500` where a `503` belonged, and the loss of the RFC 7807 contract
exactly when things were going wrong.

## Further reading

- [`e2e/README.md`](e2e/README.md) — the Playwright framework's design in detail
- [`docs/adr/`](docs/adr/) — architectural decisions and the alternatives rejected
- [`CONTRIBUTING.md`](CONTRIBUTING.md) — pull request flow and local checks

## License

MIT — see [LICENSE](LICENSE).
