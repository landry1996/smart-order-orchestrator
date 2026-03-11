package com.company.order.domain.exception;

/**
 * Exception PERMANENTE — le retry ne changera rien.
 * Exemples : carte refusée, données invalides, produit introuvable.
 *
 * Utilisée dans @RetryableTopic(exclude = PermanentException.class)
 * → le message part directement en DLQ sans retry.
 */
public class PermanentException extends DomainException {
    public PermanentException(String message) { super(message); }
    public PermanentException(String message, Throwable cause) { super(message, cause); }
}
