package com.portfolio.ledger.adapter.in.web;

import com.portfolio.ledger.adapter.in.web.dto.AccountResponse;
import com.portfolio.ledger.adapter.in.web.dto.CreateAccountRequest;
import com.portfolio.ledger.adapter.in.web.dto.LedgerEntryResponse;
import com.portfolio.ledger.adapter.in.web.dto.PageResponse;
import com.portfolio.ledger.application.port.in.CreateAccountUseCase;
import com.portfolio.ledger.application.port.in.CreateAccountUseCase.CreateAccountCommand;
import com.portfolio.ledger.application.port.in.GetAccountUseCase;
import com.portfolio.ledger.application.port.in.GetStatementUseCase;
import com.portfolio.ledger.application.port.in.ListAccountsUseCase;
import com.portfolio.ledger.domain.model.Account;
import com.portfolio.ledger.domain.model.AccountId;
import com.portfolio.ledger.domain.model.LedgerEntry;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Currency;
import java.util.UUID;

@RestController
@RequestMapping("/accounts")
public class AccountController {

    private final CreateAccountUseCase createAccountUseCase;
    private final GetAccountUseCase getAccountUseCase;
    private final GetStatementUseCase getStatementUseCase;
    private final ListAccountsUseCase listAccountsUseCase;

    public AccountController(CreateAccountUseCase createAccountUseCase, GetAccountUseCase getAccountUseCase,
                              GetStatementUseCase getStatementUseCase, ListAccountsUseCase listAccountsUseCase) {
        this.createAccountUseCase = createAccountUseCase;
        this.getAccountUseCase = getAccountUseCase;
        this.getStatementUseCase = getStatementUseCase;
        this.listAccountsUseCase = listAccountsUseCase;
    }

    @PostMapping
    public ResponseEntity<AccountResponse> createAccount(@Valid @RequestBody CreateAccountRequest request) {
        Account account = createAccountUseCase.createAccount(new CreateAccountCommand(
                request.ownerName(),
                Currency.getInstance(request.currency()),
                request.initialBalance()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(AccountResponse.from(account));
    }

    @GetMapping
    public PageResponse<AccountResponse> listAccounts(@RequestParam(defaultValue = "0") int page,
                                                        @RequestParam(defaultValue = "20") int size) {
        Page<Account> accounts = listAccountsUseCase.listAccounts(PageRequest.of(page, size));
        return PageResponse.from(accounts, AccountResponse::from);
    }

    @GetMapping("/{id}")
    public AccountResponse getAccount(@PathVariable UUID id) {
        Account account = getAccountUseCase.getAccount(new AccountId(id));
        return AccountResponse.from(account);
    }

    @GetMapping("/{id}/statement")
    public PageResponse<LedgerEntryResponse> getStatement(@PathVariable UUID id,
                                                            @RequestParam(defaultValue = "0") int page,
                                                            @RequestParam(defaultValue = "20") int size) {
        Page<LedgerEntry> statement = getStatementUseCase.getStatement(new AccountId(id), PageRequest.of(page, size));
        return PageResponse.from(statement, LedgerEntryResponse::from);
    }
}
