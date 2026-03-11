package com.company.order.bdd.steps;

import com.company.order.application.command.CreateOrderCommand;
import com.company.order.application.port.out.*;
import com.company.order.domain.exception.OrderCreationException;
import com.company.order.domain.model.*;
import io.cucumber.java.en.*;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import reactor.core.publisher.Mono;

/**
 * Step Definitions supplémentaires pour les scénarios de validation
 * et de gestion d'erreurs (order_validation.feature, order_error_handling.feature).
 * Partage l'état de scénario via @Autowired de OrderStepDefinitions.
 */
public class ValidationStepDefinitions {

    @Autowired private CreditPort          creditPort;
    @Autowired private OrderRepositoryPort orderRepository;

    /** Partage l'état du scénario courant (même instance Spring dans le scope Cucumber). */
    @Autowired private OrderStepDefinitions shared;

    // ── DIGITAL validation steps ──────────────────────────────────────────────

    @Given("a digital order with zero licenses for customer {string}")
    public void digitalOrderZeroLicenses(String customerId) {
        shared.setCurrentCommand(
                CreateOrderCommand.forDigital(customerId, Money.of(49.0, "EUR"), "PROD-TEST", 0)
        );
    }

    @Given("a digital order with too many licenses for customer {string}")
    public void digitalOrderTooManyLicenses(String customerId) {
        shared.setCurrentCommand(
                CreateOrderCommand.forDigital(customerId, Money.of(49.0, "EUR"), "PROD-TEST", 101)
        );
    }

    // ── Error handling steps ──────────────────────────────────────────────────

    @Given("the order already exists in the repository")
    public void orderAlreadyExists() {
        when(orderRepository.existsById(anyString())).thenReturn(Mono.just(true));
    }

    @Given("an order with missing customerId")
    public void orderWithMissingCustomerId() {
        shared.setCurrentCommand(null);
        shared.setCaughtError(null);
    }

    @Then("building the command throws an exception")
    public void buildingCommandThrowsException() {
        try {
            CreateOrderCommand.forPhysical(null, Money.of(100.0, "EUR"), "addr", "city", "country");
        } catch (NullPointerException e) {
            assertThat(e).hasMessageContaining("customerId");
            return;
        }
        throw new AssertionError("Expected NullPointerException but none was thrown");
    }

    @Then("the order creation fails with a duplicate error")
    public void orderCreationFailsDuplicate() {
        assertThat(shared.getCaughtError()).isInstanceOf(OrderCreationException.class);
    }

    @Given("the credit service returns a permanent error for account {string}")
    public void creditServicePermanentError(String accountId) {
        when(creditPort.credit(eq(accountId), any()))
                .thenReturn(Mono.error(
                        new com.company.order.domain.exception.PermanentException(
                                "Account not found: " + accountId)));
    }
}
