package com.company.order.application.port.in;

import com.company.order.domain.model.Order;
import com.company.order.domain.model.OrderResult;
import reactor.core.publisher.Mono;

/**
 * INPUT PORT — Contrat d'entrée pour le traitement asynchrone d'une commande.
 * Cette interface est le point d'entrée pour le traitement effectif de la commande
 * (paiement, stock, activation…), déclenché par le consumer Kafka.
 * Elle est :
 *   - Implémentée par : ProcessOrderService (application layer)
 *   - Appelée par     : OrderCreatedConsumer (infrastructure/kafka layer)
 */
public interface ProcessOrderUseCase {

    /**
     * Traite une commande de bout en bout selon son type.
     *
     * @param order la commande à traiter
     * @return Mono<OrderResult> — résultat du traitement (COMPLETED ou FAILED)
     */
    Mono<OrderResult> process(Order order);
}
