package com.company.order.infrastructure.web;

import com.company.order.application.port.out.DlqRepositoryPort;
import com.company.order.application.port.out.DlqRepositoryPort.DlqRecord;
import com.company.order.application.port.out.DlqRepositoryPort.DlqStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;

import static org.mockito.Mockito.*;

@WebFluxTest(controllers = {DlqAdminController.class})
@DisplayName("DlqAdminController — WebFlux slice tests")
class DlqAdminControllerTest {

    @Autowired
    private WebTestClient webClient;

    @MockitoBean
    private DlqRepositoryPort dlqRepository;

    private static final String BASE_URL = "/api/v1/admin/dlq";

    private final DlqRecord sampleRecord = new DlqRecord(
            "order-001", "corr-001",
            "order.created", 42L,
            "TransientException", "Connection timeout",
            "{\"orderId\":\"order-001\"}",
            Instant.now(), DlqStatus.PENDING
    );

    // ── GET /api/v1/admin/dlq ─────────────────────────────────────────────────

    @Test
    @DisplayName("GET /admin/dlq → 200 OK avec liste des records PENDING")
    void getAllPendingReturnsList() {
        when(dlqRepository.findAllPending()).thenReturn(Flux.just(sampleRecord));

        webClient.get().uri(BASE_URL)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$[0].orderId").isEqualTo("order-001")
                .jsonPath("$[0].status").isEqualTo("PENDING");
    }

    @Test
    @DisplayName("GET /admin/dlq → 200 OK avec liste vide")
    void getAllPendingReturnsEmptyList() {
        when(dlqRepository.findAllPending()).thenReturn(Flux.empty());

        webClient.get().uri(BASE_URL)
                .exchange()
                .expectStatus().isOk()
                .expectBodyList(DlqRecord.class).hasSize(0);
    }

    // ── GET /api/v1/admin/dlq/{orderId} ───────────────────────────────────────

    @Test
    @DisplayName("GET /admin/dlq/{orderId} trouvé → 200 OK avec DlqRecord")
    void getByOrderIdFound() {
        when(dlqRepository.findByOrderId("order-001")).thenReturn(Mono.just(sampleRecord));

        webClient.get().uri(BASE_URL + "/order-001")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.orderId").isEqualTo("order-001")
                .jsonPath("$.exceptionClass").isEqualTo("TransientException");
    }

    @Test
    @DisplayName("GET /admin/dlq/{orderId} non trouvé → 404 Not Found")
    void getByOrderIdNotFound() {
        when(dlqRepository.findByOrderId("unknown")).thenReturn(Mono.empty());

        webClient.get().uri(BASE_URL + "/unknown")
                .exchange()
                .expectStatus().isNotFound();
    }

    // ── POST /api/v1/admin/dlq/{orderId}/replay ───────────────────────────────

    @Test
    @DisplayName("POST /admin/dlq/{orderId}/replay → 204 No Content")
    void markReplayedReturns204() {
        when(dlqRepository.markReplayed("order-001")).thenReturn(Mono.empty());

        webClient.post().uri(BASE_URL + "/order-001/replay")
                .exchange()
                .expectStatus().isNoContent();

        verify(dlqRepository).markReplayed("order-001");
    }

    // ── POST /api/v1/admin/dlq/{orderId}/ignore ───────────────────────────────

    @Test
    @DisplayName("POST /admin/dlq/{orderId}/ignore → 204 No Content")
    void markIgnoredReturns204() {
        when(dlqRepository.markIgnored("order-001")).thenReturn(Mono.empty());

        webClient.post().uri(BASE_URL + "/order-001/ignore")
                .exchange()
                .expectStatus().isNoContent();

        verify(dlqRepository).markIgnored("order-001");
    }
}
