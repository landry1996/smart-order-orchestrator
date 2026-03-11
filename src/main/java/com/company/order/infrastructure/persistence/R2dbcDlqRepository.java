package com.company.order.infrastructure.persistence;

import com.company.order.application.port.out.DlqRepositoryPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * ADAPTER OUTBOUND — Implémente DlqRepositoryPort avec R2DBC.
 * Partie 2 : persistance de l'audit trail DLQ.
 * Mapping DlqRecord (value object du port) ↔ DlqEntity (table SQL).
 * Note : DlqRecord est défini dans DlqRepositoryPort — il reste dans
 * la couche application. DlqEntity reste dans infrastructure.
 * Ce mapping est la seule classe qui connaît les deux.
 */
@Component
public class R2dbcDlqRepository implements DlqRepositoryPort {

    private static final Logger log = LoggerFactory.getLogger(R2dbcDlqRepository.class);

    private final SpringDataDlqRepository springRepo;

    public R2dbcDlqRepository(SpringDataDlqRepository springRepo) {
        this.springRepo = springRepo;
    }

    @Override
    public Mono<DlqRecord> save(DlqRecord record) {
        return springRepo.save(toEntity(record))
                .map(this::toDomain)
                .doOnSuccess(r -> log.info("DLQ record persisted orderId={}", r.orderId()));
    }

    @Override
    public Mono<DlqRecord> findByOrderId(String orderId) {
        return springRepo.findById(orderId).map(this::toDomain);
    }

    @Override
    public Flux<DlqRecord> findAllPending() {
        return springRepo.findByStatus(DlqStatus.PENDING.name()).map(this::toDomain);
    }

    @Override
    public Mono<Void> markReplayed(String orderId) {
        return updateStatus(orderId, DlqStatus.REPLAYED);
    }

    @Override
    public Mono<Void> markIgnored(String orderId) {
        return updateStatus(orderId, DlqStatus.IGNORED);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private Mono<Void> updateStatus(String orderId, DlqStatus status) {
        return springRepo.findById(orderId)
                .flatMap(e -> {
                    e.setStatus(status.name());
                    return springRepo.save(e);
                })
                .then();
    }

    // ── Mapping ───────────────────────────────────────────────────────────────

    private DlqEntity toEntity(DlqRecord r) {
        return DlqEntity.builder()
                .orderId(r.orderId())
                .correlationId(r.correlationId())
                .originalTopic(r.originalTopic())
                .originalOffset(r.originalOffset())
                .exceptionClass(r.exceptionClass())
                .exceptionMessage(r.exceptionMessage())
                .rawPayload(r.rawPayload())
                .arrivedAt(r.arrivedAt())
                .status(r.status().name())
                .build();
    }

    private DlqRecord toDomain(DlqEntity e) {
        return new DlqRecord(
                e.getOrderId(), e.getCorrelationId(),
                e.getOriginalTopic(), e.getOriginalOffset(),
                e.getExceptionClass(), e.getExceptionMessage(),
                e.getRawPayload(), e.getArrivedAt(),
                DlqStatus.valueOf(e.getStatus())
        );
    }
}
