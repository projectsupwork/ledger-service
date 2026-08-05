package com.portfolio.ledger.domain.model;

import java.time.Instant;
import java.util.Objects;

public record LedgerEntry(TransferId transferId, AccountId accountId, Direction direction, Money amount, Instant occurredAt) {

    public enum Direction { DEBIT, CREDIT }

    public LedgerEntry {
        Objects.requireNonNull(transferId, "transferId must not be null");
        Objects.requireNonNull(accountId, "accountId must not be null");
        Objects.requireNonNull(direction, "direction must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        if (!amount.isPositive()) {
            throw new IllegalArgumentException("ledger entry amount must be positive, sign is carried by direction");
        }
    }

    public static LedgerEntry debit(TransferId transferId, AccountId accountId, Money amount, Instant occurredAt) {
        return new LedgerEntry(transferId, accountId, Direction.DEBIT, amount, occurredAt);
    }

    public static LedgerEntry credit(TransferId transferId, AccountId accountId, Money amount, Instant occurredAt) {
        return new LedgerEntry(transferId, accountId, Direction.CREDIT, amount, occurredAt);
    }

    /** Debit is negative, credit is positive. Summing the signed amounts of a transfer's entries must always be zero. */
    public Money signedAmount() {
        return direction == Direction.DEBIT ? amount.negate() : amount;
    }
}
