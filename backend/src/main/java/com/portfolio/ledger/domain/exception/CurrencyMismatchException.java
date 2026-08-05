package com.portfolio.ledger.domain.exception;

import java.util.Currency;

public class CurrencyMismatchException extends DomainException {

    public CurrencyMismatchException(Currency expected, Currency actual) {
        super("expected currency " + expected.getCurrencyCode() + " but got " + actual.getCurrencyCode());
    }
}
