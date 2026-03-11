package com.company.order.infrastructure.web.dto;

import com.company.order.domain.model.Order;
import com.company.order.domain.model.OrderResult;
import com.company.order.domain.model.OrderStatus;
import com.company.order.domain.model.OrderType;

/**
 * DTO sortant pour la réponse HTTP — Partie 2 enrichi.
 * Deux factory methods :
 *   from(OrderResult) → utilisé par le POST (réponse 202)
 *   fromOrder(Order)  → utilisé par les GET (lecture en base)
 */
public record OrderResponse(
        String      orderId,
        OrderStatus status,
        OrderType   type,
        String      customerId,
        String      message
) {

    /** Utilisé par CreateOrderUseCase (POST). */
    public static OrderResponse from(OrderResult result) {
        return new OrderResponse(
                result.orderId(),
                result.status(),
                null,
                null,
                result.message()
        );
    }

    /** Utilisé par GetOrderUseCase (GET). Partie 2. */
    public static OrderResponse fromOrder(Order order) {
        return new OrderResponse(
                order.orderId(),
                order.status(),
                order.type(),
                order.customerId(),
                null
        );
    }
}
