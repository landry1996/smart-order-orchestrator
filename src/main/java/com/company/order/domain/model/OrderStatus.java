package com.company.order.domain.model;

/**
 * États possibles d'une commande..
 */
public enum OrderStatus {

    PENDING,
    PROCESSING,
    COMPLETED,
    FAILED;

    /**
     * Vérifie si la transition vers le statut donné est autorisée.
     */
    public boolean canTransitionTo(OrderStatus next) {
        return switch (this) {
            case PENDING     -> next == PROCESSING;
            case PROCESSING  -> next == COMPLETED || next == FAILED;
            case COMPLETED, FAILED -> false;
        };
    }
}
