package com.portfolio.ledger.domain.exception;

import com.portfolio.ledger.domain.model.AccountId;

public class SameAccountTransferException extends DomainException {

    public SameAccountTransferException(AccountId accountId) {
        super("cannot transfer from account " + accountId + " to itself");
    }
}
