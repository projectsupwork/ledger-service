package com.portfolio.ledger.domain.exception;

import java.util.Currency;

public class InvalidAmountScaleException extends DomainException {

    public InvalidAmountScaleException(int actualScale, Currency currency) {
        super("amount has " + actualScale + " decimal places but " + currency.getCurrencyCode()
                + " allows at most " + currency.getDefaultFractionDigits());
    }
}
