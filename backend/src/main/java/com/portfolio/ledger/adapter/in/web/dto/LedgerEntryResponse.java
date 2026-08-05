package com.portfolio.ledger.adapter.in.web.dto;

import com.portfolio.ledger.domain.model.LedgerEntry;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record LedgerEntryResponse(UUID transferId, UUID accountId, String direction, BigDecimal amount,
                                   String currency, Instant occurredAt) {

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
