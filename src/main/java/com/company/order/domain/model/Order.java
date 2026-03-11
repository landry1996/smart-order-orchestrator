package com.company.order.domain.model;

import java.time.Instant;

/**
 * Interface scellée représentant une commande.
 */
public sealed interface Order
        permits PhysicalOrder, DigitalOrder, TopUpOrder {

    String orderId();
    String customerId();
    Money amount();
    OrderStatus status();
    OrderType type();
    Instant createdAt();
    String correlationId();
}
