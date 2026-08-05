package com.portfolio.ledger.domain.exception;

import com.portfolio.ledger.domain.model.AccountId;

public class InsufficientBalanceException extends DomainException {

    public InsufficientBalanceException(AccountId accountId) {
        super("account " + accountId + " does not have sufficient balance for this debit");
    }
}
