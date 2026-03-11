package com.company.order.application.port.out;

import com.company.order.domain.model.Order;
import reactor.core.publisher.Mono;

/**
 * OUTPUT PORT — Contrat pour la gestion des stocks.
 * Utilisé uniquement pour les commandes PHYSICAL.
 */
public interface InventoryPort {

    /**
     * Réserve les articles nécessaires à la commande.
     *
     * @throws com.company.order.domain.exception.PermanentException  si stock insuffisant
     * @throws com.company.order.domain.exception.TransientException si service indisponible
     */
    Mono<Void> reserve(Order order);
}
