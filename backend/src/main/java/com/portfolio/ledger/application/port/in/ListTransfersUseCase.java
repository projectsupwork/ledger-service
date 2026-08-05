package com.portfolio.ledger.application.port.in;

import com.portfolio.ledger.domain.model.AccountId;
import com.portfolio.ledger.domain.model.Transfer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;

public interface ListTransfersUseCase {

    Page<Transfer> listTransfers(ListTransfersQuery query, Pageable pageable);

    record ListTransfersQuery(AccountId accountId, Instant from, Instant to) {
    }
}
