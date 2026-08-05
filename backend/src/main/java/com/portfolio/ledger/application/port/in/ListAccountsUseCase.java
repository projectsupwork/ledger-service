package com.portfolio.ledger.application.port.in;

import com.portfolio.ledger.domain.model.Account;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ListAccountsUseCase {

    Page<Account> listAccounts(Pageable pageable);
}
