package com.company.order.application.port.out;

import com.company.order.domain.event.OrderEvent;
import reactor.core.publisher.Mono;

/**
 * OUTPUT PORT — Contrat pour la publication d'événements.
 * La couche application publie des événements MÉTIER.
 * Elle ne sait PAS que c'est Kafka derrière — ça pourrait être
 * RabbitMQ, SQS, ou même un simple logger en test.
 */
public interface EventPublisherPort {

    /**
     * Publie un événement domaine vers l'infrastructure de messaging.
     */
    Mono<Void> publish(OrderEvent event);
}
