package com.company.order.infrastructure.web;

import com.company.order.domain.exception.OrderCreationException;
import com.company.order.infrastructure.web.dto.ErrorResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;
import reactor.core.publisher.Mono;

/**
 * ADAPTER — Gestionnaire global d'exceptions HTTP.
 * Appartient à la couche infrastructure/web car il traduit des exceptions
 * domaine en réponses HTTP — une responsabilité purement technique.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(OrderCreationException.class)
    public Mono<ResponseEntity<ErrorResponse>> handleOrderCreationException(OrderCreationException e) {
        log.warn("Order creation failed: {}", e.getMessage());
        return Mono.just(ResponseEntity
                .badRequest()
                .body(ErrorResponse.badRequest(e.getMessage())));
    }

    @ExceptionHandler(WebExchangeBindException.class)
    public Mono<ResponseEntity<ErrorResponse>> handleValidationException(WebExchangeBindException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                .reduce((a, b) -> a + " | " + b)
                .orElse("Validation failed");
        log.warn("Validation error: {}", message);
        return Mono.just(ResponseEntity
                .badRequest()
                .body(ErrorResponse.badRequest(message)));
    }

    @ExceptionHandler(Exception.class)
    public Mono<ResponseEntity<ErrorResponse>> handleGenericException(Exception e) {
        log.error("Unexpected error: {}", e.getMessage(), e);
        return Mono.just(ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ErrorResponse.internalError("An unexpected error occurred")));
    }
}
