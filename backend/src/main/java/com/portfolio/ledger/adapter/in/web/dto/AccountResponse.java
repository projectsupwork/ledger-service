package com.portfolio.ledger.adapter.in.web.dto;

import com.portfolio.ledger.domain.model.Account;

import java.math.BigDecimal;
import java.util.UUID;

public record AccountResponse(UUID id, String ownerName, String currency, BigDecimal balance, long version) {

    public static AccountResponse from(Account account) {
        return new AccountResponse(
                account.id().value(),
                account.ownerName(),
                account.currency().getCurrencyCode(),
                account.balance().amount(),
                account.version()
        );
    }
}
