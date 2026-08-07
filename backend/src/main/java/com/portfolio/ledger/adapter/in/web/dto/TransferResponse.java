package com.portfolio.ledger.adapter.in.web.dto;

import com.portfolio.ledger.domain.model.Transfer;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** See {@link AccountResponse} for why every component is declared REQUIRED. */
public record TransferResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String idempotencyKey,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID sourceAccountId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID targetAccountId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal amount,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "USD") String currency,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt
) {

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
