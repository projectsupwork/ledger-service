package com.portfolio.ledger.adapter.out.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

interface LedgerEntryJpaRepository extends JpaRepository<LedgerEntryJpaEntity, UUID> {

    Page<LedgerEntryJpaEntity> findByAccountId(UUID accountId, Pageable pageable);

    java.util.List<LedgerEntryJpaEntity> findByTransferId(UUID transferId);
}
