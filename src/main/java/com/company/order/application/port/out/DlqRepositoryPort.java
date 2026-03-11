package com.company.order.application.port.out;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * OUTPUT PORT — Persistance de l'audit trail Dead Letter Queue.
 *
 * Partie 2 : remplace le TODO du DlqConsumer ("dlqRepository.save(...)").
 * Implémenté par : R2dbcDlqRepository (infrastructure/persistence).
 *
 * Chaque message tombé en DLT est sauvegardé avec :
 *   - le payload original
 *   - l'exception qui a causé l'échec
 *   - l'offset Kafka source
 *   - le statut (PENDING → REPLAYED ou IGNORED)
 */
public interface DlqRepositoryPort {

    /** Persiste un nouveau record DLQ. */
    Mono<DlqRecord> save(DlqRecord record);

    /** Charge un record par l'orderId de la commande échouée. */
    Mono<DlqRecord> findByOrderId(String orderId);

    /** Liste tous les records en attente de replay. */
    Flux<DlqRecord> findAllPending();

    /** Marque un record comme rejoué après intervention manuelle. */
    Mono<Void> markReplayed(String orderId);

    /** Marque un record comme ignoré (bug non corrigeable). */
    Mono<Void> markIgnored(String orderId);

    // ── Value Object interne au port ──────────────────────────────────────────

    /**
     * Représentation d'un message DLQ persisté.
     * Record immuable — pas de dépendance Spring, pas d'annotation JPA.
     */
    record DlqRecord(
            String  orderId,
            String  correlationId,
            String  originalTopic,
            Long    originalOffset,
            String  exceptionClass,
            String  exceptionMessage,
            String  rawPayload,
            java.time.Instant arrivedAt,
            DlqStatus status
    ) {
        public static DlqRecord of(
                String orderId, String correlationId,
                String topic, Long offset,
                String exClass, String exMessage,
                String payload) {
            return new DlqRecord(
                    orderId, correlationId,
                    topic, offset,
                    exClass, exMessage,
                    payload, java.time.Instant.now(),
                    DlqStatus.PENDING
            );
        }
    }

    enum DlqStatus { PENDING, REPLAYED, IGNORED }
}
