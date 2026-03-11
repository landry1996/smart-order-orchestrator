package com.company.order.application.port.in;

import com.company.order.domain.model.Order;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * INPUT PORT — Consultation d'une commande.
 *
 * Partie 2 : expose une lecture via OrderController GET.
 * Implémenté par : GetOrderService (application/service).
 * Appelé par     : OrderController (infrastructure/web).
 *
 * Séparé de CreateOrderUseCase selon le principe de ségrégation
 * des interfaces (ISP) : lecture et écriture sont des préoccupations
 * distinctes qui peuvent évoluer indépendamment.
 */
public interface GetOrderUseCase {

    /** Retourne une commande par id. Mono.empty() si introuvable. */
    Mono<Order> getById(String orderId);

    /** Retourne toutes les commandes d'un client. */
    Flux<Order> getByCustomerId(String customerId);
}
