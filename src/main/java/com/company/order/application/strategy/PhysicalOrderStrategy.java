package com.company.order.application.strategy;

import com.company.order.application.port.out.EventPublisherPort;
import com.company.order.application.port.out.InventoryPort;
import com.company.order.application.port.out.PaymentPort;
import com.company.order.domain.event.OrderCompletedEvent;
import com.company.order.domain.event.OrderFailedEvent;
import com.company.order.domain.model.Order;
import com.company.order.domain.model.OrderResult;
import com.company.order.domain.model.OrderType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * STRATÉGIE pour commandes PHYSICAL.
 *
 * Workflow :
 *   1. Charger le paiement (PaymentPort)
 *   2. Réserver le stock (InventoryPort)
 *   3. Publier OrderCompletedEvent
 *
 * En cas d'échec : publier OrderFailedEvent
 */
@Component
public class PhysicalOrderStrategy implements OrderProcessingStrategy {

    private static final Logger log = LoggerFactory.getLogger(PhysicalOrderStrategy.class);

    private final PaymentPort paymentPort;
    private final InventoryPort inventoryPort;
    private final EventPublisherPort eventPublisher;

    public PhysicalOrderStrategy(PaymentPort paymentPort, InventoryPort inventoryPort, EventPublisherPort eventPublisher) {
        this.paymentPort = paymentPort;
        this.inventoryPort = inventoryPort;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public OrderType supportedType() {
        return OrderType.PHYSICAL;
    }

    @Override
    public Mono<OrderResult> process(Order order) {
        log.info("[PHYSICAL] Starting processing orderId={}", order.orderId());

        return paymentPort.charge(order)
                .doOnNext(payment -> log.info(
                        "[PHYSICAL] Payment OK orderId={} chargeId={}",
                        order.orderId(), payment.chargeId()
                ))
                .flatMap(payment -> inventoryPort.reserve(order)
                        .doOnSuccess(__ -> log.info(
                                "[PHYSICAL] Inventory reserved orderId={}", order.orderId()
                        ))
                )
                .flatMap(__ -> eventPublisher.publish(OrderCompletedEvent.from(order)))
                .thenReturn(OrderResult.completed(order.orderId()))
                .doOnError(e -> log.error(
                        "[PHYSICAL] Processing failed orderId={} error={}",
                        order.orderId(), e.getMessage()
                ))
                .onErrorResume(e -> eventPublisher
                        .publish(OrderFailedEvent.from(order, e.getMessage()))
                        .thenReturn(OrderResult.failed(order.orderId(), e.getMessage()))
                );
    }
}
