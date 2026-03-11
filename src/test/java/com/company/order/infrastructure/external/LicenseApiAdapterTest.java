package com.company.order.infrastructure.external;

import com.company.order.application.port.out.LicensePort.LicenseResult;
import com.company.order.domain.exception.PermanentException;
import com.company.order.domain.exception.TransientException;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.test.StepVerifier;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Tests unitaires de LicenseApiAdapter avec MockWebServer.
 * Pas de contexte Spring — on instancie l'adapter directement.
 * Les annotations @CircuitBreaker/@Retry ne sont PAS actives ici (pas d'AOP).
 * On teste exclusivement la logique de mapping HTTP et de qualification des erreurs.
 */
@DisplayName("LicenseApiAdapter — tests unitaires HTTP")
class LicenseApiAdapterTest {

    private MockWebServer mockWebServer;
    private LicenseApiAdapter adapter;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() throws IOException {
        mockWebServer = new MockWebServer();
        mockWebServer.start();

        WebClient webClient = WebClient.builder()
                .baseUrl(mockWebServer.url("/").toString())
                .build();
        adapter = new LicenseApiAdapter(webClient);
    }

    @AfterEach
    void tearDown() throws IOException {
        mockWebServer.shutdown();
    }

    // ── Cas nominal ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("200 OK → LicenseResult avec activationId et licenseKeys")
    void successResponse() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "activationId", "act-001",
                "licenseKeys", List.of("KEY-A", "KEY-B", "KEY-C")
        ));
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .setBody(body));

        StepVerifier.create(adapter.activate("PROD-KEY-XYZ", 3))
                .assertNext(result -> {
                    org.assertj.core.api.Assertions.assertThat(result.activationId()).isEqualTo("act-001");
                    org.assertj.core.api.Assertions.assertThat(result.licenseKeys()).containsExactly("KEY-A", "KEY-B", "KEY-C");
                })
                .verifyComplete();
    }

    // ── Erreurs 4xx → PermanentException ─────────────────────────────────────

    @Test
    @DisplayName("404 Not Found → PermanentException")
    void notFoundReturnsPermanentException() {
        mockWebServer.enqueue(new MockResponse().setResponseCode(404));

        StepVerifier.create(adapter.activate("PROD-UNKNOWN", 1))
                .expectError(PermanentException.class)
                .verify();
    }

    @Test
    @DisplayName("400 Bad Request → PermanentException")
    void badRequestReturnsPermanentException() {
        mockWebServer.enqueue(new MockResponse().setResponseCode(400));

        StepVerifier.create(adapter.activate("INVALID-KEY", 0))
                .expectError(PermanentException.class)
                .verify();
    }

    // ── Erreurs 5xx → TransientException ─────────────────────────────────────

    @Test
    @DisplayName("500 Internal Server Error → TransientException")
    void serverErrorReturnsTransientException() {
        mockWebServer.enqueue(new MockResponse().setResponseCode(500));

        StepVerifier.create(adapter.activate("PROD-KEY", 1))
                .expectError(TransientException.class)
                .verify();
    }

    @Test
    @DisplayName("503 Service Unavailable → TransientException")
    void serviceUnavailableReturnsTransientException() {
        mockWebServer.enqueue(new MockResponse().setResponseCode(503));

        StepVerifier.create(adapter.activate("PROD-KEY", 1))
                .expectError(TransientException.class)
                .verify();
    }
}
