package com.portfolio.ledger.domain.model;

import com.portfolio.ledger.domain.exception.CurrencyMismatchException;
import com.portfolio.ledger.domain.exception.InsufficientBalanceException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Currency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccountTest {

    private static final Currency USD = Currency.getInstance("USD");
    private static final Currency EUR = Currency.getInstance("EUR");

    @Test
    void opensWithAPositiveInitialBalance() {
        Account account = Account.open(AccountId.newId(), "Alice", USD, Money.of(new BigDecimal("100.00"), USD));

        assertThat(account.balance()).isEqualTo(Money.of(new BigDecimal("100.00"), USD));
    }

    @Test
    void rejectsOpeningWithNegativeInitialBalance() {
        AccountId id = AccountId.newId();
        Money negative = Money.of(new BigDecimal("-1.00"), USD);

        assertThatThrownBy(() -> Account.open(id, "Alice", USD, negative))
                .isInstanceOf(InsufficientBalanceException.class);
    }

    @Test
    void rejectsOpeningWithMismatchedCurrency() {
        AccountId id = AccountId.newId();
        Money eurAmount = Money.of(new BigDecimal("10.00"), EUR);

        assertThatThrownBy(() -> Account.open(id, "Alice", USD, eurAmount))
                .isInstanceOf(CurrencyMismatchException.class);
    }

    @Test
    void debitReducesBalance() {
        Account account = Account.open(AccountId.newId(), "Alice", USD, Money.of(new BigDecimal("100.00"), USD));

        account.debit(Money.of(new BigDecimal("40.00"), USD));

        assertThat(account.balance()).isEqualTo(Money.of(new BigDecimal("60.00"), USD));
    }

    @Test
    void creditIncreasesBalance() {
        Account account = Account.open(AccountId.newId(), "Alice", USD, Money.of(new BigDecimal("100.00"), USD));

        account.credit(Money.of(new BigDecimal("25.00"), USD));

        assertThat(account.balance()).isEqualTo(Money.of(new BigDecimal("125.00"), USD));
    }

    @Test
    void debitNeverLeavesBalanceNegative() {
        Account account = Account.open(AccountId.newId(), "Alice", USD, Money.of(new BigDecimal("10.00"), USD));

        assertThatThrownBy(() -> account.debit(Money.of(new BigDecimal("10.01"), USD)))
                .isInstanceOf(InsufficientBalanceException.class);
        assertThat(account.balance()).isEqualTo(Money.of(new BigDecimal("10.00"), USD));
    }

    @Test
    void debitRejectsAmountInADifferentCurrency() {
        Account account = Account.open(AccountId.newId(), "Alice", USD, Money.of(new BigDecimal("10.00"), USD));

        assertThatThrownBy(() -> account.debit(Money.of(new BigDecimal("1.00"), EUR)))
                .isInstanceOf(CurrencyMismatchException.class);
    }
}
