package com.company.order.infrastructure.persistence;

import com.company.order.application.port.out.OrderRepositoryPort;
import com.company.order.domain.model.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import reactor.test.StepVerifier;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests d'intégration R2DBC avec H2 en mémoire.
 * Le profil "test" charge application-test.yml :
 *   r2dbc:h2:mem:///testdb + schema.sql auto-exécuté.
 * On teste OrderRepositoryPort (port) — jamais SpringDataOrderRepository directement.
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("R2dbcOrderRepository — tests d'intégration R2DBC")
class R2dbcOrderRepositoryTest {

    @Autowired
    private OrderRepositoryPort orderRepository;

    // ── save + findById ───────────────────────────────────────────────────────

    @Test
    @DisplayName("save() puis findById() retourne l'order persisté")
    void saveAndFindById() {
        PhysicalOrder order = new PhysicalOrder(
                "r2dbc-test-001", "cust-r2dbc",
                Money.of(99.0, "EUR"), OrderStatus.PENDING,
                Instant.now(), "corr-r2dbc-001",
                "42 Rue des Tests", "Lyon", "France"
        );

        StepVerifier.create(
                orderRepository.save(order).flatMap(saved -> orderRepository.findById(saved.orderId()))
        )
                .assertNext(found -> {
                    assertThat(found.orderId()).isEqualTo("r2dbc-test-001");
                    assertThat(found.customerId()).isEqualTo("cust-r2dbc");
                    assertThat(found.status()).isEqualTo(OrderStatus.PENDING);
                    assertThat(found.type()).isEqualTo(OrderType.PHYSICAL);
                    assertThat(found).isInstanceOf(PhysicalOrder.class);
                    PhysicalOrder p = (PhysicalOrder) found;
                    assertThat(p.shippingCity()).isEqualTo("Lyon");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("findById() retourne Mono.empty() pour un orderId inconnu")
    void findByIdUnknownReturnsEmpty() {
        StepVerifier.create(orderRepository.findById("non-existent-order-id"))
                .verifyComplete();
    }

    // ── existsById ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("existsById() retourne true après sauvegarde")
    void existsByIdTrue() {
        PhysicalOrder order = new PhysicalOrder(
                "r2dbc-exists-001", "cust-exists",
                Money.of(10.0, "EUR"), OrderStatus.PENDING,
                Instant.now(), "corr-exists-001",
                "Addr", "City", "Country"
        );

        StepVerifier.create(
                orderRepository.save(order).then(orderRepository.existsById("r2dbc-exists-001"))
        )
                .expectNext(true)
                .verifyComplete();
    }

    @Test
    @DisplayName("existsById() retourne false pour un orderId inconnu")
    void existsByIdFalse() {
        StepVerifier.create(orderRepository.existsById("r2dbc-does-not-exist"))
                .expectNext(false)
                .verifyComplete();
    }

    // ── updateStatus ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("updateStatus() change le statut en base")
    void updateStatus() {
        PhysicalOrder order = new PhysicalOrder(
                "r2dbc-update-001", "cust-update",
                Money.of(50.0, "EUR"), OrderStatus.PENDING,
                Instant.now(), "corr-update-001",
                "Addr", "City", "Country"
        );

        StepVerifier.create(
                orderRepository.save(order)
                        .then(orderRepository.updateStatus("r2dbc-update-001", OrderStatus.PROCESSING))
                        .then(orderRepository.findById("r2dbc-update-001"))
        )
                .assertNext(found -> assertThat(found.status()).isEqualTo(OrderStatus.PROCESSING))
                .verifyComplete();
    }

    // ── findByCustomerId ──────────────────────────────────────────────────────

    @Test
    @DisplayName("findByCustomerId() retourne toutes les commandes du client")
    void findByCustomerId() {
        String customerId = "cust-multi-" + System.currentTimeMillis();
        PhysicalOrder o1 = new PhysicalOrder(
                "r2dbc-multi-001-" + System.currentTimeMillis(), customerId,
                Money.of(100.0, "EUR"), OrderStatus.PENDING,
                Instant.now(), "corr-m1", "Addr1", "City1", "Country"
        );
        PhysicalOrder o2 = new PhysicalOrder(
                "r2dbc-multi-002-" + System.currentTimeMillis(), customerId,
                Money.of(200.0, "EUR"), OrderStatus.COMPLETED,
                Instant.now(), "corr-m2", "Addr2", "City2", "Country"
        );

        StepVerifier.create(
                orderRepository.save(o1)
                        .then(orderRepository.save(o2))
                        .thenMany(orderRepository.findByCustomerId(customerId))
        )
                .expectNextCount(2)
                .verifyComplete();
    }

    // ── DIGITAL save ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("save() d'une DigitalOrder préserve productKey et licenseCount")
    void saveDigitalOrder() {
        DigitalOrder order = new DigitalOrder(
                "r2dbc-digital-001", "cust-digital",
                Money.of(49.0, "EUR"), OrderStatus.PENDING,
                Instant.now(), "corr-digital-001",
                "PROD-KEY-TEST", 5
        );

        StepVerifier.create(
                orderRepository.save(order).flatMap(s -> orderRepository.findById(s.orderId()))
        )
                .assertNext(found -> {
                    assertThat(found).isInstanceOf(DigitalOrder.class);
                    DigitalOrder d = (DigitalOrder) found;
                    assertThat(d.productKey()).isEqualTo("PROD-KEY-TEST");
                    assertThat(d.licenseCount()).isEqualTo(5);
                })
                .verifyComplete();
    }
}
