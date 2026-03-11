package com.company.order.infrastructure.external;

import com.company.order.domain.exception.PermanentException;
import com.company.order.domain.exception.TransientException;
import com.company.order.domain.model.Money;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.test.StepVerifier;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests unitaires de CreditApiAdapter avec MockWebServer.
 * Pas de contexte Spring — instanciation directe.
 * Les annotations @CircuitBreaker/@Retry ne sont PAS actives ici.
 */
@DisplayName("CreditApiAdapter — tests unitaires HTTP")
class CreditApiAdapterTest {

    private MockWebServer mockWebServer;
    private CreditApiAdapter adapter;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() throws IOException {
        mockWebServer = new MockWebServer();
        mockWebServer.start();

        WebClient webClient = WebClient.builder()
                .baseUrl(mockWebServer.url("/").toString())
                .build();
        adapter = new CreditApiAdapter(webClient);
    }

    @AfterEach
    void tearDown() throws IOException {
        mockWebServer.shutdown();
    }

    // ── Cas nominal ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("200 OK → CreditResult avec transactionId et newBalance")
    void successResponse() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "transactionId", "tx-001",
                "newBalance", 150.00,
                "currency", "EUR"
        ));
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .setBody(body));

        StepVerifier.create(adapter.credit("ACC-001", Money.of(50.0, "EUR")))
                .assertNext(result -> {
                    assertThat(result.transactionId()).isEqualTo("tx-001");
                    assertThat(result.newBalance().amount()).isEqualByComparingTo(new BigDecimal("150.00"));
                    assertThat(result.newBalance().currency()).isEqualTo("EUR");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("L'URL de l'appel contient l'accountId")
    void requestUrlContainsAccountId() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "transactionId", "tx-002",
                "newBalance", 200.00,
                "currency", "EUR"
        ));
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .setBody(body));

        adapter.credit("ACC-XYZ", Money.of(100.0, "EUR")).block();

        RecordedRequest request = mockWebServer.takeRequest();
        assertThat(request.getPath()).contains("ACC-XYZ");
    }

    // ── Erreurs 4xx → PermanentException ─────────────────────────────────────

    @Test
    @DisplayName("404 Not Found → PermanentException")
    void notFoundReturnsPermanentException() {
        mockWebServer.enqueue(new MockResponse().setResponseCode(404));

        StepVerifier.create(adapter.credit("ACC-UNKNOWN", Money.of(100.0, "EUR")))
                .expectError(PermanentException.class)
                .verify();
    }

    @Test
    @DisplayName("403 Forbidden → PermanentException")
    void forbiddenReturnsPermanentException() {
        mockWebServer.enqueue(new MockResponse().setResponseCode(403));

        StepVerifier.create(adapter.credit("ACC-FROZEN", Money.of(100.0, "EUR")))
                .expectError(PermanentException.class)
                .verify();
    }

    // ── Erreurs 5xx → TransientException ─────────────────────────────────────

    @Test
    @DisplayName("500 Internal Server Error → TransientException")
    void serverErrorReturnsTransientException() {
        mockWebServer.enqueue(new MockResponse().setResponseCode(500));

        StepVerifier.create(adapter.credit("ACC-001", Money.of(50.0, "EUR")))
                .expectError(TransientException.class)
                .verify();
    }

    @Test
    @DisplayName("502 Bad Gateway → TransientException")
    void badGatewayReturnsTransientException() {
        mockWebServer.enqueue(new MockResponse().setResponseCode(502));

        StepVerifier.create(adapter.credit("ACC-001", Money.of(50.0, "EUR")))
                .expectError(TransientException.class)
                .verify();
    }
}
