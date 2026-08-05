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
import java.util.Currency;
import java.util.UUID;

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

    @Test
    void rejectsATransferThatWouldOverdrawTheSourceAccount() {
        Account source = createAccountUseCase.createAccount(new CreateAccountCommand("Carol", USD, new BigDecimal("10.00")));
        Account target = createAccountUseCase.createAccount(new CreateAccountCommand("Dave", USD, new BigDecimal("0.00")));

        TransferCommand command = new TransferCommand(UUID.randomUUID().toString(), source.id(), target.id(), new BigDecimal("10.01"));

        assertThatThrownBy(() -> transferMoneyUseCase.transferMoney(command))
                .isInstanceOf(InsufficientBalanceException.class);
    }
}
