package com.portfolio.ledger.application.port.out;

import com.portfolio.ledger.domain.model.AccountId;
import com.portfolio.ledger.domain.model.IdempotencyKey;
import com.portfolio.ledger.domain.model.Transfer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.Optional;

public interface TransferRepository {

    Transfer save(Transfer transfer);

    Optional<Transfer> findByIdempotencyKey(IdempotencyKey idempotencyKey);

    Page<Transfer> findAll(AccountId accountId, Instant from, Instant to, Pageable pageable);
}
