package com.portfolio.ledger.application.usecase;

import com.portfolio.ledger.application.port.in.TransferMoneyUseCase;
import com.portfolio.ledger.application.port.out.AccountRepository;
import com.portfolio.ledger.application.port.out.TransferRepository;
import com.portfolio.ledger.domain.exception.AccountNotFoundException;
import com.portfolio.ledger.domain.model.Account;
import com.portfolio.ledger.domain.model.IdempotencyKey;
import com.portfolio.ledger.domain.model.Money;
import com.portfolio.ledger.domain.model.Transfer;
import com.portfolio.ledger.domain.model.TransferId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Idempotency is enforced by looking the key up before doing any work: a
 * repeated request with the same key short-circuits to the transfer that
 * was already persisted, instead of re-applying the debit/credit.
 */
@Service
public class TransferMoneyService implements TransferMoneyUseCase {

    private final AccountRepository accountRepository;
    private final TransferRepository transferRepository;

    public TransferMoneyService(AccountRepository accountRepository, TransferRepository transferRepository) {
        this.accountRepository = accountRepository;
        this.transferRepository = transferRepository;
    }

    @Override
    @Transactional
    public Transfer transferMoney(TransferCommand command) {
        IdempotencyKey idempotencyKey = new IdempotencyKey(command.idempotencyKey());

        return transferRepository.findByIdempotencyKey(idempotencyKey)
                .orElseGet(() -> executeNewTransfer(command, idempotencyKey));
    }

    private Transfer executeNewTransfer(TransferCommand command, IdempotencyKey idempotencyKey) {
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
