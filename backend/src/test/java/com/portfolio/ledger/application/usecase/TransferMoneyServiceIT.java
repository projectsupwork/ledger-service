package com.portfolio.ledger.application.usecase;

import com.portfolio.ledger.application.port.in.CreateAccountUseCase;
import com.portfolio.ledger.application.port.in.CreateAccountUseCase.CreateAccountCommand;
import com.portfolio.ledger.application.port.in.GetAccountUseCase;
import com.portfolio.ledger.application.port.in.TransferMoneyUseCase;
import com.portfolio.ledger.application.port.in.TransferMoneyUseCase.TransferCommand;
import com.portfolio.ledger.domain.exception.InsufficientBalanceException;
import com.portfolio.ledger.domain.model.Account;
import com.portfolio.ledger.domain.model.Money;
import com.portfolio.ledger.domain.model.Transfer;
import com.portfolio.ledger.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TransferMoneyServiceIT extends AbstractIntegrationTest {

    private static final Currency USD = Currency.getInstance("USD");

    @Autowired
    private CreateAccountUseCase createAccountUseCase;
    @Autowired
    private GetAccountUseCase getAccountUseCase;
    @Autowired
    private TransferMoneyUseCase transferMoneyUseCase;

    @Test
    void repeatingTheSameIdempotencyKeyDoesNotDebitTwice() {
        Account source = createAccountUseCase.createAccount(new CreateAccountCommand("Alice", USD, new BigDecimal("100.00")));
        Account target = createAccountUseCase.createAccount(new CreateAccountCommand("Bob", USD, new BigDecimal("0.00")));
        String idempotencyKey = UUID.randomUUID().toString();

        TransferCommand command = new TransferCommand(idempotencyKey, source.id(), target.id(), new BigDecimal("30.00"));
        Transfer first = transferMoneyUseCase.transferMoney(command);
        Transfer second = transferMoneyUseCase.transferMoney(command);

        assertThat(second.id()).isEqualTo(first.id());
        assertThat(getAccountUseCase.getAccount(source.id()).balance()).isEqualTo(Money.of(new BigDecimal("70.00"), USD));
        assertThat(getAccountUseCase.getAccount(target.id()).balance()).isEqualTo(Money.of(new BigDecimal("30.00"), USD));
    }

    /**
     * The sequential test above never touches the race: it only exercises the lookup that
     * short-circuits a retry. Here all the callers miss the lookup together and collide on
     * the UNIQUE constraint instead, which is the path that used to escape as a 500.
     * Every caller must still get the one transfer that was actually written.
     */
    @Test
    void concurrentRequestsWithTheSameIdempotencyKeyAllReturnTheSameTransfer() throws Exception {
        Account source = createAccountUseCase.createAccount(new CreateAccountCommand("Ivy", USD, new BigDecimal("100.00")));
        Account target = createAccountUseCase.createAccount(new CreateAccountCommand("Jack", USD, new BigDecimal("0.00")));
        TransferCommand command = new TransferCommand(
                UUID.randomUUID().toString(), source.id(), target.id(), new BigDecimal("30.00"));

        int callers = 5;
        // The latch is what makes this a race: without it the first caller would commit
        // long before the others start, and they would all take the lookup path instead.
        CountDownLatch startLine = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(callers);
        try {
            List<Future<Transfer>> results = new ArrayList<>();
            for (int i = 0; i < callers; i++) {
                results.add(pool.submit(() -> {
                    startLine.await();
                    return transferMoneyUseCase.transferMoney(command);
                }));
            }
            startLine.countDown();

            List<UUID> ids = new ArrayList<>();
            for (Future<Transfer> result : results) {
                ids.add(result.get(30, TimeUnit.SECONDS).id().value());
            }
            assertThat(ids).hasSize(callers).containsOnly(ids.get(0));
        } finally {
            pool.shutdownNow();
        }

        // The decisive assertion: the money moved once, not five times.
        assertThat(getAccountUseCase.getAccount(source.id()).balance()).isEqualTo(Money.of(new BigDecimal("70.00"), USD));
        assertThat(getAccountUseCase.getAccount(target.id()).balance()).isEqualTo(Money.of(new BigDecimal("30.00"), USD));
    }

    @Test
    void rejectsATransferThatWouldOverdrawTheSourceAccount() {
        Account source = createAccountUseCase.createAccount(new CreateAccountCommand("Carol", USD, new BigDecimal("10.00")));
        Account target = createAccountUseCase.createAccount(new CreateAccountCommand("Dave", USD, new BigDecimal("0.00")));

        TransferCommand command = new TransferCommand(UUID.randomUUID().toString(), source.id(), target.id(), new BigDecimal("10.01"));

        assertThatThrownBy(() -> transferMoneyUseCase.transferMoney(command))
                .isInstanceOf(InsufficientBalanceException.class);
    }
}
