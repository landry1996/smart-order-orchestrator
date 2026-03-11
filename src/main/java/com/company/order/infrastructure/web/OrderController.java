package com.company.order.infrastructure.web;

import com.company.order.application.port.in.CreateOrderUseCase;
import com.company.order.application.port.in.GetOrderUseCase;
import com.company.order.infrastructure.web.dto.CreateOrderRequest;
import com.company.order.infrastructure.web.dto.OrderResponse;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Optional;
import java.util.UUID;

/**
 * ADAPTER INBOUND — REST Controller WebFlux.
 * Partie 2 : endpoints GET ajoutés via GetOrderUseCase.
 * Ce controller ne connaît que les INPUT PORTS — jamais les services directement.
 */
@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private static final Logger log = LoggerFactory.getLogger(OrderController.class);

    private final CreateOrderUseCase createOrderUseCase;
    private final GetOrderUseCase    getOrderUseCase;    // Partie 2

    public OrderController(CreateOrderUseCase createOrderUseCase, GetOrderUseCase getOrderUseCase) {
        this.createOrderUseCase = createOrderUseCase;
        this.getOrderUseCase = getOrderUseCase;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Mono<OrderResponse> createOrder(
            @RequestBody @Valid CreateOrderRequest request,
            ServerHttpRequest httpRequest
    ) {
        String correlationId = extractOrGenerateCorrelationId(httpRequest);
        log.info("POST /orders type={} customerId={} correlationId={}",
                request.type(), request.customerId(), correlationId);

        return createOrderUseCase
                .createOrder(request.toCommand(correlationId))
                .map(OrderResponse::from);
    }

    /**
     * Partie 2 — Récupère une commande par son identifiant.
     * GET /api/v1/orders/{orderId}
     */
    @GetMapping("/{orderId}")
    public Mono<OrderResponse> getOrder(@PathVariable String orderId) {
        return getOrderUseCase.getById(orderId)
                .map(OrderResponse::fromOrder)
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Order not found: " + orderId)));
    }

    /**
     * Partie 2 — Liste les commandes d'un client.
     * GET /api/v1/orders?customerId=xxx
     */
    @GetMapping
    public Flux<OrderResponse> getOrdersByCustomer(
            @RequestParam(required = false) String customerId
    ) {
        if (customerId == null || customerId.isBlank()) {
            return Flux.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "customerId query parameter is required"));
        }
        return getOrderUseCase.getByCustomerId(customerId).map(OrderResponse::fromOrder);
    }

    @GetMapping("/health")
    public Mono<String> health() {
        return Mono.just("Smart Order Orchestrator is running");
    }

    private String extractOrGenerateCorrelationId(ServerHttpRequest request) {
        return Optional.ofNullable(request.getHeaders().getFirst("X-Correlation-ID"))
                .filter(s -> !s.isBlank())
                .orElse(UUID.randomUUID().toString());
    }
}
