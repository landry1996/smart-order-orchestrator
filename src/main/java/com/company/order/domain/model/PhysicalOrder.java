package com.company.order.domain.model;

import java.time.Instant;

/**
 * Commande physique — nécessite une livraison à une adresse.
 */
public record PhysicalOrder(
        String orderId,
        String customerId,
        Money amount,
        OrderStatus status,
        Instant createdAt,
        String correlationId,
        String shippingAddress,
        String shippingCity,
        String shippingCountry
) implements Order {

    @Override
    public OrderType type() {
        return OrderType.PHYSICAL;
    }
}
