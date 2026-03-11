package com.company.order.infrastructure.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Configuration des topics Kafka.
 */
@Configuration
public class KafkaConfig {

    // ── Noms des topics (constantes publiques utilisées par producer/consumer) ──

    @Value("${app.topics.order-created}")
    private String ORDER_CREATED;

    @Value("${app.topics.order-completed}")
    private String ORDER_COMPLETED ;

    @Value("${app.topics.order-failed}")
    private String ORDER_FAILED ;

    @Value("${app.topics.order-dlt}")
    private String ORDER_DLT;

    // ── Création des topics ────────────────────────────────────────────────────

    @Bean
    public NewTopic orderCreatedTopic() {
        return TopicBuilder.name(ORDER_CREATED)
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic orderCompletedTopic() {
        return TopicBuilder.name(ORDER_COMPLETED)
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic orderFailedTopic() {
        return TopicBuilder.name(ORDER_FAILED)
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic orderDltTopic() {
        return TopicBuilder.name(ORDER_DLT)
                .partitions(1)
                .replicas(1)
                .build();
    }
}
