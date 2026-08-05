package com.portfolio.ledger.domain.model;

import com.portfolio.ledger.domain.exception.CurrencyMismatchException;
import com.portfolio.ledger.domain.exception.InsufficientBalanceException;

import java.util.Currency;
import java.util.Objects;

/**
 * Aggregate root. Balance can only change through {@link #debit} and
 * {@link #credit}, which are the single enforcement point for the
 * non-negative-balance invariant.
 */
public final class Account {

    private final AccountId id;
    private final String ownerName;
    private final Currency currency;
    private Money balance;
    private long version;

    private Account(AccountId id, String ownerName, Currency currency, Money balance, long version) {
        this.id = id;
        this.ownerName = ownerName;
        this.currency = currency;
        this.balance = balance;
        this.version = version;
    }

    public static Account open(AccountId id, String ownerName, Currency currency, Money initialBalance) {
        Objects.requireNonNull(id, "id must not be null");
        if (ownerName == null || ownerName.isBlank()) {
            throw new IllegalArgumentException("ownerName must not be blank");
        }
        Objects.requireNonNull(currency, "currency must not be null");
        Objects.requireNonNull(initialBalance, "initialBalance must not be null");
        if (!initialBalance.currency().equals(currency)) {
            throw new CurrencyMismatchException(currency, initialBalance.currency());
        }
        if (initialBalance.isNegative()) {
            throw new InsufficientBalanceException(id);
        }
        return new Account(id, ownerName, currency, initialBalance, 0L);
    }

    /**
     * Reconstructs an existing account from persisted state. Does not
     * re-run the opening invariants, which already held when the account
     * was first created.
     */
    public static Account reconstitute(AccountId id, String ownerName, Currency currency, Money balance, long version) {
        return new Account(id, ownerName, currency, balance, version);
    }

    public void debit(Money amount) {
        requireSameCurrency(amount);
        Money newBalance = balance.subtract(amount);
        if (newBalance.isNegative()) {
            throw new InsufficientBalanceException(id);
        }
        this.balance = newBalance;
    }

    public void credit(Money amount) {
        requireSameCurrency(amount);
        this.balance = balance.add(amount);
    }

    private void requireSameCurrency(Money amount) {
        if (!amount.currency().equals(currency)) {
            throw new CurrencyMismatchException(currency, amount.currency());
        }
    }

    public AccountId id() {
        return id;
    }

    public String ownerName() {
        return ownerName;
    }

    public Currency currency() {
        return currency;
    }

    public Money balance() {
        return balance;
    }

    public long version() {
        return version;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Account other)) return false;
        return id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
