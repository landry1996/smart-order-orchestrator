package com.company.order.infrastructure.external;

import com.company.order.domain.model.Order;
import com.company.order.application.port.out.InventoryPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * ADAPTER OUTBOUND — Implémentation MOCK du InventoryPort.
 */
@Component
@Profile("!prod")
public class MockInventoryAdapter implements InventoryPort {

    private static final Logger log = LoggerFactory.getLogger(MockInventoryAdapter.class);

    @Override
    public Mono<Void> reserve(Order order) {
        log.info("[MockInventory] Reserving stock orderId={}", order.orderId());

        return Mono.delay(Duration.ofMillis(50))
                .doOnNext(__ -> log.info("[MockInventory] Stock reserved orderId={}", order.orderId()))
                .then();
    }
}
