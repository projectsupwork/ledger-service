package com.portfolio.ledger.domain.model;

import com.portfolio.ledger.domain.exception.CurrencyMismatchException;
import com.portfolio.ledger.domain.exception.SameAccountTransferException;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Immutable once created. The only way to obtain a {@link Transfer} is
 * {@link #execute}, which applies the debit/credit to the two accounts and
 * builds the matching {@link LedgerEntry} pair in the same step, so a
 * transfer can never exist without its double entry.
 */
public final class Transfer {

    private final TransferId id;
    private final IdempotencyKey idempotencyKey;
    private final AccountId sourceAccountId;
    private final AccountId targetAccountId;
    private final Money amount;
    private final Instant createdAt;
    private final List<LedgerEntry> entries;

    private Transfer(TransferId id, IdempotencyKey idempotencyKey, AccountId sourceAccountId,
                      AccountId targetAccountId, Money amount, Instant createdAt, List<LedgerEntry> entries) {
        this.id = id;
        this.idempotencyKey = idempotencyKey;
        this.sourceAccountId = sourceAccountId;
        this.targetAccountId = targetAccountId;
        this.amount = amount;
        this.createdAt = createdAt;
        this.entries = List.copyOf(entries);
    }

    public static Transfer execute(TransferId id, IdempotencyKey idempotencyKey, Account source,
                                    Account target, Money amount, Instant now) {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(idempotencyKey, "idempotencyKey must not be null");
        Objects.requireNonNull(source, "source must not be null");
        Objects.requireNonNull(target, "target must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
        Objects.requireNonNull(now, "now must not be null");

        if (source.id().equals(target.id())) {
            throw new SameAccountTransferException(source.id());
        }
        if (!source.currency().equals(target.currency())) {
            throw new CurrencyMismatchException(source.currency(), target.currency());
        }

        source.debit(amount);
        target.credit(amount);

        LedgerEntry debitEntry = LedgerEntry.debit(id, source.id(), amount, now);
        LedgerEntry creditEntry = LedgerEntry.credit(id, target.id(), amount, now);

        return new Transfer(id, idempotencyKey, source.id(), target.id(), amount, now, List.of(debitEntry, creditEntry));
    }

    /**
     * Reconstructs an existing transfer from persisted state. Does not
     * re-run the execution invariants, which already held when the
     * transfer was first executed.
     */
    public static Transfer reconstitute(TransferId id, IdempotencyKey idempotencyKey, AccountId sourceAccountId,
                                         AccountId targetAccountId, Money amount, Instant createdAt, List<LedgerEntry> entries) {
        return new Transfer(id, idempotencyKey, sourceAccountId, targetAccountId, amount, createdAt, entries);
    }

    public TransferId id() {
        return id;
    }

    public IdempotencyKey idempotencyKey() {
        return idempotencyKey;
    }

    public AccountId sourceAccountId() {
        return sourceAccountId;
    }

    public AccountId targetAccountId() {
        return targetAccountId;
    }

    public Money amount() {
        return amount;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public List<LedgerEntry> entries() {
        return entries;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Transfer other)) return false;
        return id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
