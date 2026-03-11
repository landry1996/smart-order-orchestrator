package com.company.order.infrastructure.kafka;

import com.company.order.domain.event.*;
import com.company.order.application.port.out.EventPublisherPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * ADAPTER OUTBOUND — Implémente EventPublisherPort avec Kafka.
 * Le domaine appelle eventPublisher.publish(event).
 * Il ne sait PAS que c'est Kafka derrière.
 */
@Component
public class KafkaEventPublisher implements EventPublisherPort {

    private static final Logger log = LoggerFactory.getLogger(KafkaEventPublisher.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public KafkaEventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @Value("${app.topics.order-created}")
    private String ORDER_CREATED;

    @Value("${app.topics.order-completed}")
    private String ORDER_COMPLETED ;

    @Value("${app.topics.order-failed}")
    private String ORDER_FAILED ;

    @Value("${app.topics.order-dlt}")
    private String ORDER_DLT;

    @Override
    public Mono<Void> publish(OrderEvent event) {
        String topic = resolveTopic(event);
        String key   = event.orderId(); // Même key → même partition → ordre garanti par orderId

        return Mono.fromFuture(() ->
                kafkaTemplate.send(topic, key, event)
                        .thenApply(result -> {
                            log.info(
                                    "Event published topic={} eventId={} orderId={} occurredAt={} partition={} offset={}",
                                    topic, event.eventId(), key, event.occurredAt(),
                                    result.getRecordMetadata().partition(),
                                    result.getRecordMetadata().offset()
                            );
                            return (Void) null;
                        })
        );
    }

    /**
     * Résolution du topic selon le type d'événement.
     */
    private String resolveTopic(OrderEvent event) {
        if (event instanceof OrderCreatedEvent)   return ORDER_CREATED;
        if (event instanceof OrderCompletedEvent) return ORDER_COMPLETED;
        if (event instanceof OrderFailedEvent)    return ORDER_FAILED;
        throw new IllegalArgumentException("Unknown event type: " + event.getClass().getSimpleName());
    }
}
