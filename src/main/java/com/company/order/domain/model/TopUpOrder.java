package com.company.order.domain.model;

import java.time.Instant;

/**
 * Commande de recharge — crédite un compte client.
 * Pas de livraison, pas de stock.
 */
public record TopUpOrder(
        String orderId,
        String customerId,
        Money amount,
        OrderStatus status,
        Instant createdAt,
        String correlationId,
        String accountId
) implements Order {

    @Override
    public OrderType type() {
        return OrderType.TOPUP;
    }
}
