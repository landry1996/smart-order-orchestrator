package com.company.order.bdd.steps;

import com.company.order.application.command.CreateOrderCommand;
import com.company.order.application.port.out.*;
import com.company.order.application.service.CreateOrderService;
import com.company.order.domain.event.OrderCreatedEvent;
import com.company.order.domain.event.OrderEvent;
import com.company.order.domain.exception.OrderCreationException;
import com.company.order.domain.model.*;
import io.cucumber.java.Before;
import io.cucumber.java.en.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import reactor.core.publisher.Mono;

import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Step Definitions BDD — Partie 2.
 * Les MockBeans remplacent tous les adapters externes :
 * on teste UNIQUEMENT la couche application.
 */
public class OrderStepDefinitions {

    @Autowired            private CreateOrderService createOrderService;
    @MockitoBean
    private EventPublisherPort  eventPublisher;
    @MockitoBean
    private PaymentPort  paymentPort;
    @MockitoBean
    private InventoryPort  inventoryPort;
    @MockitoBean
    private LicensePort licensePort;
    @MockitoBean
    private CreditPort creditPort;
    @MockitoBean
    private OrderRepositoryPort orderRepository;

    CreateOrderCommand currentCommand;
    OrderResult        result;
    OrderEvent         capturedEvent;
    Throwable          caughtError;

    // ── Accessors for cross-class state sharing ────────────────────────────
    public void setCurrentCommand(CreateOrderCommand cmd) { this.currentCommand = cmd; }
    public void setCaughtError(Throwable t)               { this.caughtError = t; }
    public Throwable getCaughtError()                     { return caughtError; }

    @Before
    public void setUp() {
        reset(eventPublisher, paymentPort, inventoryPort, licensePort, creditPort, orderRepository);
        capturedEvent = null; result = null; currentCommand = null; caughtError = null;
        // Comportement par défaut : commande inconnue (idempotence non déclenchée)
        when(orderRepository.existsById(anyString())).thenReturn(Mono.just(false));
        when(orderRepository.save(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
    }

    // ── Background ──────────────────────────────────────────────────────────

    @Given("the payment service is available")
    public void paymentAvailable() {
        when(paymentPort.charge(any())).thenReturn(Mono.just(PaymentPort.PaymentResult.success("charge-bdd")));
    }

    @Given("the inventory service is available")
    public void inventoryAvailable() {
        when(inventoryPort.reserve(any())).thenReturn(Mono.empty());
    }

    @Given("the license service is available")
    public void licenseAvailable() {
        when(licensePort.activate(anyString(), anyInt())).thenReturn(
                Mono.just(LicensePort.LicenseResult.of("act-bdd", List.of("KEY-1")))
        );
    }

    @Given("the credit service is available")
    public void creditAvailable() {
        when(creditPort.credit(anyString(), any())).thenReturn(
                Mono.just(CreditPort.CreditResult.of("tx-bdd", Money.of(100.0, "EUR")))
        );
    }

    // ── Commands ────────────────────────────────────────────────────────────

    @Given("a physical order for customer {string} with amount {double} EUR")
    public void physicalOrder(String customerId, double amount) {
        currentCommand = CreateOrderCommand.forPhysical(
                customerId, Money.of(amount, "EUR"), "placeholder", "Paris", "France");
    }

    @And("a shipping address {string} in {string} {string}")
    public void shippingAddress(String addr, String city, String country) {
        currentCommand = CreateOrderCommand.forPhysical(
                currentCommand.customerId(), currentCommand.amount(), addr, city, country);
    }

    @Given("a digital order for customer {string} with amount {double} EUR")
    public void digitalOrder(String customerId, double amount) {
        currentCommand = CreateOrderCommand.forDigital(
                customerId, Money.of(amount, "EUR"), "placeholder", 1);
    }

    @And("the product key is {string} with {int} licenses")
    public void productKey(String key, int count) {
        currentCommand = CreateOrderCommand.forDigital(
                currentCommand.customerId(), currentCommand.amount(), key, count);
    }

    @Given("a top-up order for customer {string} with amount {double} EUR")
    public void topUpOrder(String customerId, double amount) {
        currentCommand = CreateOrderCommand.forTopUp(
                customerId, Money.of(amount, "EUR"), "placeholder");
    }

    @And("the account id is {string}")
    public void accountId(String accountId) {
        currentCommand = CreateOrderCommand.forTopUp(
                currentCommand.customerId(), currentCommand.amount(), accountId);
    }

    @Given("an invalid physical order for customer {string} with amount {double} EUR and no address")
    public void invalidPhysicalOrder(String customerId, double amount) {
        currentCommand = CreateOrderCommand.forPhysical(
                customerId, Money.of(amount, "EUR"), "", "", "");
    }

    // ── Actions ─────────────────────────────────────────────────────────────

    @When("the order is submitted")
    public void orderSubmitted() {
        // Capturer l'événement publié (les stubs existsById/save sont déjà posés dans setUp ou overridés)
        doAnswer(inv -> { capturedEvent = inv.getArgument(0); return Mono.empty(); })
                .when(eventPublisher).publish(any(OrderEvent.class));

        try {
            result = createOrderService.createOrder(currentCommand).block();
        } catch (Exception e) {
            caughtError = e;
        }
    }

    // ── Assertions ───────────────────────────────────────────────────────────

    @Then("the result status is {string}")
    public void resultStatus(String expected) {
        assertThat(result).isNotNull();
        assertThat(result.status().name()).isEqualTo(expected);
    }

    @And("the order is accepted")
    public void orderAccepted() {
        assertThat(result.orderId()).isNotBlank();
        assertThat(result.status()).isEqualTo(OrderStatus.PENDING);
    }

    @And("an OrderCreatedEvent is published")
    public void orderCreatedEventPublished() {
        assertThat(capturedEvent).isInstanceOf(OrderCreatedEvent.class);
    }

    @And("the order is persisted in repository")
    public void orderPersistedInRepository() {
        verify(orderRepository).save(any(Order.class));
    }

    @Then("the order creation fails with a validation error")
    public void orderCreationFails() {
        assertThat(caughtError).isInstanceOf(OrderCreationException.class);
    }
}
