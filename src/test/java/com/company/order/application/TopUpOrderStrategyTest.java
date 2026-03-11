package com.company.order.application;

import com.company.order.application.port.out.CreditPort;
import com.company.order.application.port.out.EventPublisherPort;
import com.company.order.application.port.out.PaymentPort;
import com.company.order.application.strategy.TopUpOrderStrategy;
import com.company.order.domain.exception.TransientException;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("TopUpOrderStrategy — Partie 2")
class TopUpOrderStrategyTest {

    @Mock private PaymentPort       paymentPort;
    @Mock private CreditPort        creditPort;
    @Mock private EventPublisherPort eventPublisher;

    private TopUpOrderStrategy strategy;
    private TopUpOrder         sampleOrder;

    @BeforeEach
    void setUp() {
        strategy = new TopUpOrderStrategy(paymentPort, creditPort, eventPublisher);
        sampleOrder = new TopUpOrder(
                "order-topup-001", "cust-789",
                Money.of(50.0, "EUR"), OrderStatus.PENDING,
                Instant.now(), "corr-456", "ACC-123"
        );
    }

    @Test
    @DisplayName("Succès complet : paiement + crédit du compte")
    void shouldCompleteWithCreditApplied() {
        when(paymentPort.charge(any())).thenReturn(Mono.just(PaymentPort.PaymentResult.success("charge-002")));
        when(creditPort.credit(any(), any())).thenReturn(
                Mono.just(CreditPort.CreditResult.of("tx-001", Money.of(150.0, "EUR")))
        );
        when(eventPublisher.publish(any())).thenReturn(Mono.empty());

        StepVerifier.create(strategy.process(sampleOrder))
                .assertNext(result -> {
                    assertThat(result.status()).isEqualTo(OrderStatus.COMPLETED);
                    assertThat(result.orderId()).isEqualTo("order-topup-001");
                })
                .verifyComplete();

        verify(paymentPort).charge(sampleOrder);
        verify(creditPort).credit(eq("ACC-123"), eq(Money.of(50.0, "EUR")));
    }

    @Test
    @DisplayName("Échec transitoire du crédit : résultat FAILED (retry via Kafka)")
    void shouldHandleTransientCreditError() {
        when(paymentPort.charge(any())).thenReturn(Mono.just(PaymentPort.PaymentResult.success("charge-002")));
        when(creditPort.credit(any(), any())).thenReturn(
                Mono.error(new TransientException("Credit API timeout"))
        );
        when(eventPublisher.publish(any())).thenReturn(Mono.empty());

        StepVerifier.create(strategy.process(sampleOrder))
                .assertNext(result -> assertThat(result.status()).isEqualTo(OrderStatus.FAILED))
                .verifyComplete();
    }

    @Test
    @DisplayName("supportedType retourne TOPUP")
    void shouldSupportTopUpType() {
        assertThat(strategy.supportedType()).isEqualTo(OrderType.TOPUP);
    }
}
