package com.portfolio.ledger.application.usecase;

import com.portfolio.ledger.application.port.in.ListTransfersUseCase;
import com.portfolio.ledger.application.port.out.TransferRepository;
import com.portfolio.ledger.domain.model.Transfer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ListTransfersService implements ListTransfersUseCase {

    private final TransferRepository transferRepository;

    public ListTransfersService(TransferRepository transferRepository) {
        this.transferRepository = transferRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Transfer> listTransfers(ListTransfersQuery query, Pageable pageable) {
        return transferRepository.findAll(query.accountId(), query.from(), query.to(), pageable);
    }
}
