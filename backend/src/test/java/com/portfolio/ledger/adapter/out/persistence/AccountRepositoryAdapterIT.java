package com.portfolio.ledger.adapter.out.persistence;

import com.portfolio.ledger.application.port.out.AccountRepository;
import com.portfolio.ledger.domain.model.Account;
import com.portfolio.ledger.domain.model.AccountId;
import com.portfolio.ledger.domain.model.Money;
import com.portfolio.ledger.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;

import java.math.BigDecimal;
import java.util.Currency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccountRepositoryAdapterIT extends AbstractIntegrationTest {

    private static final Currency USD = Currency.getInstance("USD");

    @Autowired
    private AccountRepository accountRepository;

    @Test
    void savesAndReloadsAnAccount() {
        Account account = Account.open(AccountId.newId(), "Alice", USD, Money.of(new BigDecimal("100.00"), USD));

        accountRepository.save(account);
        Account reloaded = accountRepository.findById(account.id()).orElseThrow();

        assertThat(reloaded.ownerName()).isEqualTo("Alice");
        assertThat(reloaded.balance()).isEqualTo(Money.of(new BigDecimal("100.00"), USD));
    }

    @Test
    void rejectsAStaleWriteWithAnOptimisticLockingConflict() {
        Account account = Account.open(AccountId.newId(), "Bob", USD, Money.of(new BigDecimal("100.00"), USD));
        accountRepository.save(account);

        Account firstReader = accountRepository.findById(account.id()).orElseThrow();
        Account secondReader = accountRepository.findById(account.id()).orElseThrow();

        firstReader.debit(Money.of(new BigDecimal("10.00"), USD));
        accountRepository.save(firstReader);

        secondReader.debit(Money.of(new BigDecimal("5.00"), USD));
        assertThatThrownBy(() -> accountRepository.save(secondReader))
                .isInstanceOf(OptimisticLockingFailureException.class);
    }
}
