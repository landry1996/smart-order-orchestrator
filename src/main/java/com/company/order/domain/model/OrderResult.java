package com.company.order.domain.model;

/**
 * Résultat retourné après création d'une commande.
 */
public record OrderResult(
        String orderId,
        OrderStatus status,
        String message
) {

    public static OrderResult accepted(String orderId) {
        return new OrderResult(orderId, OrderStatus.PENDING, "Order accepted and queued for processing");
    }

    public static OrderResult completed(String orderId) {
        return new OrderResult(orderId, OrderStatus.COMPLETED, "Order processed successfully");
    }

    public static OrderResult failed(String orderId, String reason) {
        return new OrderResult(orderId, OrderStatus.FAILED, reason);
    }
}
