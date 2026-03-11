package com.company.order.infrastructure.persistence;

import com.company.order.application.port.out.OrderRepositoryPort;
import com.company.order.domain.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;

/**
 * ADAPTER OUTBOUND — Implémente OrderRepositoryPort avec R2DBC.
 * Responsabilité unique : mapping domaine ↔ SQL.
 *   Order (sealed, immuable) → OrderEntity (mutable, @Table)
 *   OrderEntity              → Order via switch exhaustif
 * L'application appelle OrderRepositoryPort sans jamais connaître
 * R2DBC, Spring Data, ni le schéma SQL.
 */
@Component
public class R2dbcOrderRepository implements OrderRepositoryPort {

    private static final Logger log = LoggerFactory.getLogger(R2dbcOrderRepository.class);

    private final SpringDataOrderRepository springRepo;
    private final DatabaseClient            dbClient;

    public R2dbcOrderRepository(SpringDataOrderRepository springRepo, DatabaseClient dbClient) {
        this.springRepo = springRepo;
        this.dbClient = dbClient;
    }

    @Override
    public Mono<Order> save(Order order) {
        return springRepo.save(toEntity(order))
                .map(this::toDomain)
                .doOnSuccess(o -> log.debug("Order saved orderId={}", o.orderId()));
    }

    @Override
    public Mono<Order> findById(String orderId) {
        return springRepo.findById(orderId).map(this::toDomain);
    }

    @Override
    public Mono<Boolean> existsById(String orderId) {
        return springRepo.existsById(orderId);
    }

    @Override
    public Mono<Void> updateStatus(String orderId, OrderStatus newStatus) {
        return dbClient
                .sql("UPDATE orders SET status = :status WHERE order_id = :id")
                .bind("status", newStatus.name())
                .bind("id", orderId)
                .fetch().rowsUpdated()
                .doOnNext(rows -> log.debug("Updated orderId={} status={} rows={}", orderId, newStatus, rows))
                .then();
    }

    @Override
    public Flux<Order> findByCustomerId(String customerId) {
        return springRepo.findByCustomerId(customerId).map(this::toDomain);
    }

    // ── Mapping ───────────────────────────────────────────────────────────────

    private OrderEntity toEntity(Order order) {
        OrderEntity.Builder b = OrderEntity.builder()
                .orderId(order.orderId())
                .customerId(order.customerId())
                .amount(order.amount().amount())
                .currency(order.amount().currency())
                .status(order.status())
                .type(order.type())
                .createdAt(order.createdAt())
                .correlationId(order.correlationId());

        if (order instanceof PhysicalOrder p) {
            return b.shippingAddress(p.shippingAddress())
                    .shippingCity(p.shippingCity())
                    .shippingCountry(p.shippingCountry())
                    .build();
        } else if (order instanceof DigitalOrder d) {
            return b.productKey(d.productKey())
                    .licenseCount(d.licenseCount())
                    .build();
        } else if (order instanceof TopUpOrder t) {
            return b.accountId(t.accountId())
                    .build();
        }
        throw new IllegalArgumentException("Unknown order type: " + order.getClass().getSimpleName());
    }

    private Order toDomain(OrderEntity e) {
        Money   money = Money.of(e.getAmount().doubleValue(), e.getCurrency());
        Instant ts    = e.getCreatedAt() != null ? e.getCreatedAt() : Instant.now();

        return switch (e.getType()) {
            case PHYSICAL -> new PhysicalOrder(
                    e.getOrderId(), e.getCustomerId(), money, e.getStatus(), ts,
                    e.getCorrelationId(), e.getShippingAddress(), e.getShippingCity(), e.getShippingCountry()
            );
            case DIGITAL -> new DigitalOrder(
                    e.getOrderId(), e.getCustomerId(), money, e.getStatus(), ts,
                    e.getCorrelationId(), e.getProductKey(),
                    e.getLicenseCount() != null ? e.getLicenseCount() : 1
            );
            case TOPUP -> new TopUpOrder(
                    e.getOrderId(), e.getCustomerId(), money, e.getStatus(), ts,
                    e.getCorrelationId(), e.getAccountId()
            );
        };
    }
}
