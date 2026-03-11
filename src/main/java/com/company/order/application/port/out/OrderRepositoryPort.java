package com.company.order.application.port.out;

import com.company.order.domain.model.Order;
import com.company.order.domain.model.OrderStatus;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * OUTPUT PORT — Persistance des commandes (audit trail).
 * permet à l'application de persister l'état des commandes
 * sans connaître R2DBC, PostgreSQL, ni aucun détail de stockage.
 * Implémenté par : R2dbcOrderRepository (infrastructure/persistence).
 * Règle stricte : toutes les méthodes travaillent avec des types
 * du DOMAINE (Order, OrderStatus) — jamais d'entités JPA/R2DBC ici.
 */
public interface OrderRepositoryPort {

    /**
     * Persiste une nouvelle commande.
     * Utilisé par CreateOrderService après validation.
     */
    Mono<Order> save(Order order);

    /**
     * Charge une commande par son identifiant.
     * Retourne Mono.empty() si inconnue (pas d'exception).
     */
    Mono<Order> findById(String orderId);

    /**
     * Vérifie l'existence d'une commande.
     */
    Mono<Boolean> existsById(String orderId);

    /**
     * Met à jour le statut d'une commande existante.
     * Utilisé par les stratégies pour marquer PROCESSING → COMPLETED/FAILED.
     */
    Mono<Void> updateStatus(String orderId, OrderStatus newStatus);

    /**
     * Charge toutes les commandes d'un client (usage admin/query).
     */
    Flux<Order> findByCustomerId(String customerId);
}
