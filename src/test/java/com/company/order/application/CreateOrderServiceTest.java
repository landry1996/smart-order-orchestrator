package com.company.order.application;

import com.company.order.application.command.CreateOrderCommand;
import com.company.order.application.port.out.EventPublisherPort;
import com.company.order.application.port.out.OrderRepositoryPort;
import com.company.order.application.service.CreateOrderService;
import com.company.order.application.validator.DigitalOrderValidator;
import com.company.order.application.validator.OrderValidator;
import com.company.order.application.validator.PhysicalOrderValidator;
import com.company.order.application.validator.TopUpOrderValidator;
import com.company.order.domain.event.OrderCreatedEvent;
import com.company.order.domain.event.OrderEvent;
import com.company.order.domain.exception.OrderCreationException;
import com.company.order.domain.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("CreateOrderService — Partie 2")
class CreateOrderServiceTest {

    @Mock private EventPublisherPort  eventPublisher;
    @Mock private OrderRepositoryPort orderRepository;

    private CreateOrderService service;

    @BeforeEach
    void setUp() {
        // OrderValidator instancié avec les vrais validateurs métier
        OrderValidator realValidator = new OrderValidator(List.of(
                new DigitalOrderValidator(),
                new PhysicalOrderValidator(),
                new TopUpOrderValidator()
        ));
        service = new CreateOrderService(eventPublisher, orderRepository, realValidator);

        // lenient() : certains tests (rejet validateur) n'atteignent jamais le repo
        lenient().when(eventPublisher.publish(any())).thenReturn(Mono.empty());
        lenient().when(orderRepository.existsById(anyString())).thenReturn(Mono.just(false));
        lenient().when(orderRepository.save(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
    }

    @Test
    @DisplayName("PHYSICAL : persiste la commande avant de publier l'événement")
    void shouldPersistBeforePublish() {
        CreateOrderCommand cmd = CreateOrderCommand.forPhysical(
                "cust-123", Money.of(150.0, "EUR"),
                "1 rue de la Paix", "Paris", "France");

        StepVerifier.create(service.createOrder(cmd))
                .assertNext(result -> {
                    assertThat(result.status()).isEqualTo(OrderStatus.PENDING);
                    assertThat(result.orderId()).isNotBlank();
                })
                .verifyComplete();

        // Vérifier l'ordre : save PUIS publish
        var inOrder = inOrder(orderRepository, eventPublisher);
        inOrder.verify(orderRepository).save(any());
        inOrder.verify(eventPublisher).publish(any());
    }

    @Test
    @DisplayName("DIGITAL : valide licenseCount > 0")
    void shouldRejectDigitalWithZeroLicenses() {
        CreateOrderCommand cmd = CreateOrderCommand.forDigital(
                "cust-456", Money.of(49.0, "EUR"), "KEY-123", 0);

        StepVerifier.create(service.createOrder(cmd))
                .expectError(OrderCreationException.class)
                .verify();

        verify(orderRepository, never()).save(any());
        verify(eventPublisher,   never()).publish(any());
    }

    @Test
    @DisplayName("TOPUP : rejette un montant dépassant le plafond")
    void shouldRejectTopUpAboveLimit() {
        CreateOrderCommand cmd = CreateOrderCommand.forTopUp(
                "cust-789", Money.of(1001.0, "EUR"), "ACC-123");

        StepVerifier.create(service.createOrder(cmd))
                .expectError(OrderCreationException.class)
                .verify();
    }

    @Test
    @DisplayName("Idempotence : rejette un orderId déjà existant")
    void shouldRejectDuplicateOrder() {
        when(orderRepository.existsById(anyString())).thenReturn(Mono.just(true));

        CreateOrderCommand cmd = CreateOrderCommand.forPhysical(
                "cust-123", Money.of(150.0, "EUR"),
                "addr", "Paris", "France");

        StepVerifier.create(service.createOrder(cmd))
                .expectError(OrderCreationException.class)
                .verify();

        verify(orderRepository, never()).save(any());
    }

    @Test
    @DisplayName("PHYSICAL : publie un OrderCreatedEvent avec le bon type")
    void shouldPublishCorrectEvent() {
        CreateOrderCommand cmd = CreateOrderCommand.forPhysical(
                "cust-123", Money.of(150.0, "EUR"),
                "1 rue de la Paix", "Paris", "France");

        StepVerifier.create(service.createOrder(cmd)).expectNextCount(1).verifyComplete();

        ArgumentCaptor<OrderEvent> captor = ArgumentCaptor.forClass(OrderEvent.class);
        verify(eventPublisher).publish(captor.capture());

        OrderCreatedEvent evt = (OrderCreatedEvent) captor.getValue();
        assertThat(evt.order().type()).isEqualTo(OrderType.PHYSICAL);
        assertThat(evt.order().customerId()).isEqualTo("cust-123");
    }
}
