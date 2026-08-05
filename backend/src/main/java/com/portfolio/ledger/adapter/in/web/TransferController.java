package com.portfolio.ledger.adapter.in.web;

import com.portfolio.ledger.adapter.in.web.dto.PageResponse;
import com.portfolio.ledger.adapter.in.web.dto.TransferRequest;
import com.portfolio.ledger.adapter.in.web.dto.TransferResponse;
import com.portfolio.ledger.application.port.in.ListTransfersUseCase;
import com.portfolio.ledger.application.port.in.ListTransfersUseCase.ListTransfersQuery;
import com.portfolio.ledger.application.port.in.TransferMoneyUseCase;
import com.portfolio.ledger.application.port.in.TransferMoneyUseCase.TransferCommand;
import com.portfolio.ledger.domain.model.AccountId;
import com.portfolio.ledger.domain.model.Transfer;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/transfers")
public class TransferController {

    private final TransferMoneyUseCase transferMoneyUseCase;
    private final ListTransfersUseCase listTransfersUseCase;

    public TransferController(TransferMoneyUseCase transferMoneyUseCase, ListTransfersUseCase listTransfersUseCase) {
        this.transferMoneyUseCase = transferMoneyUseCase;
        this.listTransfersUseCase = listTransfersUseCase;
    }

    @PostMapping
    public ResponseEntity<TransferResponse> transfer(@RequestHeader("Idempotency-Key") String idempotencyKey,
                                                       @Valid @RequestBody TransferRequest request) {
        Transfer transfer = transferMoneyUseCase.transferMoney(new TransferCommand(
                idempotencyKey,
                new AccountId(request.sourceAccountId()),
                new AccountId(request.targetAccountId()),
                request.amount()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(TransferResponse.from(transfer));
    }

    @GetMapping
    public PageResponse<TransferResponse> list(@RequestParam(required = false) UUID accountId,
                                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
                                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        ListTransfersQuery query = new ListTransfersQuery(
                accountId == null ? null : new AccountId(accountId),
                from,
                to
        );
        Page<Transfer> result = listTransfersUseCase.listTransfers(query, PageRequest.of(page, size));
        return PageResponse.from(result, TransferResponse::from);
    }
}
