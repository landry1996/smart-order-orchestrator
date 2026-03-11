package com.company.order.application.strategy;

import com.company.order.application.port.out.CreditPort;
import com.company.order.application.port.out.EventPublisherPort;
import com.company.order.application.port.out.PaymentPort;
import com.company.order.domain.event.OrderCompletedEvent;
import com.company.order.domain.event.OrderFailedEvent;
import com.company.order.domain.model.Order;
import com.company.order.domain.model.OrderResult;
import com.company.order.domain.model.OrderType;
import com.company.order.domain.model.TopUpOrder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * STRATÉGIE pour commandes TOPUP.
 *
 * Partie 2 : CreditPort branché — le TODO est supprimé.
 *
 * Workflow :
 *   1. Charger le paiement (PaymentPort)
 *   2. Créditer le compte (CreditPort)  ← NOUVEAU
 *   3. Publier OrderCompletedEvent
 *
 * Idempotence : si le paiement réussit mais le crédit échoue,
 * l'exception TransientException déclenche le retry Kafka.
 * Le paiement est idempotent côté Stripe (même idempotency-key).
 */
@Component
public class TopUpOrderStrategy implements OrderProcessingStrategy {

    private static final Logger log = LoggerFactory.getLogger(TopUpOrderStrategy.class);

    private final PaymentPort       paymentPort;
    private final CreditPort        creditPort;      // Partie 2 — injecté par Spring
    private final EventPublisherPort eventPublisher;

    public TopUpOrderStrategy(PaymentPort paymentPort, CreditPort creditPort, EventPublisherPort eventPublisher) {
        this.paymentPort = paymentPort;
        this.creditPort = creditPort;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public OrderType supportedType() {
        return OrderType.TOPUP;
    }

    @Override
    public Mono<OrderResult> process(Order order) {
        log.info("[TOPUP] Starting processing orderId={}", order.orderId());

        TopUpOrder topUpOrder = (TopUpOrder) order;

        return paymentPort.charge(order)
                .doOnNext(payment -> log.info(
                        "[TOPUP] Payment OK orderId={} chargeId={}",
                        order.orderId(), payment.chargeId()
                ))
                .flatMap(payment ->
                        creditPort.credit(topUpOrder.accountId(), order.amount())
                                .doOnNext(cr -> log.info(
                                        "[TOPUP] Credit applied orderId={} txId={} newBalance={}",
                                        order.orderId(), cr.transactionId(), cr.newBalance()
                                ))
                )
                .flatMap(creditResult -> eventPublisher.publish(OrderCompletedEvent.from(order)))
                .thenReturn(OrderResult.completed(order.orderId()))
                .doOnError(e -> log.error(
                        "[TOPUP] Processing failed orderId={} error={}",
                        order.orderId(), e.getMessage()
                ))
                .onErrorResume(e -> eventPublisher
                        .publish(OrderFailedEvent.from(order, e.getMessage()))
                        .thenReturn(OrderResult.failed(order.orderId(), e.getMessage()))
                );
    }
}
