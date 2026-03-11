package com.company.order.infrastructure.persistence;

import com.company.order.domain.model.OrderStatus;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;

/**
 * REPOSITORY Spring Data R2DBC — requêtes dérivées pour OrderEntity.
 * Strictement dans infrastructure/persistence, jamais vu du domaine.
 */
public interface SpringDataOrderRepository
        extends ReactiveCrudRepository<OrderEntity, String> {

    Flux<OrderEntity> findByCustomerId(String customerId);

    Flux<OrderEntity> findByStatus(OrderStatus status);
}
