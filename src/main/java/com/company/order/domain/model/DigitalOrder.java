package com.company.order.domain.model;

import java.time.Instant;

/**
 * Commande numérique — activation d'une licence SaaS/logiciel.
 * Pas de livraison physique, pas de gestion de stock.
 */
public record DigitalOrder(
        String orderId,
        String customerId,
        Money amount,
        OrderStatus status,
        Instant createdAt,
        String correlationId,
        String productKey,
        int licenseCount
) implements Order {

    @Override
    public OrderType type() {
        return OrderType.DIGITAL;
    }
}
