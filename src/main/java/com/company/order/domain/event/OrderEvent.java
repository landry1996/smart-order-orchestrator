package com.company.order.domain.event;

import java.time.Instant;

/**
 * Interface scellée représentant un événement domaine.
 */
public sealed interface OrderEvent
        permits OrderCreatedEvent, OrderCompletedEvent, OrderFailedEvent {

    String eventId();
    String orderId();
    String correlationId();
    Instant occurredAt();
}
