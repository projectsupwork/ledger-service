## What and why

<!-- One or two sentences. The "why" matters more than the "what" — the diff already
     says what changed. -->

## How it was verified

<!-- Which tests cover this, and what you ran locally. If the change is a bug fix,
     say which test fails without it. -->

- [ ] Unit / integration tests (`mvn -B verify`)
- [ ] Playwright suite (`cd e2e && npm test`)
- [ ] Contract still holds (`npm run test:pact` + `mvn -B -Ppact test`)
- [ ] Not applicable, because:

## Contract and data impact

<!-- Delete what does not apply. -->

- API surface changed: yes / no — if yes, the pact was updated in the same PR.
- Database migration: yes / no — if yes, it is additive and safe to run before deploy.

## Notes for the reviewer

<!-- Anything arguable: a trade-off you made, an alternative you rejected, a follow-up
     you deliberately left out. If the decision is architectural, add an ADR under
     docs/adr/ instead of burying it here. -->
