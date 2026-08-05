package com.portfolio.ledger.adapter.out.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

interface TransferJpaRepository extends JpaRepository<TransferJpaEntity, UUID> {

    Optional<TransferJpaEntity> findByIdempotencyKey(String idempotencyKey);

    @Query("""
            select t from TransferJpaEntity t
            where (:accountId is null or t.sourceAccountId = :accountId or t.targetAccountId = :accountId)
              and (cast(:from as java.time.Instant) is null or t.createdAt >= :from)
              and (cast(:to as java.time.Instant) is null or t.createdAt <= :to)
            """)
    Page<TransferJpaEntity> findAllFiltered(UUID accountId, Instant from, Instant to, Pageable pageable);
}
