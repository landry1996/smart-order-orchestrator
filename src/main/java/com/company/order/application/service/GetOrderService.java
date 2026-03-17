package com.company.order.application.service;

import com.company.order.application.port.in.GetOrderUseCase;
import com.company.order.application.port.out.OrderRepositoryPort;
import com.company.order.domain.model.Order;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * IMPLÉMENTATION du port inbound GetOrderUseCase.
 * <p>
 * Partie 2 : délègue la lecture au OrderRepositoryPort.
 * Aucune connaissance de R2DBC ni de la structure de la table.
 */
@Service
public class GetOrderService implements GetOrderUseCase {

    private static final Logger log = LoggerFactory.getLogger(GetOrderService.class);

    private final OrderRepositoryPort orderRepository;

    public GetOrderService(OrderRepositoryPort orderRepository) {
        this.orderRepository = orderRepository;
    }

    @Override
    public Mono<Order> getById(String orderId) {
        log.debug("Fetching order orderId={}", orderId);
        return orderRepository.findById(orderId)
                .doOnNext(o -> log.debug("Found order orderId={} status={}", o.orderId(), o.status()))
                .switchIfEmpty(Mono.defer(() -> {
                    log.warn("Order not found orderId={}", orderId);
                    return Mono.empty();
                }));
    }

    @Override
    public Flux<Order> getByCustomerId(String customerId) {
        log.debug("Fetching orders for customerId={}", customerId);
        return orderRepository.findByCustomerId(customerId);
    }
}
