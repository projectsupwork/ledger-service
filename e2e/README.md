# e2e

A test framework, not a folder of scripts. TypeScript strict + Playwright,
exercising the ledger `/backend` and `/web` together.

## Running

```bash
npm install
npx playwright install --with-deps chromium

# from the repo root: start the backend + database, and the web app
docker compose up -d
npm --prefix ../web run dev

npm test            # api + ui
npm run test:api    # API-only, no browser needed
npm run test:ui     # UI, integration, concurrency and a11y specs, Desktop Chrome
npm run test:mobile # the UI specs again, on a Pixel 5 viewport
npm run typecheck
npm run report
```

`test:mobile` is separate rather than folded into `npm test`: a phone-only failure
should be legible as one, and CI runs it as its own step for the same reason.

Base URLs default to `http://localhost:8080` (API) and `http://localhost:5173`
(web); override with `API_BASE_URL` / `WEB_BASE_URL`.

## Layout

```
src/
  api/        Typed LedgerApiClient (wraps Playwright's APIRequestContext);
              schema.d.ts is generated, types.ts only names what it exports
  pages/      Page Objects — locators and actions only, no assertions
  fixtures/   Custom test.extend(): apiClient, seeded accounts, Page Objects
  support/    Data builders and custom matchers (toHaveBalance, toBeProblemDetail)
tests/
  api/            Contract tests: success/error shapes, validation, idempotency, paging
  ui/             Functional flows on each screen, plus a responsive-layout check;
                  run twice — Desktop Chrome and a Pixel 5 viewport
  integration/    A flow driven through the UI, verified through the API, and back
  concurrency/    Concurrent debits on one account
  a11y/           axe-core scans of every screen
  resilience/     Database outage: degradation and state integrity
```

`npm test` deliberately excludes the resilience project — it stops the
database, which would break every other test sharing the stack. Run it with
`npm run test:resilience`, as CI does in its own step after the main suite.

## Regenerating the API types

`src/api/schema.d.ts` is generated from the backend's OpenAPI description, not written.
Regenerate it whenever a DTO or endpoint changes on the backend, with the stack running:

```bash
npm run generate:types    # needs the backend up; also refreshes openapi/openapi.json
```

Both the spec and the generated file are committed, and CI fails if regenerating there
produces a diff — a backend change that never reached the suite's types is a build
failure, not a surprise at runtime.

## Design decisions

- **Fixtures over `beforeEach`.** `apiClient`, `seededAccount` and the Page
  Objects are `test.extend` fixtures, not setup code duplicated per file.
  Each fixture is independently composable and torn down by Playwright.
- **Seed through the API, never by clicking.** UI tests get their accounts
  and transfers from `apiClient`, matching the rule that Page Objects create
  no data — a UI test failure means the UI is broken, not that seeding is
  flaky.
- **Page Objects expose actions, not assertions.** Locators and interactions
  live on the Page Object; `expect` calls live in the test, so a Page Object
  never hides why a test failed.
- **`apiClient` owns its own request context**, pinned to `API_BASE_URL`
  rather than the `ui` project's `baseURL` (which points at the web app) —
  otherwise API calls from a UI test would resolve against the wrong origin.
- **Idempotency is tested at the contract level**: replaying a `POST
  /transfers` with the same `Idempotency-Key` must return the original
  transfer and must not create a second ledger entry.
- **Accessibility scans run on populated screens and fail only on serious
  or critical findings.** Scanning an empty table or an error state that
  never rendered would pass trivially, so each scan seeds data first and
  waits for the real content. Minor and moderate findings are surfaced but
  do not break the build — a suite that cries wolf gets ignored.
- **The resilience test asserts on degradation, not just on failure.** Any
  API returns *something* when its database dies; what matters is that it
  returns `503` (retryable) rather than `500`, keeps the problem+json
  contract, fails in seconds rather than tens of seconds, and — the real
  invariant — leaves no partial write behind. It restores the database in
  `afterEach`, so a red assertion never leaves the stack broken.
- **The concurrency test asserts on outcomes, not on all requests
  succeeding.** The account aggregate uses optimistic locking with no
  automatic retry, so some concurrent debits are expected to lose the race
  and come back as `409 concurrent-modification`. The test sums only the
  transfers that actually succeeded and asserts the final balance matches
  that sum exactly and never goes negative — that's the invariant, not "all
  N requests must succeed."
