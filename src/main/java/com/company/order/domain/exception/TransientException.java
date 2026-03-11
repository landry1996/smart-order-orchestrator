package com.company.order.domain.exception;

/**
 * Exception TRANSITOIRE — un retry peut résoudre le problème.
 * Exemples : timeout API, service temporairement indisponible, rate limit.
 *
 * Utilisée dans @RetryableTopic(include = TransientException.class)
 */
public class TransientException extends DomainException {
    public TransientException(String message) { super(message); }
    public TransientException(String message, Throwable cause) { super(message, cause); }
}
