package com.portfolio.ledger.domain.model;

import com.portfolio.ledger.domain.exception.CurrencyMismatchException;
import com.portfolio.ledger.domain.exception.InvalidAmountScaleException;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.Objects;

public record Money(BigDecimal amount, Currency currency) {

    /**
     * Excess precision is rejected, never rounded: silently turning 10.005 into 10.00
     * would make the ledger disagree with what the client asked for, and there is no
     * defensible direction to round a transfer in. The check runs on the value stripped
     * of trailing zeros so that amounts widened by the database (10.0000 out of a
     * NUMERIC column) stay valid — only significant digits count as precision.
     */
    public Money {
        Objects.requireNonNull(amount, "amount must not be null");
        Objects.requireNonNull(currency, "currency must not be null");
        int allowedScale = currency.getDefaultFractionDigits();
        int significantScale = Math.max(amount.stripTrailingZeros().scale(), 0);
        if (significantScale > allowedScale) {
            throw new InvalidAmountScaleException(significantScale, currency);
        }
        amount = amount.setScale(allowedScale, java.math.RoundingMode.UNNECESSARY);
    }

    public static Money zero(Currency currency) {
        return new Money(BigDecimal.ZERO, currency);
    }

    public static Money of(BigDecimal amount, Currency currency) {
        return new Money(amount, currency);
    }

    public Money add(Money other) {
        requireSameCurrency(other);
        return new Money(amount.add(other.amount), currency);
    }

    public Money subtract(Money other) {
        requireSameCurrency(other);
        return new Money(amount.subtract(other.amount), currency);
    }

    public Money negate() {
        return new Money(amount.negate(), currency);
    }

    public boolean isNegative() {
        return amount.signum() < 0;
    }

    public boolean isPositive() {
        return amount.signum() > 0;
    }

    public boolean isGreaterThanOrEqualTo(Money other) {
        requireSameCurrency(other);
        return amount.compareTo(other.amount) >= 0;
    }

    private void requireSameCurrency(Money other) {
        if (!currency.equals(other.currency)) {
            throw new CurrencyMismatchException(currency, other.currency);
        }
    }
}
