package com.portfolio.ledger.adapter.in.web;

import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import au.com.dius.pact.provider.spring.junit5.MockMvcTestTarget;
import com.portfolio.ledger.application.port.in.CreateAccountUseCase;
import com.portfolio.ledger.application.port.in.GetAccountUseCase;
import com.portfolio.ledger.application.port.in.GetStatementUseCase;
import com.portfolio.ledger.application.port.in.ListAccountsUseCase;
import com.portfolio.ledger.application.port.in.ListTransfersUseCase;
import com.portfolio.ledger.application.port.in.TransferMoneyUseCase;
import com.portfolio.ledger.domain.exception.InsufficientBalanceException;
import com.portfolio.ledger.domain.model.Account;
import com.portfolio.ledger.domain.model.AccountId;
import com.portfolio.ledger.domain.model.IdempotencyKey;
import com.portfolio.ledger.domain.model.LedgerEntry;
import com.portfolio.ledger.domain.model.Money;
import com.portfolio.ledger.domain.model.Transfer;
import com.portfolio.ledger.domain.model.TransferId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;

/**
 * Provider side of the contract with `/web`: replays the pact that the frontend's
 * consumer test generated (`web/pacts/ledger-web-ledger-api.json`) against the real
 * controllers, DTO serialisation and exception handler.
 *
 * Deliberately a MockMvc slice with the application ports mocked. The contract being
 * verified is the HTTP one — status codes, field names, media types — and that is
 * decided entirely by the web adapter. Whether a transfer really debits an account is
 * a domain question, already answered by the unit tests, the Testcontainers ITs and
 * the Playwright suite; re-answering it here would only make this test slow and
 * flaky without checking anything more about the contract.
 *
 * Excluded from the default Surefire run and enabled by the `pact` profile, because
 * it needs the consumer to have generated the pact first:
 * `npm --prefix ../web run test:pact && mvn -Ppact test`.
 */
@Provider("ledger-api")
@PactFolder("../web/pacts")
@WebMvcTest(controllers = {AccountController.class, TransferController.class})
class LedgerApiProviderPactTest {

    private static final Currency USD = Currency.getInstance("USD");
    private static final Instant FIXED_INSTANT = Instant.parse("2026-08-05T10:15:30Z");

    @MockBean private CreateAccountUseCase createAccountUseCase;
    @MockBean private GetAccountUseCase getAccountUseCase;
    @MockBean private GetStatementUseCase getStatementUseCase;
    @MockBean private ListAccountsUseCase listAccountsUseCase;
    @MockBean private TransferMoneyUseCase transferMoneyUseCase;
    @MockBean private ListTransfersUseCase listTransfersUseCase;

    @BeforeEach
    void setTarget(PactVerificationContext context, @Autowired MockMvc mockMvc) {
        context.setTarget(new MockMvcTestTarget(mockMvc));
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void verifyContract(PactVerificationContext context) {
        context.verifyInteraction();
    }

    // --- provider states -------------------------------------------------------

    @State("two accounts exist")
    void twoAccountsExist() {
        Page<Account> page = new PageImpl<>(
                List.of(account(AccountId.newId(), "Ada Lovelace", "1000.00"),
                        account(AccountId.newId(), "Grace Hopper", "250.00")),
                PageRequest.of(0, 20),
                2);
        given(listAccountsUseCase.listAccounts(any())).willReturn(page);
    }

    @State("an account exists")
    void anAccountExists(Map<String, Object> params) {
        AccountId id = AccountId.of(stringParam(params, "id"));
        given(getAccountUseCase.getAccount(id)).willReturn(account(id, "Ada Lovelace", "1000.00"));
    }

    @State("an account has a ledger entry")
    void anAccountHasALedgerEntry(Map<String, Object> params) {
        AccountId id = AccountId.of(stringParam(params, "id"));
        LedgerEntry entry = LedgerEntry.debit(TransferId.newId(), id, money("25.50"), FIXED_INSTANT);
        given(getStatementUseCase.getStatement(any(), any()))
                .willReturn(new PageImpl<>(List.of(entry), PageRequest.of(0, 20), 1));
    }

    @State("the ledger accepts new accounts")
    void theLedgerAcceptsNewAccounts() {
        given(createAccountUseCase.createAccount(any()))
                .willReturn(account(AccountId.newId(), "Ada Lovelace", "1000.00"));
    }

    @State("two accounts exist with funds")
    void twoAccountsExistWithFunds(Map<String, Object> params) {
        Account source = account(AccountId.of(stringParam(params, "sourceId")), "Ada Lovelace", "1000.00");
        Account target = account(AccountId.of(stringParam(params, "targetId")), "Grace Hopper", "250.00");
        Transfer transfer = Transfer.execute(TransferId.newId(), new IdempotencyKey("e2e-key-1"),
                source, target, money("25.50"), FIXED_INSTANT);
        given(transferMoneyUseCase.transferMoney(any())).willReturn(transfer);
    }

    @State("the source account has insufficient funds")
    void theSourceAccountHasInsufficientFunds(Map<String, Object> params) {
        AccountId sourceId = AccountId.of(stringParam(params, "sourceId"));
        willThrow(new InsufficientBalanceException(sourceId))
                .given(transferMoneyUseCase).transferMoney(any());
    }

    // --- fixtures --------------------------------------------------------------

    private static Account account(AccountId id, String ownerName, String balance) {
        return Account.reconstitute(id, ownerName, USD, money(balance), 3L);
    }

    private static Money money(String amount) {
        return Money.of(new BigDecimal(amount), USD);
    }

    /** Pact state parameters arrive untyped; fail loudly rather than pass "null" on. */
    private static String stringParam(Map<String, Object> params, String name) {
        Object value = params.get(name);
        if (value == null) {
            throw new IllegalStateException("pact provider state is missing parameter '" + name + "'");
        }
        return value.toString();
    }
}
