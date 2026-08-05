# 1. Hexagonal architecture with a framework-free domain

- **Status**: accepted
- **Date**: 2026-08-05

## Context

The domain holds the rules worth protecting: a balance may never go negative, every
transfer produces a debit and a credit that sum to zero, a transfer is immutable once
executed. Those rules are the reason the service exists.

The path of least resistance in Spring Boot is to put JPA annotations on the domain
classes and let one set of objects be both the model and the persistence schema. It is
less code and it is what most tutorials do.

## Decision

`domain/` contains no framework annotations at all — no `@Entity`, no `@Component`,
no Jackson. Persistence lives in `adapter/out/persistence` as separate
`*JpaEntity` classes with hand-written mapping to and from the domain, and the
application layer talks to `port/out` interfaces.

## Consequences

**What this buys.** The invariants are enforced in one place and cannot be bypassed by
the ORM. `Account` has no public setter for `balance`: the only way to change it is
`debit`/`credit`, which throw `InsufficientBalanceException`. With `@Entity` on the
domain class, Hibernate needs a no-arg constructor and field access, which quietly
reopens exactly the door the invariant closes. The domain tests are plain JUnit with
no Spring context and run in milliseconds.

**What it costs.** Every aggregate is written twice, once as a domain type and once as
a JPA entity, plus a mapper. For a three-aggregate model that is a real but small tax;
on a much larger model it would need revisiting.

**What it forced elsewhere.** Because `Money` is a value object holding
`BigDecimal` + `Currency`, the JPA entity stores amount and currency as separate
columns and reassembles them on read. That is deliberate: the alternative,
`@Embeddable` on the domain type, is the annotation creeping back in.

## Alternatives considered

- **Annotated domain entities.** Rejected: it trades the enforcement point for less
  code, and enforcement is the product here.
- **A single anemic model with rules in services.** Rejected: rules then live wherever
  someone remembers to call them, which is precisely the bug class this project exists
  to demonstrate testing against.
