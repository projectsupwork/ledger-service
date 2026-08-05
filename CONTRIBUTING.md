# Contributing

## Pull request flow

1. Branch from `master`: `git checkout -b feat/short-description`.
2. Make the change **and the test that would have caught its absence**. A change to
   the API surface also changes the pact in `web/src/api/client.pact.test.ts`.
3. Run what CI runs, locally, before pushing (see below).
4. Open a PR against `master` and fill in the template. Keep it small enough that a
   reviewer can hold the whole diff in their head.
5. Merge once CI is green. There is no "fix it in a follow-up" path for a red pipeline.

## Running the checks

```bash
docker compose up -d --build --wait     # postgres + backend + web

cd backend && mvn -B verify             # unit + Testcontainers integration tests
cd ../web  && npm ci && npm run lint && npm run build && npm run test:pact
cd ../backend && mvn -B -Ppact test     # verifies the pact just generated
cd ../e2e  && npm ci && npm test        # Playwright: API + UI projects
npm run test:resilience                 # separate: it stops the database
cd ../perf && npm ci && npm run typecheck
```

The load test is on demand and not part of the pipeline:

```bash
docker compose --profile perf run --rm k6 run scenarios/transfers.ts
```

## Conventions

- **Commits**: [Conventional Commits](https://www.conventionalcommits.org) —
  `feat(backend):`, `test(e2e):`, `fix(web):`, `ci:`, `docs:`. One concern per commit;
  the history is meant to be readable as a narrative.
- **Backend**: hexagonal boundaries are load-bearing. No business rule in a
  controller, no framework annotation in `domain/`.
- **TypeScript**: `strict` everywhere, no `any`, no `@ts-ignore`.
- **Playwright**: web-first assertions only — no `waitForTimeout`. Page Objects expose
  state and actions; assertions live in specs.
- **Test data**: seed through the API, never by clicking through the UI.
- Architectural decisions that were genuinely arguable go in `docs/adr/` as a short
  ADR, in the same PR as the code.
