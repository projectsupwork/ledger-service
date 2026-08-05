package com.portfolio.ledger.domain.model;

import com.portfolio.ledger.domain.exception.CurrencyMismatchException;
import com.portfolio.ledger.domain.exception.InsufficientBalanceException;
import com.portfolio.ledger.domain.exception.SameAccountTransferException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TransferTest {

    private static final Currency USD = Currency.getInstance("USD");
    private static final Currency EUR = Currency.getInstance("EUR");

    @Test
    void movesFundsFromSourceToTarget() {
        Account source = Account.open(AccountId.newId(), "Alice", USD, Money.of(new BigDecimal("100.00"), USD));
        Account target = Account.open(AccountId.newId(), "Bob", USD, Money.of(new BigDecimal("10.00"), USD));

        Transfer.execute(TransferId.newId(), new IdempotencyKey("key-1"), source, target,
                Money.of(new BigDecimal("30.00"), USD), Instant.now());

        assertThat(source.balance()).isEqualTo(Money.of(new BigDecimal("70.00"), USD));
        assertThat(target.balance()).isEqualTo(Money.of(new BigDecimal("40.00"), USD));
    }

    @Test
    void generatesADebitAndACreditEntryThatSumToZero() {
        Account source = Account.open(AccountId.newId(), "Alice", USD, Money.of(new BigDecimal("100.00"), USD));
        Account target = Account.open(AccountId.newId(), "Bob", USD, Money.of(new BigDecimal("10.00"), USD));

        Transfer transfer = Transfer.execute(TransferId.newId(), new IdempotencyKey("key-1"), source, target,
                Money.of(new BigDecimal("30.00"), USD), Instant.now());

        assertThat(transfer.entries()).hasSize(2);

        Money sum = transfer.entries().stream()
                .map(LedgerEntry::signedAmount)
                .reduce(Money.zero(USD), Money::add);

        assertThat(sum).isEqualTo(Money.zero(USD));
    }

    @Test
    void rejectsTransferThatWouldMakeSourceBalanceNegative() {
        Account source = Account.open(AccountId.newId(), "Alice", USD, Money.of(new BigDecimal("10.00"), USD));
        Account target = Account.open(AccountId.newId(), "Bob", USD, Money.of(new BigDecimal("0.00"), USD));

        assertThatThrownBy(() -> Transfer.execute(TransferId.newId(), new IdempotencyKey("key-1"), source, target,
                Money.of(new BigDecimal("10.01"), USD), Instant.now()))
                .isInstanceOf(InsufficientBalanceException.class);

        assertThat(source.balance()).isEqualTo(Money.of(new BigDecimal("10.00"), USD));
        assertThat(target.balance()).isEqualTo(Money.of(new BigDecimal("0.00"), USD));
    }

    @Test
    void rejectsTransferBetweenAccountsInDifferentCurrencies() {
        Account source = Account.open(AccountId.newId(), "Alice", USD, Money.of(new BigDecimal("100.00"), USD));
        Account target = Account.open(AccountId.newId(), "Bob", EUR, Money.of(new BigDecimal("10.00"), EUR));

        assertThatThrownBy(() -> Transfer.execute(TransferId.newId(), new IdempotencyKey("key-1"), source, target,
                Money.of(new BigDecimal("10.00"), USD), Instant.now()))
                .isInstanceOf(CurrencyMismatchException.class);
    }

    @Test
    void rejectsTransferToTheSameAccount() {
        Account account = Account.open(AccountId.newId(), "Alice", USD, Money.of(new BigDecimal("100.00"), USD));

        assertThatThrownBy(() -> Transfer.execute(TransferId.newId(), new IdempotencyKey("key-1"), account, account,
                Money.of(new BigDecimal("10.00"), USD), Instant.now()))
                .isInstanceOf(SameAccountTransferException.class);
    }
}
