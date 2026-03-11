package com.company.order.application;

import com.company.order.application.port.out.EventPublisherPort;
import com.company.order.application.port.out.LicensePort;
import com.company.order.application.port.out.PaymentPort;
import com.company.order.application.strategy.DigitalOrderStrategy;
import com.company.order.domain.exception.PermanentException;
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
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("DigitalOrderStrategy — Partie 2")
class DigitalOrderStrategyTest {

    @Mock private PaymentPort       paymentPort;
    @Mock private LicensePort       licensePort;
    @Mock private EventPublisherPort eventPublisher;

    private DigitalOrderStrategy strategy;
    private DigitalOrder         sampleOrder;

    @BeforeEach
    void setUp() {
        strategy = new DigitalOrderStrategy(paymentPort, licensePort, eventPublisher);
        sampleOrder = new DigitalOrder(
                "order-digital-001", "cust-456",
                Money.of(49.99, "EUR"), OrderStatus.PENDING,
                Instant.now(), "corr-123",
                "PROD-KEY-XYZ", 3
        );
    }

    @Test
    @DisplayName("Succès complet : paiement + activation de licences")
    void shouldCompleteWithLicenseActivation() {
        when(paymentPort.charge(any())).thenReturn(Mono.just(PaymentPort.PaymentResult.success("charge-001")));
        when(licensePort.activate(anyString(), anyInt())).thenReturn(
                Mono.just(LicensePort.LicenseResult.of("act-001", List.of("KEY-A", "KEY-B", "KEY-C")))
        );
        when(eventPublisher.publish(any())).thenReturn(Mono.empty());

        StepVerifier.create(strategy.process(sampleOrder))
                .assertNext(result -> {
                    assertThat(result.status()).isEqualTo(OrderStatus.COMPLETED);
                    assertThat(result.orderId()).isEqualTo("order-digital-001");
                })
                .verifyComplete();

        verify(paymentPort).charge(sampleOrder);
        verify(licensePort).activate("PROD-KEY-XYZ", 3);
        verify(eventPublisher).publish(any());
    }

    @Test
    @DisplayName("Échec permanent de licences : résultat FAILED, pas de retry")
    void shouldHandlePermanentLicenseError() {
        when(paymentPort.charge(any())).thenReturn(Mono.just(PaymentPort.PaymentResult.success("charge-001")));
        when(licensePort.activate(anyString(), anyInt())).thenReturn(
                Mono.error(new PermanentException("Product not found: PROD-KEY-XYZ"))
        );
        when(eventPublisher.publish(any())).thenReturn(Mono.empty());

        StepVerifier.create(strategy.process(sampleOrder))
                .assertNext(result -> {
                    assertThat(result.status()).isEqualTo(OrderStatus.FAILED);
                    assertThat(result.message()).contains("Product not found");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("supportedType retourne DIGITAL")
    void shouldSupportDigitalType() {
        assertThat(strategy.supportedType()).isEqualTo(OrderType.DIGITAL);
    }
}
