package com.portfolio.ledger.application.port.out;

import com.portfolio.ledger.domain.model.Account;
import com.portfolio.ledger.domain.model.AccountId;

import java.util.Optional;

public interface AccountRepository {

    Account save(Account account);

    Optional<Account> findById(AccountId id);
}
