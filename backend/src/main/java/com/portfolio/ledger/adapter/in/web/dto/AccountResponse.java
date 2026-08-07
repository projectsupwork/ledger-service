package com.portfolio.ledger.adapter.in.web.dto;

import com.portfolio.ledger.domain.model.Account;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Every component is populated on every response, so each is declared REQUIRED. Without
 * that, springdoc describes them as optional and the TypeScript types generated from the
 * description come out weaker than the API actually is.
 */
public record AccountResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String ownerName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "USD") String currency,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal balance,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long version
) {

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
