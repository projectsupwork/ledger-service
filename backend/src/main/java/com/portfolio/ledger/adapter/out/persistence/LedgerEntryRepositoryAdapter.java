package com.portfolio.ledger.adapter.out.persistence;

import com.portfolio.ledger.application.port.out.LedgerEntryRepository;
import com.portfolio.ledger.domain.model.AccountId;
import com.portfolio.ledger.domain.model.LedgerEntry;
import com.portfolio.ledger.domain.model.Money;
import com.portfolio.ledger.domain.model.TransferId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import java.util.Currency;

@Component
class LedgerEntryRepositoryAdapter implements LedgerEntryRepository {

    private final LedgerEntryJpaRepository jpaRepository;

    LedgerEntryRepositoryAdapter(LedgerEntryJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Page<LedgerEntry> findByAccountId(AccountId accountId, Pageable pageable) {
        return jpaRepository.findByAccountId(accountId.value(), pageable).map(this::toDomain);
    }

    private LedgerEntry toDomain(LedgerEntryJpaEntity entity) {
        Currency currency = Currency.getInstance(entity.getCurrency());
        return new LedgerEntry(
                new TransferId(entity.getTransferId()),
                new AccountId(entity.getAccountId()),
                LedgerEntry.Direction.valueOf(entity.getDirection().name()),
                Money.of(entity.getAmount(), currency),
                entity.getOccurredAt()
        );
    }
}
