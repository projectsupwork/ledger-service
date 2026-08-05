package com.portfolio.ledger.adapter.in.web.dto;

import com.portfolio.ledger.domain.model.Transfer;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransferResponse(UUID id, String idempotencyKey, UUID sourceAccountId, UUID targetAccountId,
                                BigDecimal amount, String currency, Instant createdAt) {

    public static TransferResponse from(Transfer transfer) {
        return new TransferResponse(
                transfer.id().value(),
                transfer.idempotencyKey().value(),
                transfer.sourceAccountId().value(),
                transfer.targetAccountId().value(),
                transfer.amount().amount(),
                transfer.amount().currency().getCurrencyCode(),
                transfer.createdAt()
        );
    }
}
