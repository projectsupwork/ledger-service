package com.portfolio.ledger.domain.exception;

import com.portfolio.ledger.domain.model.AccountId;

public class AccountNotFoundException extends DomainException {

    public AccountNotFoundException(AccountId accountId) {
        super("account " + accountId + " was not found");
    }
}
