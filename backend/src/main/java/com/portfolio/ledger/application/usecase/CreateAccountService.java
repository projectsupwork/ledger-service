package com.portfolio.ledger.application.usecase;

import com.portfolio.ledger.application.port.in.CreateAccountUseCase;
import com.portfolio.ledger.application.port.out.AccountRepository;
import com.portfolio.ledger.domain.model.Account;
import com.portfolio.ledger.domain.model.AccountId;
import com.portfolio.ledger.domain.model.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CreateAccountService implements CreateAccountUseCase {

    private final AccountRepository accountRepository;

    public CreateAccountService(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Override
    @Transactional
    public Account createAccount(CreateAccountCommand command) {
        Account account = Account.open(
                AccountId.newId(),
                command.ownerName(),
                command.currency(),
                Money.of(command.initialBalance(), command.currency())
        );
        return accountRepository.save(account);
    }
}
