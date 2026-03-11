package com.company.order.infrastructure.persistence;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;

/**
 * REPOSITORY Spring Data R2DBC — requêtes dérivées pour DlqEntity.
 */
public interface SpringDataDlqRepository
        extends ReactiveCrudRepository<DlqEntity, String> {

    Flux<DlqEntity> findByStatus(String status);
}
