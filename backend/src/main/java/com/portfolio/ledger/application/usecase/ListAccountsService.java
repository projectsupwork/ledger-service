package com.portfolio.ledger.application.usecase;

import com.portfolio.ledger.application.port.in.ListAccountsUseCase;
import com.portfolio.ledger.application.port.out.AccountRepository;
import com.portfolio.ledger.domain.model.Account;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ListAccountsService implements ListAccountsUseCase {

    private final AccountRepository accountRepository;

    public ListAccountsService(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Account> listAccounts(Pageable pageable) {
        return accountRepository.findAll(pageable);
    }
}
