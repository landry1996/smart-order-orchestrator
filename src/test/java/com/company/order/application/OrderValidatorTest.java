package com.company.order.application;

import com.company.order.application.command.CreateOrderCommand;
import com.company.order.application.validator.DigitalOrderValidator;
import com.company.order.application.validator.OrderValidator;
import com.company.order.application.validator.PhysicalOrderValidator;
import com.company.order.application.validator.TopUpOrderValidator;
import com.company.order.domain.exception.OrderCreationException;
import com.company.order.domain.model.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

@DisplayName("OrderValidator — Partie 2")
class OrderValidatorTest {

    private final OrderValidator validator = new OrderValidator(List.of(
            new DigitalOrderValidator(),
            new PhysicalOrderValidator(),
            new TopUpOrderValidator()
    ));

    @Test
    @DisplayName("PHYSICAL valide passe sans exception")
    void validPhysicalPassesValidation() {
        CreateOrderCommand cmd = CreateOrderCommand.forPhysical(
                "cust-1", Money.of(100.0, "EUR"),
                "10 Downing St", "London", "UK");
        assertThatNoException().isThrownBy(() -> validator.validate(cmd));
    }

    @Test
    @DisplayName("PHYSICAL sans adresse lève OrderCreationException")
    void physicalWithoutAddressFails() {
        CreateOrderCommand cmd = CreateOrderCommand.forPhysical(
                "cust-1", Money.of(100.0, "EUR"),
                "", "Paris", "France");
        assertThatThrownBy(() -> validator.validate(cmd))
                .isInstanceOf(OrderCreationException.class)
                .hasMessageContaining("shippingAddress");
    }

    @Test
    @DisplayName("DIGITAL valide passe sans exception")
    void validDigitalPassesValidation() {
        CreateOrderCommand cmd = CreateOrderCommand.forDigital(
                "cust-2", Money.of(49.0, "EUR"), "PROD-123", 5);
        assertThatNoException().isThrownBy(() -> validator.validate(cmd));
    }

    @Test
    @DisplayName("DIGITAL avec plus de 100 licences lève OrderCreationException")
    void digitalWithTooManyLicensesFails() {
        CreateOrderCommand cmd = CreateOrderCommand.forDigital(
                "cust-2", Money.of(49.0, "EUR"), "PROD-123", 101);
        assertThatThrownBy(() -> validator.validate(cmd))
                .isInstanceOf(OrderCreationException.class)
                .hasMessageContaining("licenseCount");
    }

    @Test
    @DisplayName("TOPUP à 1000 EUR exactement passe")
    void topUpAtLimitPasses() {
        CreateOrderCommand cmd = CreateOrderCommand.forTopUp(
                "cust-3", Money.of(1000.0, "EUR"), "ACC-001");
        assertThatNoException().isThrownBy(() -> validator.validate(cmd));
    }

    @Test
    @DisplayName("TOPUP au-dessus du plafond lève OrderCreationException")
    void topUpAboveLimitFails() {
        CreateOrderCommand cmd = CreateOrderCommand.forTopUp(
                "cust-3", Money.of(1000.01, "EUR"), "ACC-001");
        assertThatThrownBy(() -> validator.validate(cmd))
                .isInstanceOf(OrderCreationException.class)
                .hasMessageContaining("exceed");
    }

    @Test
    @DisplayName("TOPUP à montant zéro lève OrderCreationException")
    void topUpWithZeroAmountFails() {
        CreateOrderCommand cmd = CreateOrderCommand.forTopUp(
                "cust-3", Money.of(0.0, "EUR"), "ACC-001");
        assertThatThrownBy(() -> validator.validate(cmd))
                .isInstanceOf(OrderCreationException.class)
                .hasMessageContaining("greater than zero");
    }
}
