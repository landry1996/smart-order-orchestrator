package com.company.order.domain.exception;

/**
 * Exception de base du domaine.
 * Toutes les exceptions métier héritent de celle-ci.
 */
public abstract class DomainException extends RuntimeException {

    protected DomainException(String message) {
        super(message);
    }

    protected DomainException(String message, Throwable cause) {
        super(message, cause);
    }
}
