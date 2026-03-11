package com.company.order.application.port.in;

import com.company.order.application.command.CreateOrderCommand;
import com.company.order.domain.model.OrderResult;
import reactor.core.publisher.Mono;

/**
 * INPUT PORT — Contrat d'entrée pour la création d'une commande.
 * Cette interface définit ce que l'application ACCEPTE comme opération.
 * Elle est :
 *   - Implémentée par : CreateOrderService (application layer)
 *   - Appelée par     : OrderController (infrastructure layer)
 */
public interface CreateOrderUseCase {

    /**
     * Crée une commande et l'envoie en traitement asynchrone.
     *
     * @param command commande validée avec toutes les données nécessaires
     * @return Mono<OrderResult> — résultat accepté (202), traitement en cours
     */
    Mono<OrderResult> createOrder(CreateOrderCommand command);
}
