package com.company.order.domain.event;

import com.company.order.domain.model.Order;

import java.time.Instant;
import java.util.UUID;

/**
 * Événement publié quand le traitement d'une commande échoue.
 */
public record OrderFailedEvent(
        String eventId,
        String orderId,
        String correlationId,
        Instant occurredAt,
        String reason
) implements OrderEvent {

    public static OrderFailedEvent from(Order order, String reason) {
        return new OrderFailedEvent(
                UUID.randomUUID().toString(),
                order.orderId(),
                order.correlationId(),
                Instant.now(),
                reason
        );
    }
}
