package com.company.order.application;

import com.company.order.application.port.out.OrderRepositoryPort;
import com.company.order.application.service.GetOrderService;
import com.company.order.domain.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("GetOrderService — Partie 2")
class GetOrderServiceTest {

    @Mock private OrderRepositoryPort orderRepository;

    private GetOrderService service;

    private final PhysicalOrder sampleOrder = new PhysicalOrder(
            "order-001", "cust-1",
            Money.of(150.0, "EUR"), OrderStatus.PENDING,
            Instant.now(), "corr-001",
            "1 rue de la Paix", "Paris", "France"
    );

    @BeforeEach
    void setUp() {
        service = new GetOrderService(orderRepository);
    }

    @Test
    @DisplayName("getById : retourne l'order si trouvé")
    void getByIdFound() {
        when(orderRepository.findById("order-001")).thenReturn(Mono.just(sampleOrder));

        StepVerifier.create(service.getById("order-001"))
                .assertNext(o -> {
                    assertThat(o.orderId()).isEqualTo("order-001");
                    assertThat(o.customerId()).isEqualTo("cust-1");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("getById : retourne Mono.empty() si non trouvé")
    void getByIdNotFound() {
        when(orderRepository.findById("unknown")).thenReturn(Mono.empty());

        StepVerifier.create(service.getById("unknown"))
                .verifyComplete();
    }

    @Test
    @DisplayName("getByCustomerId : retourne les commandes du client")
    void getByCustomerIdReturnsOrders() {
        PhysicalOrder order2 = new PhysicalOrder(
                "order-002", "cust-1",
                Money.of(200.0, "EUR"), OrderStatus.COMPLETED,
                Instant.now(), "corr-002",
                "2 avenue de l'Opéra", "Paris", "France"
        );

        when(orderRepository.findByCustomerId("cust-1"))
                .thenReturn(Flux.fromIterable(List.of(sampleOrder, order2)));

        StepVerifier.create(service.getByCustomerId("cust-1"))
                .expectNextCount(2)
                .verifyComplete();
    }

    @Test
    @DisplayName("getByCustomerId : retourne Flux vide si aucune commande")
    void getByCustomerIdEmpty() {
        when(orderRepository.findByCustomerId("cust-unknown")).thenReturn(Flux.empty());

        StepVerifier.create(service.getByCustomerId("cust-unknown"))
                .verifyComplete();
    }
}
