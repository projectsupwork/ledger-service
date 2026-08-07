package com.portfolio.ledger.application.usecase;

import com.portfolio.ledger.application.port.in.TransferMoneyUseCase.TransferCommand;
import com.portfolio.ledger.application.port.out.AccountRepository;
import com.portfolio.ledger.application.port.out.TransferRepository;
import com.portfolio.ledger.domain.exception.AccountNotFoundException;
import com.portfolio.ledger.domain.model.Account;
import com.portfolio.ledger.domain.model.IdempotencyKey;
import com.portfolio.ledger.domain.model.Money;
import com.portfolio.ledger.domain.model.Transfer;
import com.portfolio.ledger.domain.model.TransferId;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Writes one transfer inside its own transaction.
 *
 * <p>This is a separate bean, not a private method of {@link TransferMoneyService}, for
 * one reason: the caller has to observe the failure from <em>outside</em> the transaction
 * that failed. A self-invoked method would not go through the transactional proxy at all,
 * and catching a constraint violation inside the transaction that raised it is useless —
 * the transaction is already rollback-only and the persistence context poisoned, so the
 * recovery read would fail and the commit would throw UnexpectedRollbackException.
 */
@Component
class TransferExecutor {

    private final AccountRepository accountRepository;
    private final TransferRepository transferRepository;

    TransferExecutor(AccountRepository accountRepository, TransferRepository transferRepository) {
        this.accountRepository = accountRepository;
        this.transferRepository = transferRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    Transfer execute(TransferCommand command, IdempotencyKey idempotencyKey) {
        Account source = accountRepository.findById(command.sourceAccountId())
                .orElseThrow(() -> new AccountNotFoundException(command.sourceAccountId()));
        Account target = accountRepository.findById(command.targetAccountId())
                .orElseThrow(() -> new AccountNotFoundException(command.targetAccountId()));

        Money amount = Money.of(command.amount(), source.currency());

        Transfer transfer = Transfer.execute(TransferId.newId(), idempotencyKey, source, target, amount, Instant.now());

        accountRepository.save(source);
        accountRepository.save(target);
        return transferRepository.save(transfer);
    }
}
