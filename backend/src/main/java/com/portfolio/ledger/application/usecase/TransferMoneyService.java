package com.portfolio.ledger.application.usecase;

import com.portfolio.ledger.application.port.in.TransferMoneyUseCase;
import com.portfolio.ledger.application.port.out.TransferRepository;
import com.portfolio.ledger.domain.model.IdempotencyKey;
import com.portfolio.ledger.domain.model.Transfer;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;

/**
 * Idempotency is enforced in two layers: a lookup that short-circuits the common case of
 * a client retrying after a response it already got, and the database's UNIQUE constraint
 * on the key, which is the only thing that holds when two requests arrive at once.
 *
 * <p>The lookup alone is check-then-act. Two simultaneous requests carrying the same key
 * both miss it, both insert, and one loses — so the loser's failure is not an error to
 * report, it is the signal that someone else already did the work. It is answered by
 * reading back the winning transfer, which is exactly what idempotency promises.
 */
@Service
public class TransferMoneyService implements TransferMoneyUseCase {

    private final TransferRepository transferRepository;
    private final TransferExecutor transferExecutor;

    public TransferMoneyService(TransferRepository transferRepository, TransferExecutor transferExecutor) {
        this.transferRepository = transferRepository;
        this.transferExecutor = transferExecutor;
    }

    /**
     * Deliberately not {@code @Transactional}: the recovery below has to run in a
     * transaction the failed write did not poison. {@link TransferExecutor} owns the
     * write's transaction boundary instead.
     */
    @Override
    public Transfer transferMoney(TransferCommand command) {
        IdempotencyKey idempotencyKey = new IdempotencyKey(command.idempotencyKey());

        return transferRepository.findByIdempotencyKey(idempotencyKey)
                .orElseGet(() -> executeOrAdoptTheWinner(command, idempotencyKey));
    }

    /**
     * Both failures caught here can also mean something other than a lost idempotency
     * race — an unrelated constraint, or two different transfers contending for the same
     * account — so neither is treated as success on its own. The transfer is only adopted
     * if it is actually there under this key; otherwise the original exception is
     * rethrown and keeps its usual response (a 409 for a genuine optimistic-lock
     * conflict, say). Turning a failed write into a silent success would be far worse
     * than the 500 this replaces.
     *
     * <p>The reread is guaranteed to see the winner. Postgres blocks a duplicate insert
     * until the transaction holding the key commits or rolls back, so a unique violation
     * is only ever raised after the winner has committed; an optimistic-lock failure
     * likewise means the other transaction's version bump is already visible.
     */
    private Transfer executeOrAdoptTheWinner(TransferCommand command, IdempotencyKey idempotencyKey) {
        try {
            return transferExecutor.execute(command, idempotencyKey);
        } catch (DataIntegrityViolationException | OptimisticLockingFailureException ex) {
            return transferRepository.findByIdempotencyKey(idempotencyKey)
                    .orElseThrow(() -> ex);
        }
    }
}
