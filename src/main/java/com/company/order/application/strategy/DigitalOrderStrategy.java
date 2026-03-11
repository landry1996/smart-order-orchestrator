package com.company.order.application.strategy;

import com.company.order.application.port.out.EventPublisherPort;
import com.company.order.application.port.out.LicensePort;
import com.company.order.application.port.out.PaymentPort;
import com.company.order.domain.event.OrderCompletedEvent;
import com.company.order.domain.event.OrderFailedEvent;
import com.company.order.domain.model.DigitalOrder;
import com.company.order.domain.model.Order;
import com.company.order.domain.model.OrderResult;
import com.company.order.domain.model.OrderType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * STRATÉGIE pour commandes DIGITAL.
 *
 * Partie 2 : LicensePort branché — le TODO est supprimé.
 *
 * Workflow :
 *   1. Charger le paiement (PaymentPort)
 *   2. Activer les licences (LicensePort)  ← NOUVEAU
 *   3. Publier OrderCompletedEvent
 *
 * Choix réactif : flatMap séquentiel car l'activation ne peut
 * démarrer qu'après confirmation du paiement.
 */
@Component
public class DigitalOrderStrategy implements OrderProcessingStrategy {

    private static final Logger log = LoggerFactory.getLogger(DigitalOrderStrategy.class);

    private final PaymentPort       paymentPort;
    private final LicensePort       licensePort;     // Partie 2 — injecté par Spring
    private final EventPublisherPort eventPublisher;

    public DigitalOrderStrategy(PaymentPort paymentPort, LicensePort licensePort, EventPublisherPort eventPublisher) {
        this.paymentPort = paymentPort;
        this.licensePort = licensePort;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public OrderType supportedType() {
        return OrderType.DIGITAL;
    }

    @Override
    public Mono<OrderResult> process(Order order) {
        log.info("[DIGITAL] Starting processing orderId={}", order.orderId());

        DigitalOrder digitalOrder = (DigitalOrder) order;

        return paymentPort.charge(order)
                .doOnNext(payment -> log.info(
                        "[DIGITAL] Payment OK orderId={} chargeId={}",
                        order.orderId(), payment.chargeId()
                ))
                .flatMap(payment ->
                        licensePort.activate(digitalOrder.productKey(), digitalOrder.licenseCount())
                                .doOnNext(lr -> log.info(
                                        "[DIGITAL] Licenses activated orderId={} activationId={} count={}",
                                        order.orderId(), lr.activationId(), lr.licenseKeys().size()
                                ))
                )
                .flatMap(licenseResult -> eventPublisher.publish(OrderCompletedEvent.from(order)))
                .thenReturn(OrderResult.completed(order.orderId()))
                .doOnError(e -> log.error(
                        "[DIGITAL] Processing failed orderId={} error={}",
                        order.orderId(), e.getMessage()
                ))
                .onErrorResume(e -> eventPublisher
                        .publish(OrderFailedEvent.from(order, e.getMessage()))
                        .thenReturn(OrderResult.failed(order.orderId(), e.getMessage()))
                );
    }
}
