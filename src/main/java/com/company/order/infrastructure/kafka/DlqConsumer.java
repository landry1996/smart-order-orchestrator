package com.company.order.infrastructure.kafka;

import com.company.order.application.port.out.DlqRepositoryPort;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/**
 * ADAPTER INBOUND — Consumer de la Dead Letter Queue.
 * Responsabilités :
 *   1. Persister le message échoué (audit trail)
 *   2. Logger les métadonnées d'échec
 *   3. (Extensible) alerting, métriques
 * Le replay est exposé via DlqAdminController (endpoint admin séparé).
 */
@Component
public class DlqConsumer {

    private static final Logger log = LoggerFactory.getLogger(DlqConsumer.class);

    private final DlqRepositoryPort dlqRepository;
    private final ObjectMapper       objectMapper;

    public DlqConsumer(DlqRepositoryPort dlqRepository, ObjectMapper objectMapper) {
        this.dlqRepository = dlqRepository;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "${app.topics.order-dlt}", groupId = "${spring.kafka.consumer.group-id}-dlq")
    public void onDeadLetter(
            @Payload(required = false) byte[] rawBytes,
            @Header(value = KafkaHeaders.EXCEPTION_MESSAGE,  required = false) String exceptionMessage,
            @Header(value = KafkaHeaders.EXCEPTION_FQCN,     required = false) String exceptionClass,
            @Header(value = "kafka_original-topic",          required = false) String originalTopic,
            @Header(value = "kafka_original-offset",         required = false) Long   originalOffset,
            @Header(value = KafkaHeaders.RECEIVED_KEY,       required = false) String orderId,
            @Header(value = "correlationId",                 required = false) String correlationId
    ) {
        String payload = rawBytes != null ? new String(rawBytes) : "null";

        log.error("[DLQ] Message dead-lettered orderId={} topic={} offset={} exception={} message={}",
                orderId, originalTopic, originalOffset, exceptionClass, exceptionMessage);

        // Persistance via le port — pas de référence à R2DBC ici
        DlqRepositoryPort.DlqRecord record = DlqRepositoryPort.DlqRecord.of(
                orderId != null ? orderId : "UNKNOWN",
                correlationId,
                originalTopic,
                originalOffset,
                exceptionClass,
                exceptionMessage,
                payload
        );

        dlqRepository.save(record)
                .doOnSuccess(r -> log.info("[DLQ] Record persisted orderId={}", r.orderId()))
                .doOnError(e  -> log.error("[DLQ] Failed to persist record orderId={} cause={}", orderId, e.getMessage()))
                .onErrorResume(e -> reactor.core.publisher.Mono.empty()) // ne jamais faire planter le consumer DLQ
                .subscribe();
    }
}
