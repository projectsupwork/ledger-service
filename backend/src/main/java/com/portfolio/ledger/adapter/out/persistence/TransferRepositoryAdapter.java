package com.portfolio.ledger.adapter.out.persistence;

import com.portfolio.ledger.application.port.out.TransferRepository;
import com.portfolio.ledger.domain.model.AccountId;
import com.portfolio.ledger.domain.model.IdempotencyKey;
import com.portfolio.ledger.domain.model.LedgerEntry;
import com.portfolio.ledger.domain.model.Money;
import com.portfolio.ledger.domain.model.Transfer;
import com.portfolio.ledger.domain.model.TransferId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
class TransferRepositoryAdapter implements TransferRepository {

    private final TransferJpaRepository transferJpaRepository;
    private final LedgerEntryJpaRepository ledgerEntryJpaRepository;

    TransferRepositoryAdapter(TransferJpaRepository transferJpaRepository, LedgerEntryJpaRepository ledgerEntryJpaRepository) {
        this.transferJpaRepository = transferJpaRepository;
        this.ledgerEntryJpaRepository = ledgerEntryJpaRepository;
    }

    @Override
    public Transfer save(Transfer transfer) {
        TransferJpaEntity entity = new TransferJpaEntity(
                transfer.id().value(),
                transfer.idempotencyKey().value(),
                transfer.sourceAccountId().value(),
                transfer.targetAccountId().value(),
                transfer.amount().amount(),
                transfer.amount().currency().getCurrencyCode(),
                transfer.createdAt()
        );
        transferJpaRepository.save(entity);

        List<LedgerEntryJpaEntity> entryEntities = transfer.entries().stream()
                .map(this::toEntity)
                .toList();
        ledgerEntryJpaRepository.saveAll(entryEntities);

        return transfer;
    }

    @Override
    public Optional<Transfer> findByIdempotencyKey(IdempotencyKey idempotencyKey) {
        return transferJpaRepository.findByIdempotencyKey(idempotencyKey.value())
                .map(this::toDomain);
    }

    @Override
    public Page<Transfer> findAll(AccountId accountId, Instant from, Instant to, Pageable pageable) {
        UUID accountUuid = accountId == null ? null : accountId.value();
        return transferJpaRepository.findAllFiltered(accountUuid, from, to, pageable).map(this::toDomain);
    }

    private LedgerEntryJpaEntity toEntity(LedgerEntry entry) {
        return new LedgerEntryJpaEntity(
                UUID.randomUUID(),
                entry.transferId().value(),
                entry.accountId().value(),
                LedgerEntryJpaEntity.Direction.valueOf(entry.direction().name()),
                entry.amount().amount(),
                entry.amount().currency().getCurrencyCode(),
                entry.occurredAt()
        );
    }

    private Transfer toDomain(TransferJpaEntity entity) {
        Currency currency = Currency.getInstance(entity.getCurrency());
        TransferId transferId = new TransferId(entity.getId());
        List<LedgerEntryJpaEntity> entryEntities = ledgerEntryJpaRepository.findByTransferId(entity.getId());
        List<LedgerEntry> entries = entryEntities.stream()
                .map(e -> new LedgerEntry(
                        transferId,
                        new AccountId(e.getAccountId()),
                        LedgerEntry.Direction.valueOf(e.getDirection().name()),
                        Money.of(e.getAmount(), Currency.getInstance(e.getCurrency())),
                        e.getOccurredAt()
                ))
                .toList();
        return Transfer.reconstitute(
                transferId,
                new IdempotencyKey(entity.getIdempotencyKey()),
                new AccountId(entity.getSourceAccountId()),
                new AccountId(entity.getTargetAccountId()),
                Money.of(entity.getAmount(), currency),
                entity.getCreatedAt(),
                entries
        );
    }
}
