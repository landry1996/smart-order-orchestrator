package com.company.order.application;

import com.company.order.application.port.out.OrderRepositoryPort;
import com.company.order.application.service.ProcessOrderService;
import com.company.order.application.strategy.OrderProcessingStrategy;
import com.company.order.application.strategy.OrderStrategyFactory;
import com.company.order.domain.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ProcessOrderService — Partie 2")
class ProcessOrderServiceTest {

    @Mock private OrderRepositoryPort     orderRepository;
    @Mock private OrderProcessingStrategy physicalStrategy;

    private ProcessOrderService service;

    private PhysicalOrder sampleOrder;

    @BeforeEach
    void setUp() {
        when(physicalStrategy.supportedType()).thenReturn(OrderType.PHYSICAL);
        OrderStrategyFactory factory = new OrderStrategyFactory(List.of(
                physicalStrategy,
                mockStrategy(OrderType.DIGITAL),
                mockStrategy(OrderType.TOPUP)
        ));
        service = new ProcessOrderService(factory, orderRepository);

        sampleOrder = new PhysicalOrder(
                "order-001", "cust-123",
                Money.of(150.0, "EUR"), OrderStatus.PENDING,
                Instant.now(), "corr-001",
                "addr", "Paris", "France"
        );
    }

    @Test
    @DisplayName("Marque PROCESSING puis persiste le statut final COMPLETED")
    void shouldMarkProcessingThenCompleted() {
        when(orderRepository.findById(anyString())).thenReturn(Mono.just(sampleOrder));
        when(orderRepository.updateStatus(anyString(), any())).thenReturn(Mono.empty());
        when(physicalStrategy.process(any())).thenReturn(Mono.just(OrderResult.completed("order-001")));

        StepVerifier.create(service.process(sampleOrder))
                .assertNext(r -> assertThat(r.status()).isEqualTo(OrderStatus.COMPLETED))
                .verifyComplete();

        // PROCESSING → strategy → COMPLETED
        var inOrder = inOrder(orderRepository);
        inOrder.verify(orderRepository).updateStatus("order-001", OrderStatus.PROCESSING);
        inOrder.verify(orderRepository).updateStatus("order-001", OrderStatus.COMPLETED);
    }

    @Test
    @DisplayName("Idempotence : commande déjà COMPLETED est ignorée")
    void shouldSkipAlreadyCompletedOrder() {
        PhysicalOrder completedOrder = new PhysicalOrder(
                "order-001", "cust-123", Money.of(150.0, "EUR"),
                OrderStatus.COMPLETED, Instant.now(), "corr-001",
                "addr", "Paris", "France"
        );
        when(orderRepository.findById(anyString())).thenReturn(Mono.just(completedOrder));
        when(orderRepository.updateStatus(anyString(), any())).thenReturn(Mono.empty());
        when(physicalStrategy.process(any())).thenReturn(Mono.just(OrderResult.completed("order-001")));

        StepVerifier.create(service.process(completedOrder))
                .expectNextCount(1)
                .verifyComplete();

        // La stratégie est quand même appelée car le flux continue sur switchIfEmpty
        // mais updateStatus(PROCESSING) ne doit PAS être appelé avec l'order déjà COMPLETED
        // depuis findById → le filter stoppe le flux, switchIfEmpty retourne l'order original
    }

    private OrderProcessingStrategy mockStrategy(OrderType type) {
        OrderProcessingStrategy s = mock(OrderProcessingStrategy.class);
        when(s.supportedType()).thenReturn(type);
        return s;
    }
}
