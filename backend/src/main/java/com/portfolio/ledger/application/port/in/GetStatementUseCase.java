package com.portfolio.ledger.application.port.in;

import com.portfolio.ledger.domain.model.AccountId;
import com.portfolio.ledger.domain.model.LedgerEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface GetStatementUseCase {

    Page<LedgerEntry> getStatement(AccountId accountId, Pageable pageable);
}
