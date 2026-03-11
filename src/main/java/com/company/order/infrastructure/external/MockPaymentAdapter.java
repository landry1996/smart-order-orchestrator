package com.company.order.infrastructure.external;

import com.company.order.domain.exception.TransientException;
import com.company.order.domain.model.Order;
import com.company.order.application.port.out.PaymentPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.UUID;

/**
 * ADAPTER OUTBOUND — Implémentation MOCK du PaymentPort.
 *
 * MVP : simule un appel à une API de paiement externe.
 * Production : remplacer par StripePaymentAdapter avec WebClient.
 *
 * Cette classe est dans infrastructure/external — le domaine n'en sait rien.
 * Le domaine ne connaît que PaymentPort (l'interface).
 */
@Component
@Profile("!prod")
public class MockPaymentAdapter implements PaymentPort {

    private static final Logger log = LoggerFactory.getLogger(MockPaymentAdapter.class);

    @Override
    public Mono<PaymentResult> charge(Order order) {
        log.info("[MockPayment] Charging orderId={} amount={}",
                order.orderId(), order.amount());

        // Simulation d'une latence réseau (non-bloquant)
        return Mono.delay(Duration.ofMillis(100))
                .map(__ -> {
                    String chargeId = "charge_" + UUID.randomUUID().toString().substring(0, 8);
                    log.info("[MockPayment] Payment successful orderId={} chargeId={}",
                            order.orderId(), chargeId);
                    return PaymentResult.success(chargeId);
                })
                // Exemple : déclencher un TransientException pour tester le retry
                 .then(Mono.error(new TransientException("Payment API timeout")))
                ;
    }
}
