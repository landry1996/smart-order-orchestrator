package com.company.order.infrastructure.kafka;

import com.company.order.application.port.in.ProcessOrderUseCase;
import com.company.order.domain.event.OrderCreatedEvent;
import com.company.order.domain.exception.PermanentException;
import com.company.order.domain.exception.TransientException;
import com.company.order.domain.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("OrderCreatedConsumer — tests unitaires")
class OrderCreatedConsumerTest {

    @Mock
    private ProcessOrderUseCase processOrderUseCase;

    private OrderCreatedConsumer consumer;

    private final PhysicalOrder sampleOrder = new PhysicalOrder(
            "order-001", "cust-1",
            Money.of(100.0, "EUR"), OrderStatus.PENDING,
            Instant.now(), "corr-001",
            "Addr", "City", "Country"
    );

    private OrderCreatedEvent sampleEvent;

    @BeforeEach
    void setUp() {
        consumer = new OrderCreatedConsumer(processOrderUseCase);
        sampleEvent = OrderCreatedEvent.from(sampleOrder);
    }

    // ── Cas nominal ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("onOrderCreated() délègue à processOrderUseCase.process()")
    void onOrderCreatedDelegatesToUseCase() {
        when(processOrderUseCase.process(sampleOrder))
                .thenReturn(Mono.just(OrderResult.completed("order-001")));

        consumer.onOrderCreated(sampleEvent, 0, 42L, 1);

        verify(processOrderUseCase).process(sampleOrder);
    }

    @Test
    @DisplayName("onOrderCreated() fonctionne sans delivery attempt (null)")
    void onOrderCreatedWithNullAttempt() {
        when(processOrderUseCase.process(sampleOrder))
                .thenReturn(Mono.just(OrderResult.completed("order-001")));

        consumer.onOrderCreated(sampleEvent, 0, 0L, null);

        verify(processOrderUseCase).process(sampleOrder);
    }

    // ── Erreurs ───────────────────────────────────────────────────────────────

    @Test
    @DisplayName("PermanentException levée par processOrderUseCase se propage")
    void permanentExceptionPropagates() {
        when(processOrderUseCase.process(sampleOrder))
                .thenReturn(Mono.error(new PermanentException("Product not found")));

        assertThatThrownBy(() -> consumer.onOrderCreated(sampleEvent, 0, 0L, 1))
                .isInstanceOf(PermanentException.class)
                .hasMessageContaining("Product not found");
    }

    @Test
    @DisplayName("TransientException levée par processOrderUseCase se propage (trigger retry)")
    void transientExceptionPropagates() {
        when(processOrderUseCase.process(sampleOrder))
                .thenReturn(Mono.error(new TransientException("Downstream timeout")));

        assertThatThrownBy(() -> consumer.onOrderCreated(sampleEvent, 0, 0L, 1))
                .isInstanceOf(TransientException.class)
                .hasMessageContaining("Downstream timeout");
    }

    @Test
    @DisplayName("OrderResult.failed() ne lève pas d'exception — le message est considéré traité")
    void failedResultDoesNotThrow() {
        when(processOrderUseCase.process(sampleOrder))
                .thenReturn(Mono.just(OrderResult.failed("order-001", "Insufficient stock")));

        // Pas d'exception attendue — le FAILED est un état terminal normal
        consumer.onOrderCreated(sampleEvent, 0, 0L, 1);

        verify(processOrderUseCase).process(sampleOrder);
    }
}
