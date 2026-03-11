package com.company.order.infrastructure.web.dto;

import java.time.Instant;

/**
 * DTO pour les réponses d'erreur HTTP.
 */
public record ErrorResponse(
        int status,
        String error,
        String message,
        Instant timestamp
) {

    public static ErrorResponse of(int status, String error, String message) {
        return new ErrorResponse(status, error, message, Instant.now());
    }

    public static ErrorResponse badRequest(String message) {
        return of(400, "Bad Request", message);
    }

    public static ErrorResponse internalError(String message) {
        return of(500, "Internal Server Error", message);
    }
}
