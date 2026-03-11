package com.company.order.application.service;

import com.company.order.application.command.CreateOrderCommand;
import com.company.order.application.port.in.CreateOrderUseCase;
import com.company.order.application.port.out.EventPublisherPort;
import com.company.order.application.port.out.OrderRepositoryPort;
import com.company.order.application.validator.OrderValidator;
import com.company.order.domain.event.OrderCreatedEvent;
import com.company.order.domain.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Instant;
import java.util.UUID;

/**
 * IMPLÉMENTATION du port inbound CreateOrderUseCase.
 *
 * Partie 2 — pipeline enrichi :
 *   1. Validation métier (OrderValidator)           ← NOUVEAU
 *   2. Idempotence : rejet des doublons             ← NOUVEAU
 *   3. Persistance de la commande                   ← NOUVEAU
 *   4. Publication de l'événement Kafka
 *
 * Tous les appels sortants passent EXCLUSIVEMENT par des Output Ports.
 * Cette classe ne connaît ni R2DBC, ni Kafka, ni aucun framework externe.
 */
@Service
public class CreateOrderService implements CreateOrderUseCase {

    private static final Logger log = LoggerFactory.getLogger(CreateOrderService.class);

    private final EventPublisherPort  eventPublisher;
    private final OrderRepositoryPort orderRepository; // Partie 2
    private final OrderValidator      validator;       // Partie 2

    public CreateOrderService(EventPublisherPort eventPublisher, OrderRepositoryPort orderRepository, OrderValidator validator) {
        this.eventPublisher = eventPublisher;
        this.orderRepository = orderRepository;
        this.validator = validator;
    }

    @Override
    public Mono<OrderResult> createOrder(CreateOrderCommand command) {
        return Mono
                .fromCallable(() -> {
                    // 1. Validation métier synchrone avant toute opération I/O
                    validator.validate(command);
                    return buildOrder(command);
                })
                .subscribeOn(Schedulers.boundedElastic())
                .doOnNext(order -> MDC.put("correlationId", order.correlationId()))

                // 2. Idempotence : on rejette une commande déjà connue
                .flatMap(order ->
                        orderRepository.existsById(order.orderId())
                                .flatMap(exists -> {
                                    if (exists) {
                                        log.warn("Duplicate order rejected orderId={}", order.orderId());
                                        return Mono.<Order>error(new com.company.order.domain.exception
                                                .OrderCreationException("Duplicate orderId: " + order.orderId()));
                                    }
                                    return Mono.just(order);
                                })
                )

                // 3. Persistance avant publication (pas de message Kafka sans trace en base)
                .flatMap(order ->
                        orderRepository.save(order)
                                .doOnSuccess(saved -> log.info(
                                        "Order persisted orderId={} type={} customerId={}",
                                        saved.orderId(), saved.type(), saved.customerId()
                                ))
                )

                // 4. Publication de l'événement Kafka
                .flatMap(order ->
                        eventPublisher
                                .publish(OrderCreatedEvent.from(order))
                                .thenReturn(order)
                )
                .map(order -> OrderResult.accepted(order.orderId()))
                .doOnSuccess(result ->
                        log.info("Order accepted and queued orderId={}", result.orderId())
                )
                .doOnError(e ->
                        log.error("Failed to create order customerId={} error={}",
                                command.customerId(), e.getMessage())
                )
                .doFinally(__ -> MDC.remove("correlationId"));
    }

    private Order buildOrder(CreateOrderCommand command) {
        String orderId = UUID.randomUUID().toString();
        Instant now = Instant.now();

        return switch (command.type()) {
            case PHYSICAL -> new PhysicalOrder(
                    orderId, command.customerId(), command.amount(),
                    OrderStatus.PENDING, now, command.correlationId(),
                    command.shippingAddress(), command.shippingCity(), command.shippingCountry()
            );
            case DIGITAL -> new DigitalOrder(
                    orderId, command.customerId(), command.amount(),
                    OrderStatus.PENDING, now, command.correlationId(),
                    command.productKey(),
                    command.licenseCount() != null ? command.licenseCount() : 1
            );
            case TOPUP -> new TopUpOrder(
                    orderId, command.customerId(), command.amount(),
                    OrderStatus.PENDING, now, command.correlationId(),
                    command.accountId()
            );
        };
    }
}
