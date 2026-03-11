package com.company.order.domain.event;

import com.company.order.domain.model.Order;

import java.time.Instant;
import java.util.UUID;

/**
 * Événement publié quand une commande est traitée avec succès.
 */
public record OrderCompletedEvent(
        String eventId,
        String orderId,
        String correlationId,
        Instant occurredAt
) implements OrderEvent {

    public static OrderCompletedEvent from(Order order) {
        return new OrderCompletedEvent(
                UUID.randomUUID().toString(),
                order.orderId(),
                order.correlationId(),
                Instant.now()
        );
    }
}
