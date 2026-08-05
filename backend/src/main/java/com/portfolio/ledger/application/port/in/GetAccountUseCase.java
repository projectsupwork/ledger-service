package com.portfolio.ledger.application.port.in;

import com.portfolio.ledger.domain.model.Account;
import com.portfolio.ledger.domain.model.AccountId;

public interface GetAccountUseCase {

    Account getAccount(AccountId accountId);
}
