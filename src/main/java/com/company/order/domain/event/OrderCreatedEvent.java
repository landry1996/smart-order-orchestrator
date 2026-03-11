package com.company.order.domain.event;

import com.company.order.domain.model.Order;

import java.time.Instant;
import java.util.UUID;

/**
 * Événement publié quand une commande est créée.
 * Contient l'order complet pour le consumer Kafka.
 */
public record OrderCreatedEvent(
        String eventId,
        String orderId,
        String correlationId,
        Instant occurredAt,
        Order order
) implements OrderEvent {

    public static OrderCreatedEvent from(Order order) {
        return new OrderCreatedEvent(
                UUID.randomUUID().toString(),
                order.orderId(),
                order.correlationId(),
                Instant.now(),
                order
        );
    }
}
