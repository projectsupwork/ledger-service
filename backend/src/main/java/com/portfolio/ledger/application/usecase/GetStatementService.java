package com.portfolio.ledger.application.usecase;

import com.portfolio.ledger.application.port.in.GetStatementUseCase;
import com.portfolio.ledger.application.port.out.AccountRepository;
import com.portfolio.ledger.application.port.out.LedgerEntryRepository;
import com.portfolio.ledger.domain.exception.AccountNotFoundException;
import com.portfolio.ledger.domain.model.AccountId;
import com.portfolio.ledger.domain.model.LedgerEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GetStatementService implements GetStatementUseCase {

    private final AccountRepository accountRepository;
    private final LedgerEntryRepository ledgerEntryRepository;

    public GetStatementService(AccountRepository accountRepository, LedgerEntryRepository ledgerEntryRepository) {
        this.accountRepository = accountRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<LedgerEntry> getStatement(AccountId accountId, Pageable pageable) {
        accountRepository.findById(accountId).orElseThrow(() -> new AccountNotFoundException(accountId));
        return ledgerEntryRepository.findByAccountId(accountId, pageable);
    }
}
