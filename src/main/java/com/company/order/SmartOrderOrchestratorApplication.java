package com.company.order;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.annotation.EnableKafka;

/**
 * Point d'entrée du microservice Smart Order Orchestrator.
 *
 * Architecture : Hexagonale (Ports & Adapters)
 * Stack        : Java 17 · Spring Boot 3 · WebFlux · Kafka
 *
 * Couches :
 *   domain/         → Logique métier pure (0 dépendance framework)
 *   application/    → Use cases + Stratégies (dépend uniquement du domaine)
 *   infrastructure/ → Adapters Web, Kafka, APIs externes (dépend de tout)
 */
@SpringBootApplication
@EnableKafka
public class SmartOrderOrchestratorApplication {

    public static void main(String[] args) {
        SpringApplication.run(SmartOrderOrchestratorApplication.class, args);
    }
}
