package com.company.order.domain.exception;

import com.company.order.domain.model.OrderType;

// ─── Exceptions PERMANENTES (pas de retry) ────────────────────────────────

/**
 * Erreur permanente — le retry ne résoudra pas le problème.
 * Exemples : carte refusée, données invalides, fraude détectée.
 */
public class OrderCreationException extends DomainException {
    public OrderCreationException(String message) { super(message); }
    public OrderCreationException(String message, Throwable cause) { super(message, cause); }
}
