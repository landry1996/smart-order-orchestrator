package com.company.order.infrastructure.web;

import com.company.order.application.port.out.DlqRepositoryPort;
import com.company.order.application.port.out.DlqRepositoryPort.DlqRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * ADAPTER INBOUND — Endpoints d'administration de la Dead Letter Queue.
 * Expose les opérations de consultation et de rejeu définies dans DlqRepositoryPort :
 *   GET  /api/v1/admin/dlq                     → tous les records PENDING
 *   GET  /api/v1/admin/dlq/{orderId}            → un record par orderId
 *   POST /api/v1/admin/dlq/{orderId}/replay     → marquer REPLAYED (rejeu manuel)
 *   POST /api/v1/admin/dlq/{orderId}/ignore     → marquer IGNORED (abandon définitif)
 * Séparation des responsabilités : ce controller ne connaît que DlqRepositoryPort,
 * jamais R2DBC, SpringDataDlqRepository ni DlqEntity.
 */
@RestController
@RequestMapping("/api/v1/admin/dlq")
public class DlqAdminController {

    private static final Logger log = LoggerFactory.getLogger(DlqAdminController.class);

    private final DlqRepositoryPort dlqRepository;

    public DlqAdminController(DlqRepositoryPort dlqRepository) {
        this.dlqRepository = dlqRepository;
    }

    /**
     * Liste tous les messages DLQ en attente de rejeu.
     * GET /api/v1/admin/dlq
     */
    @GetMapping
    public Flux<DlqRecord> getAllPending() {
        log.info("GET /admin/dlq — listing all PENDING records");
        return dlqRepository.findAllPending();
    }

    /**
     * Récupère un record DLQ par l'identifiant de la commande échouée.
     * GET /api/v1/admin/dlq/{orderId}
     */
    @GetMapping("/{orderId}")
    public Mono<DlqRecord> getByOrderId(@PathVariable String orderId) {
        log.info("GET /admin/dlq/{} — fetching DLQ record", orderId);
        return dlqRepository.findByOrderId(orderId)
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "DLQ record not found for orderId: " + orderId)));
    }

    /**
     * Marque un record comme REPLAYED après intervention manuelle réussie.
     * POST /api/v1/admin/dlq/{orderId}/replay
     */
    @PostMapping("/{orderId}/replay")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> markReplayed(@PathVariable String orderId) {
        log.info("POST /admin/dlq/{}/replay — marking as REPLAYED", orderId);
        return dlqRepository.markReplayed(orderId);
    }

    /**
     * Marque un record comme IGNORED (bug non corrigeable, abandon définitif).
     * POST /api/v1/admin/dlq/{orderId}/ignore
     */
    @PostMapping("/{orderId}/ignore")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> markIgnored(@PathVariable String orderId) {
        log.info("POST /admin/dlq/{}/ignore — marking as IGNORED", orderId);
        return dlqRepository.markIgnored(orderId);
    }
}
