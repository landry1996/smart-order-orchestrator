package com.company.order.application.strategy;

import com.company.order.domain.model.Order;
import com.company.order.domain.model.OrderResult;
import com.company.order.domain.model.OrderType;
import reactor.core.publisher.Mono;

/**
 * STRATEGY PATTERN — Contrat commun pour tous les workflows de traitement.
 */
public interface OrderProcessingStrategy {

    /**
     * Traite une commande de bout en bout.
     *
     * @param order la commande à traiter
     * @return Mono<OrderResult> — résultat asynchrone
     */
    Mono<OrderResult> process(Order order);

    /**
     * Type de commande supporté par cette stratégie.
     * Utilisé par la Factory pour la sélection.
     */
    OrderType supportedType();
}
