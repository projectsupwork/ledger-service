package com.portfolio.ledger.application.port.in;

import com.portfolio.ledger.domain.model.AccountId;
import com.portfolio.ledger.domain.model.Transfer;

import java.math.BigDecimal;

public interface TransferMoneyUseCase {

    Transfer transferMoney(TransferCommand command);

    record TransferCommand(String idempotencyKey, AccountId sourceAccountId, AccountId targetAccountId, BigDecimal amount) {
    }
}
