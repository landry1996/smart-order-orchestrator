package com.company.order.infrastructure.kafka;

import com.company.order.application.port.in.ProcessOrderUseCase;
import com.company.order.domain.event.OrderCreatedEvent;
import com.company.order.domain.exception.PermanentException;
import com.company.order.domain.exception.TransientException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * ADAPTER INBOUND — Consumer Kafka qui orchestre le traitement des commandes.
 * Flux :
 *   1. Reçoit OrderCreatedEvent depuis order.created
 *   2. Délègue le traitement via ProcessOrderUseCase (Input Port)
 *   3. ProcessOrderService sélectionne et exécute la stratégie adaptée
 */
@Component
public class OrderCreatedConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderCreatedConsumer.class);

    private final ProcessOrderUseCase processOrderUseCase;

    public OrderCreatedConsumer(ProcessOrderUseCase processOrderUseCase) {
        this.processOrderUseCase = processOrderUseCase;
    }


    /**
     * Retry exponentiel via @RetryableTopic :
     *   - attempts = 4 : 1 essai initial + 3 retries
     *   - delay = 1000ms, multiplier = 2 → 1s, 2s, 4s
     *   - include : retry seulement pour erreurs TRANSITOIRES
     *   - exclude : PermanentException → DLQ directement
     */
    @RetryableTopic(
            attempts = "4",
            backoff = @Backoff(delay = 1000, multiplier = 2),
            include = {TransientException.class},
            exclude = {PermanentException.class},
            dltTopicSuffix = ".DLT",
            autoCreateTopics = "true"
    )
    @KafkaListener(
            topics = "${app.topics.order-created}",
            groupId = "${spring.kafka.consumer.group-id}"
    )
    public void onOrderCreated(
            @Payload OrderCreatedEvent event,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset,
            @Header(value = KafkaHeaders.DELIVERY_ATTEMPT, required = false) Integer attempt
    ) {
        // Propagation du correlationId dans les logs MDC
        MDC.put("correlationId", event.correlationId());

        int currentAttempt = attempt != null ? attempt : 1;

        log.info("Received OrderCreatedEvent orderId={} type={} partition={} offset={} attempt={}/4",
                event.orderId(),
                event.order().type(),
                partition,
                offset,
                currentAttempt
        );

        try {
            processOrderUseCase
                    .process(event.order())
                    .block(Duration.ofSeconds(30)); // timeout max par commande

            log.info("Order processed successfully orderId={}", event.orderId());

        } finally {
            MDC.remove("correlationId");
        }
    }
}
