package com.portfolio.ledger.application.port.out;

import com.portfolio.ledger.domain.model.AccountId;
import com.portfolio.ledger.domain.model.LedgerEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface LedgerEntryRepository {

    Page<LedgerEntry> findByAccountId(AccountId accountId, Pageable pageable);
}
