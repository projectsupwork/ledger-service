package com.portfolio.ledger.adapter.in.web.dto;

import com.portfolio.ledger.domain.model.LedgerEntry;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** See {@link AccountResponse} for why every component is declared REQUIRED. */
public record LedgerEntryResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID transferId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID accountId,
        // Enumerating the values keeps `direction` a two-value union in the generated
        // types instead of a bare string — the entries are what make double entry
        // checkable, and a consumer comparing against a typo should not compile.
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {"DEBIT", "CREDIT"})
        String direction,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal amount,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "USD") String currency,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant occurredAt
) {

    public static LedgerEntryResponse from(LedgerEntry entry) {
        return new LedgerEntryResponse(
                entry.transferId().value(),
                entry.accountId().value(),
                entry.direction().name(),
                entry.amount().amount(),
                entry.amount().currency().getCurrencyCode(),
                entry.occurredAt()
        );
    }
}
