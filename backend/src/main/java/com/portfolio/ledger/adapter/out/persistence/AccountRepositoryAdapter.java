package com.portfolio.ledger.adapter.out.persistence;

import com.portfolio.ledger.application.port.out.AccountRepository;
import com.portfolio.ledger.domain.model.Account;
import com.portfolio.ledger.domain.model.AccountId;
import com.portfolio.ledger.domain.model.Money;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.util.Currency;
import java.util.Optional;

@Component
class AccountRepositoryAdapter implements AccountRepository {

    private final AccountJpaRepository jpaRepository;

    AccountRepositoryAdapter(AccountJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Account save(Account account) {
        // Carries the version the aggregate was loaded with (not a fresh read) so
        // Hibernate's merge compares against it and raises an optimistic-lock
        // failure if the row was changed concurrently since this Account was loaded.
        AccountJpaEntity entity = new AccountJpaEntity(
                account.id().value(),
                account.ownerName(),
                account.currency().getCurrencyCode(),
                account.balance().amount(),
                account.version()
        );
        AccountJpaEntity saved = jpaRepository.save(entity);
        return toDomain(saved);
    }

    @Override
    public Optional<Account> findById(AccountId id) {
        return jpaRepository.findById(id.value()).map(AccountRepositoryAdapter::toDomain);
    }

    @Override
    public Page<Account> findAll(Pageable pageable) {
        // Newest-first: without an explicit order the list otherwise reflects Postgres's
        // physical row order, which does not reliably surface just-created accounts.
        Pageable newestFirst = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        return jpaRepository.findAll(newestFirst).map(AccountRepositoryAdapter::toDomain);
    }

    private static Account toDomain(AccountJpaEntity entity) {
        Currency currency = Currency.getInstance(entity.getCurrency());
        return Account.reconstitute(
                new AccountId(entity.getId()),
                entity.getOwnerName(),
                currency,
                Money.of(entity.getBalance(), currency),
                entity.getVersion()
        );
    }
}
