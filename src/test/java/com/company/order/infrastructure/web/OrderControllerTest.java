package com.company.order.infrastructure.web;

import com.company.order.application.port.in.CreateOrderUseCase;
import com.company.order.application.port.in.GetOrderUseCase;
import com.company.order.domain.exception.OrderCreationException;
import com.company.order.domain.model.*;
import com.company.order.infrastructure.web.dto.CreateOrderRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@WebFluxTest(controllers = {OrderController.class})
@DisplayName("OrderController — WebFlux slice tests")
class OrderControllerTest {

    @Autowired
    private WebTestClient webClient;

    @MockitoBean private CreateOrderUseCase createOrderUseCase;
    @MockitoBean private GetOrderUseCase    getOrderUseCase;

    private static final String BASE_URL = "/api/v1/orders";

    private final PhysicalOrder sampleOrder = new PhysicalOrder(
            "order-001", "cust-123",
            Money.of(150.0, "EUR"), OrderStatus.PENDING,
            Instant.now(), "corr-001",
            "1 rue de la Paix", "Paris", "France"
    );

    // ── POST /api/v1/orders ───────────────────────────────────────────────────

    @Test
    @DisplayName("POST valide → 202 ACCEPTED avec OrderResponse")
    void createOrderReturns202() {
        when(createOrderUseCase.createOrder(any()))
                .thenReturn(Mono.just(OrderResult.accepted("order-001")));

        webClient.post().uri(BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {
                          "customerId": "cust-123",
                          "type": "PHYSICAL",
                          "amount": 150.0,
                          "currency": "EUR",
                          "shippingAddress": "1 rue de la Paix",
                          "shippingCity": "Paris",
                          "shippingCountry": "France"
                        }
                        """)
                .exchange()
                .expectStatus().isAccepted()
                .expectBody()
                .jsonPath("$.orderId").isEqualTo("order-001")
                .jsonPath("$.status").isEqualTo("PENDING");
    }

    @Test
    @DisplayName("POST avec customerId vide → 400 Bad Request")
    void createOrderWithBlankCustomerIdReturns400() {
        webClient.post().uri(BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {
                          "customerId": "",
                          "type": "PHYSICAL",
                          "amount": 100.0,
                          "currency": "EUR"
                        }
                        """)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    @DisplayName("POST avec montant négatif → 400 Bad Request")
    void createOrderWithNegativeAmountReturns400() {
        webClient.post().uri(BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {
                          "customerId": "cust-123",
                          "type": "PHYSICAL",
                          "amount": -1.0,
                          "currency": "EUR"
                        }
                        """)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    @DisplayName("POST lève OrderCreationException → 400 Bad Request")
    void createOrderValidationFailureReturns400() {
        when(createOrderUseCase.createOrder(any()))
                .thenReturn(Mono.error(new OrderCreationException("shippingAddress is required")));

        webClient.post().uri(BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {
                          "customerId": "cust-bad",
                          "type": "PHYSICAL",
                          "amount": 100.0,
                          "currency": "EUR"
                        }
                        """)
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.message").value(msg ->
                        org.assertj.core.api.Assertions.assertThat(msg.toString())
                                .contains("shippingAddress"));
    }

    // ── GET /api/v1/orders/{orderId} ──────────────────────────────────────────

    @Test
    @DisplayName("GET /{orderId} trouvé → 200 OK avec OrderResponse")
    void getOrderByIdFound() {
        when(getOrderUseCase.getById("order-001")).thenReturn(Mono.just(sampleOrder));

        webClient.get().uri(BASE_URL + "/order-001")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.orderId").isEqualTo("order-001")
                .jsonPath("$.customerId").isEqualTo("cust-123")
                .jsonPath("$.type").isEqualTo("PHYSICAL");
    }

    @Test
    @DisplayName("GET /{orderId} non trouvé → 404 Not Found")
    void getOrderByIdNotFound() {
        when(getOrderUseCase.getById("unknown")).thenReturn(Mono.empty());

        webClient.get().uri(BASE_URL + "/unknown")
                .exchange()
                .expectStatus().isNotFound();
    }

    // ── GET /api/v1/orders?customerId=... ─────────────────────────────────────

    @Test
    @DisplayName("GET ?customerId=cust-123 → 200 OK avec liste d'orders")
    void getOrdersByCustomerId() {
        when(getOrderUseCase.getByCustomerId("cust-123"))
                .thenReturn(Flux.just(sampleOrder));

        webClient.get().uri(BASE_URL + "?customerId=cust-123")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$[0].orderId").isEqualTo("order-001");
    }

    @Test
    @DisplayName("GET sans customerId → 400 Bad Request")
    void getOrdersWithoutCustomerIdReturns400() {
        webClient.get().uri(BASE_URL)
                .exchange()
                .expectStatus().isBadRequest();
    }

    // ── GET /api/v1/orders/health ─────────────────────────────────────────────

    @Test
    @DisplayName("GET /health → 200 OK")
    void healthEndpointReturns200() {
        webClient.get().uri(BASE_URL + "/health")
                .exchange()
                .expectStatus().isOk();
    }
}
