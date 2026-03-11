package com.company.order.application.service;

import com.company.order.application.port.in.ProcessOrderUseCase;
import com.company.order.application.port.out.OrderRepositoryPort;
import com.company.order.application.strategy.OrderStrategyFactory;
import com.company.order.application.validator.DigitalOrderValidator;
import com.company.order.domain.model.Order;
import com.company.order.domain.model.OrderResult;
import com.company.order.domain.model.OrderStatus;

import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.logging.Logger;

/**
 * IMPLÉMENTATION du port inbound ProcessOrderUseCase.
 *
 * Partie 2 — pipeline enrichi :
 *   1. Idempotence : ignorer les commandes déjà COMPLETED     ← NOUVEAU
 *   2. Marquer PROCESSING (visibilité opérationnelle)         ← NOUVEAU
 *   3. Déléguer à la stratégie adaptée au type
 *   4. Mettre à jour le statut final en base                 ← NOUVEAU
 *
 * La séparation CreateOrderService / ProcessOrderService respecte
 * le principe de Single Responsibility :
 *   - Create = valider l'intent et le mettre en file
 *   - Process = exécuter le workflow métier complet
 */
@Service
public class ProcessOrderService implements ProcessOrderUseCase {

    private final OrderStrategyFactory strategyFactory;
    private final OrderRepositoryPort  orderRepository;
    private Logger log = Logger.getLogger(DigitalOrderValidator.class.getName());// Partie 2

    public ProcessOrderService(OrderStrategyFactory strategyFactory, OrderRepositoryPort orderRepository) {
        this.strategyFactory = strategyFactory;
        this.orderRepository = orderRepository;
    }

    @Override
    public Mono<OrderResult> process(Order order) {
        log.info("Processing order orderId={} type={}");

        return orderRepository.findById(order.orderId())
                // Idempotence : si déjà complétée, on ne retraite pas
                .filter(existing -> existing.status() != OrderStatus.COMPLETED)
                .switchIfEmpty(Mono.defer(() -> {
                    if (order.status() == OrderStatus.COMPLETED) {
                        log.info("Order already COMPLETED, skipping orderId={}");
                    }
                    return Mono.just(order);
                }))
                // Marquer PROCESSING — canTransitionTo() vérifie la validité avant l'update
                .flatMap(o -> {
                    if (!o.status().canTransitionTo(OrderStatus.PROCESSING)) {
                        log.info("Skipping PROCESSING update: invalid transition from "
                                + o.status() + " for orderId=" + o.orderId());
                        return Mono.just(o);
                    }
                    return orderRepository.updateStatus(o.orderId(), OrderStatus.PROCESSING)
                            .thenReturn(o);
                })
                // Déléguer à la stratégie
                .flatMap(o -> strategyFactory.getStrategy(o.type()).process(o))
                // Persister le statut final (COMPLETED ou FAILED)
                .flatMap(result -> {
                    if (!OrderStatus.PROCESSING.canTransitionTo(result.status())) {
                        log.info("Skipping final update: invalid transition from PROCESSING to "
                                + result.status() + " for orderId=" + order.orderId());
                        return Mono.just(result);
                    }
                    return orderRepository.updateStatus(order.orderId(), result.status())
                            .thenReturn(result)
                            .onErrorResume(e -> {
                                // Persistance du statut non bloquante — le message est traité
                                log.info("Failed to persist final status orderId="
                                        + order.orderId() + " cause=" + e.getMessage());
                                return Mono.just(result);
                            });
                })
                .doOnSuccess(result ->
                        log.info("Order processing done orderId={} status={}"
                        )
                );
    }
}
