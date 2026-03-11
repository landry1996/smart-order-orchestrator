package com.company.order.application;

import com.company.order.application.strategy.PhysicalOrderStrategy;
import com.company.order.domain.event.OrderEvent;
import com.company.order.domain.exception.TransientException;
import com.company.order.domain.model.*;
import com.company.order.application.port.out.EventPublisherPort;
import com.company.order.application.port.out.InventoryPort;
import com.company.order.application.port.out.PaymentPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("PhysicalOrderStrategy")
class PhysicalOrderStrategyTest {

    @Mock private PaymentPort paymentPort;
    @Mock private InventoryPort inventoryPort;
    @Mock private EventPublisherPort eventPublisher;

    private PhysicalOrderStrategy strategy;

    private PhysicalOrder sampleOrder;

    @BeforeEach
    void setUp() {
        strategy = new PhysicalOrderStrategy(paymentPort, inventoryPort, eventPublisher);

        sampleOrder = new PhysicalOrder(
                "order-001", "cust-123",
                Money.of(150.0, "EUR"),
                OrderStatus.PENDING,
                Instant.now(), "corr-id-123",
                "1 rue de la Paix", "Paris", "France"
        );
    }

    @Test
    @DisplayName("should complete order when payment and inventory succeed")
    void shouldCompleteOrderOnSuccess() {
        when(paymentPort.charge(any())).thenReturn(Mono.just(PaymentPort.PaymentResult.success("charge-ok")));
        when(inventoryPort.reserve(any())).thenReturn(Mono.empty());
        when(eventPublisher.publish(any())).thenReturn(Mono.empty());

        StepVerifier.create(strategy.process(sampleOrder))
                .assertNext(result -> {
                    assertThat(result.status()).isEqualTo(OrderStatus.COMPLETED);
                    assertThat(result.orderId()).isEqualTo("order-001");
                })
                .verifyComplete();

        verify(paymentPort).charge(sampleOrder);
        verify(inventoryPort).reserve(sampleOrder);
        verify(eventPublisher).publish(any(OrderEvent.class));
    }

    @Test
    @DisplayName("should return failed result when payment throws TransientException")
    void shouldHandlePaymentFailure() {
        when(paymentPort.charge(any())).thenReturn(
                Mono.error(new TransientException("Payment timeout"))
        );
        when(eventPublisher.publish(any())).thenReturn(Mono.empty());

        StepVerifier.create(strategy.process(sampleOrder))
                .assertNext(result -> {
                    assertThat(result.status()).isEqualTo(OrderStatus.FAILED);
                    assertThat(result.message()).contains("Payment timeout");
                })
                .verifyComplete();

        verify(paymentPort).charge(sampleOrder);
        verify(inventoryPort, never()).reserve(any());
    }

    @Test
    @DisplayName("supportedType should return PHYSICAL")
    void shouldSupportPhysicalType() {
        assertThat(strategy.supportedType()).isEqualTo(OrderType.PHYSICAL);
    }
}
