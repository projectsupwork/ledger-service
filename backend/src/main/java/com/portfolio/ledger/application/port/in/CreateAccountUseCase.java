package com.portfolio.ledger.application.port.in;

import com.portfolio.ledger.domain.model.Account;

import java.math.BigDecimal;
import java.util.Currency;

public interface CreateAccountUseCase {

    Account createAccount(CreateAccountCommand command);

    record CreateAccountCommand(String ownerName, Currency currency, BigDecimal initialBalance) {
    }
}
