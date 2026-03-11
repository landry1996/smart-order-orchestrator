package com.company.order.domain;

import com.company.order.domain.model.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.*;

@DisplayName("Money Value Object")
class MoneyTest {

    @Test
    @DisplayName("should create a valid Money instance")
    void shouldCreateValidMoney() {
        Money money = Money.of(100.0, "EUR");

        assertThat(money.amount()).isEqualByComparingTo(new BigDecimal("100.00"));
        assertThat(money.currency()).isEqualTo("EUR");
    }

    @Test
    @DisplayName("should normalize to 2 decimal places")
    void shouldNormalizeDecimals() {
        Money money = Money.of(99.999, "EUR");
        assertThat(money.amount()).isEqualByComparingTo(new BigDecimal("100.00"));
    }

    @Test
    @DisplayName("should add two Money instances with same currency")
    void shouldAddMoney() {
        Money a = Money.of(100.0, "EUR");
        Money b = Money.of(50.50, "EUR");

        Money result = a.add(b);

        assertThat(result.amount()).isEqualByComparingTo(new BigDecimal("150.50"));
        assertThat(result.currency()).isEqualTo("EUR");
    }

    @Test
    @DisplayName("should throw when adding different currencies")
    void shouldThrowOnCurrencyMismatch() {
        Money eur = Money.of(100.0, "EUR");
        Money usd = Money.of(100.0, "USD");

        assertThatThrownBy(() -> eur.add(usd))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Currency mismatch");
    }

    @Test
    @DisplayName("should reject negative amount")
    void shouldRejectNegativeAmount() {
        assertThatThrownBy(() -> Money.of(-1.0, "EUR"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("amount must be >= 0");
    }

    @Test
    @DisplayName("should reject null currency")
    void shouldRejectNullCurrency() {
        assertThatThrownBy(() -> Money.of(10.0, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("zero() crée un montant nul avec la devise donnée")
    void zeroFactory() {
        Money z = Money.zero("EUR");
        assertThat(z.amount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(z.currency()).isEqualTo("EUR");
    }

    @Test
    @DisplayName("isZero() retourne true pour Money.zero()")
    void isZeroTrueForZeroMoney() {
        assertThat(Money.zero("EUR").isZero()).isTrue();
    }

    @Test
    @DisplayName("isZero() retourne true pour Money.of(0.0)")
    void isZeroTrueForZeroAmount() {
        assertThat(Money.of(0.0, "USD").isZero()).isTrue();
    }

    @Test
    @DisplayName("isZero() retourne false pour un montant positif")
    void isZeroFalseForPositiveAmount() {
        assertThat(Money.of(0.01, "EUR").isZero()).isFalse();
    }

    @Test
    @DisplayName("isGreaterThan() compare correctement deux montants")
    void isGreaterThan() {
        Money hundred = Money.of(100.0, "EUR");
        Money fifty   = Money.of(50.0, "EUR");
        assertThat(hundred.isGreaterThan(fifty)).isTrue();
        assertThat(fifty.isGreaterThan(hundred)).isFalse();
    }

    @Test
    @DisplayName("toString() retourne 'montant devise'")
    void toStringFormat() {
        assertThat(Money.of(42.5, "EUR").toString()).isEqualTo("42.50 EUR");
    }
}
