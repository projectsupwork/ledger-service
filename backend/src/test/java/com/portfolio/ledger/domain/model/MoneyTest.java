package com.portfolio.ledger.domain.model;

import com.portfolio.ledger.domain.exception.CurrencyMismatchException;
import com.portfolio.ledger.domain.exception.InvalidAmountScaleException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Currency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    private static final Currency USD = Currency.getInstance("USD");
    private static final Currency EUR = Currency.getInstance("EUR");
    private static final Currency JPY = Currency.getInstance("JPY");

    @Test
    void addsAmountsInTheSameCurrency() {
        Money a = Money.of(new BigDecimal("10.00"), USD);
        Money b = Money.of(new BigDecimal("5.50"), USD);

        assertThat(a.add(b)).isEqualTo(Money.of(new BigDecimal("15.50"), USD));
    }

    @Test
    void subtractsAmountsInTheSameCurrency() {
        Money a = Money.of(new BigDecimal("10.00"), USD);
        Money b = Money.of(new BigDecimal("3.00"), USD);

        assertThat(a.subtract(b)).isEqualTo(Money.of(new BigDecimal("7.00"), USD));
    }

    @Test
    void rejectsOperationsAcrossDifferentCurrencies() {
        Money usd = Money.of(BigDecimal.TEN, USD);
        Money eur = Money.of(BigDecimal.TEN, EUR);

        assertThatThrownBy(() -> usd.add(eur)).isInstanceOf(CurrencyMismatchException.class);
    }

    @Test
    void rejectsAmountsWithMoreDecimalPlacesThanTheCurrencyAllows() {
        assertThatThrownBy(() -> Money.of(new BigDecimal("10.005"), USD))
                .isInstanceOf(InvalidAmountScaleException.class)
                .hasMessageContaining("USD");
    }

    /** A NUMERIC column hands back trailing zeros the client never sent; those are not precision. */
    @Test
    void acceptsAmountsWidenedWithTrailingZeros() {
        assertThat(Money.of(new BigDecimal("10.0000"), USD)).isEqualTo(Money.of(new BigDecimal("10.00"), USD));
    }

    @Test
    void respectsCurrenciesWithoutDecimalPlaces() {
        assertThat(Money.of(new BigDecimal("1000"), JPY).amount()).isEqualByComparingTo("1000");
        assertThatThrownBy(() -> Money.of(new BigDecimal("1000.50"), JPY))
                .isInstanceOf(InvalidAmountScaleException.class);
    }

    @Test
    void recognizesNegativeAmounts() {
        Money negative = Money.of(new BigDecimal("-1.00"), USD);
        Money positive = Money.of(new BigDecimal("1.00"), USD);

        assertThat(negative.isNegative()).isTrue();
        assertThat(positive.isNegative()).isFalse();
    }
}
