package com.portfolio.ledger.adapter.in.web;

import com.portfolio.ledger.adapter.in.web.dto.AccountResponse;
import com.portfolio.ledger.adapter.in.web.dto.CreateAccountRequest;
import com.portfolio.ledger.adapter.in.web.dto.TransferRequest;
import com.portfolio.ledger.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class LedgerApiIT extends AbstractIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void createsAnAccountAndReturnsItsLocation() {
        ResponseEntity<AccountResponse> response = createAccount("Alice", "USD", "100.00");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().ownerName()).isEqualTo("Alice");
    }

    @Test
    void returnsAProblemDetailWhenTheAccountDoesNotExist() {
        ResponseEntity<Map> response = restTemplate.getForEntity("/accounts/" + UUID.randomUUID(), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(response.getBody()).containsEntry("title", "Not Found");
    }

    @Test
    void returnsAValidationProblemDetailForABlankOwnerName() {
        CreateAccountRequest request = new CreateAccountRequest("", "USD", new BigDecimal("10.00"));

        ResponseEntity<Map> response = restTemplate.postForEntity("/accounts", request, Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void returnsAnUnprocessableEntityProblemDetailWhenBalanceIsInsufficient() {
        AccountResponse source = createAccount("Erin", "USD", "5.00").getBody();
        AccountResponse target = createAccount("Frank", "USD", "0.00").getBody();

        TransferRequest transferRequest = new TransferRequest(source.id(), target.id(), new BigDecimal("5.01"));
        HttpHeaders headers = new HttpHeaders();
        headers.set("Idempotency-Key", UUID.randomUUID().toString());
        ResponseEntity<Map> response = restTemplate.postForEntity(
                "/transfers", new HttpEntity<>(transferRequest, headers), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
    }

    /**
     * The amount survives Bean Validation (it is greater than zero) and only the domain
     * can refuse it, so this is the path that used to escape as a bare ArithmeticException
     * and a 500 without problem+json.
     */
    @Test
    void returnsAProblemDetailWhenTheInitialBalanceHasTooMuchPrecision() {
        CreateAccountRequest request = new CreateAccountRequest("Ivan", "USD", new BigDecimal("10.005"));

        ResponseEntity<Map> response = restTemplate.postForEntity("/accounts", request, Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(response.getBody().get("type").toString()).endsWith("invalid-amount-scale");
    }

    @Test
    void transfersMoneyBetweenTwoAccountsEndToEnd() {
        AccountResponse source = createAccount("Grace", "USD", "100.00").getBody();
        AccountResponse target = createAccount("Heidi", "USD", "0.00").getBody();

        TransferRequest transferRequest = new TransferRequest(source.id(), target.id(), new BigDecimal("40.00"));
        HttpHeaders headers = new HttpHeaders();
        headers.set("Idempotency-Key", UUID.randomUUID().toString());
        ResponseEntity<Map> response = restTemplate.postForEntity(
                "/transfers", new HttpEntity<>(transferRequest, headers), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        AccountResponse reloadedSource = restTemplate.getForObject("/accounts/" + source.id(), AccountResponse.class);
        assertThat(reloadedSource.balance()).isEqualByComparingTo(new BigDecimal("60.00"));
    }

    private ResponseEntity<AccountResponse> createAccount(String ownerName, String currency, String initialBalance) {
        CreateAccountRequest request = new CreateAccountRequest(ownerName, currency, new BigDecimal(initialBalance));
        return restTemplate.postForEntity("/accounts", request, AccountResponse.class);
    }
}
