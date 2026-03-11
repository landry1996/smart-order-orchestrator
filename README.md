# Smart Order Orchestrator — Partie 2

> Microservice d'orchestration de commandes en **Architecture Hexagonale**, construit avec Spring Boot 3.2, WebFlux et Apache Kafka.

![Java](https://img.shields.io/badge/Java-17-blue)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.0-brightgreen)
![Kafka](https://img.shields.io/badge/Apache%20Kafka-KRaft-orange)
![R2DBC](https://img.shields.io/badge/R2DBC-H2%20%2F%20PostgreSQL-lightgrey)
![Resilience4j](https://img.shields.io/badge/Resilience4j-2.1.0-yellow)
![Tests](https://img.shields.io/badge/Tests-JUnit5%20%2B%20Cucumber-success)

---

## Table des matieres

- [Stack technique](#stack-technique)
- [Demarrage rapide](#demarrage-rapide)
- [Architecture](#architecture)
- [Profils Spring](#profils-spring--dev-vs-prod)
- [Types de commandes](#types-de-commandes)
- [Resilience](#resilience--retry--circuit-breaker--dlq)
- [Exemples de requetes](#exemples-de-requetes)
- [Tests](#lancer-les-tests)
- [Schema de base de donnees](#schema-de-base-de-donnees)
- [Topics Kafka](#topics-kafka)
- [Regles d'architecture](#regles-darchitecture)
- [Prochaines evolutions](#prochaines-evolutions)

---

## Stack technique

| Composant    | Technologie                                           |
|--------------|-------------------------------------------------------|
| Langage      | Java 17 (Sealed classes, Records, instanceof binding) |
| Framework    | Spring Boot 3.2.0                                     |
| Reactivite   | Spring WebFlux (Netty)                                |
| Messaging    | Apache Kafka + `@RetryableTopic`                      |
| Persistance  | Spring Data R2DBC — H2 (dev) / PostgreSQL (prod)     |
| Resilience   | Resilience4j — Circuit Breaker + Retry                |
| Tests        | JUnit 5, Mockito, Reactor StepVerifier, Cucumber BDD  |
| Observabilite| Micrometer + Prometheus + MDC (correlationId)         |

---

## Demarrage rapide

### Prerequis

- Java 17+
- Maven 3.8+
- Docker & Docker Compose

### Lancer en mode developpement (tout en mock)

```bash
# 1. Demarrer Kafka (mode KRaft, sans ZooKeeper)
docker-compose up -d

# 2. Demarrer l'application
./mvnw spring-boot:run
```

- **API REST** : http://localhost:8080
- **Kafka UI** : http://localhost:8090
- **Actuator** : http://localhost:8080/actuator/health

> Le profil `dev` est actif par defaut. Aucune API externe n'est necessaire —
> tous les services (paiement, stock, licence, credit) sont simules en memoire.

---

## Architecture

Le projet suit l'**Architecture Hexagonale** (Ports & Adapters) :

```
com.company.order
├── domain/               ← 0 dependance framework
│   ├── model/            ← Order (sealed), Money (record), OrderStatus, OrderType
│   ├── event/            ← OrderCreatedEvent, OrderCompletedEvent, OrderFailedEvent (records)
│   └── exception/        ← TransientException, PermanentException, OrderCreationException
│
├── application/          ← Use Cases + Strategies (zero infrastructure)
│   ├── command/          ← CreateOrderCommand (record avec validation)
│   ├── validator/        ← OrderValidator (regles metier par type)
│   ├── port/
│   │   ├── in/           ← CreateOrderUseCase, ProcessOrderUseCase, GetOrderUseCase
│   │   └── out/          ← OrderRepositoryPort, EventPublisherPort, DlqRepositoryPort
│   │                        PaymentPort, InventoryPort, LicensePort, CreditPort
│   ├── service/          ← CreateOrderService, ProcessOrderService, GetOrderService
│   └── strategy/         ← PhysicalOrderStrategy, DigitalOrderStrategy, TopUpOrderStrategy
│
└── infrastructure/       ← Adapters (implementent les ports)
    ├── web/              ← OrderController + DTOs (records)
    ├── kafka/            ← KafkaEventPublisher, OrderCreatedConsumer, DlqConsumer
    ├── persistence/      ← R2dbcOrderRepository, R2dbcDlqRepository, Entities
    ├── external/         ← Mocks (@Profile("!prod")) + vrais adapters (@Profile("prod"))
    └── config/           ← WebClientConfig, R2dbcConfig
```

### Flux de traitement d'une commande

```
HTTP POST /api/v1/orders
        │
        ▼
  OrderController          (infrastructure/web)
        │  CreateOrderCommand
        ▼
  CreateOrderService       (application/service)
        │  1. Validation metier
        │  2. Idempotence check
        │  3. Persistance R2DBC
        │  4. Publication Kafka
        ▼
  order.created (topic)
        │
        ▼
  OrderCreatedConsumer     (infrastructure/kafka)
        │  @RetryableTopic (4 attempts, backoff exponentiel)
        ▼
  ProcessOrderService      (application/service)
        │  PENDING → PROCESSING
        ▼
  OrderStrategyFactory     (application/strategy)
        │  selection de la strategie selon OrderType
        ▼
  [Physical|Digital|TopUp]OrderStrategy
        │  appels aux ports externes
        │  PROCESSING → COMPLETED ou FAILED
        ▼
  order.completed / order.failed / order.created.DLT
```

---

## Profils Spring : dev vs prod

Chaque service externe existe en deux versions, selectionnees automatiquement par profil :

| Service      | Profil `dev` (defaut)   | Profil `prod`                          |
|--------------|-------------------------|----------------------------------------|
| Paiement     | `MockPaymentAdapter`    | (a implementer : ex. StripeAdapter)    |
| Stock        | `MockInventoryAdapter`  | (a implementer : ex. InventoryApi)     |
| Licences     | `MockLicenseAdapter`    | `LicenseApiAdapter` (localhost:8081)   |
| Credit       | `MockCreditAdapter`     | `CreditApiAdapter`  (localhost:8082)   |

Les mocks portent `@Profile("!prod")` — actifs sur tous les profils sauf production.
Les vrais adapters portent `@Profile("prod")`.

### Activer le profil prod

```bash
# Via application.yml
spring.profiles.active: prod

# Ou au lancement
./mvnw spring-boot:run -Dspring-boot.run.profiles=prod
```

### Comportement des mocks (profil dev)

**MockLicenseAdapter**
- Latence simulee : 80 ms (non-bloquant, `Mono.delay`)
- Cles generees : `KEY-{productKey}-0`, `KEY-{productKey}-1`, ...
- Erreur simulee : `productKey` commence par `INVALID-` → `PermanentException` → DLQ directement

**MockCreditAdapter**
- Latence simulee : 60 ms
- Solde accumule en memoire par `accountId` (persistant sur la duree de session)
- Erreur simulee : `accountId` commence par `UNKNOWN-` → `PermanentException` → DLQ directement

---

## Types de commandes

### PHYSICAL — Commande physique

Workflow : **Paiement → Reservation stock → Event COMPLETED**

Champs requis : `shippingAddress`, `shippingCity`, `shippingCountry`

### DIGITAL — Commande numerique (licences)

Workflow : **Paiement → Activation licences → Event COMPLETED**

Champs requis : `productKey`, `licenseCount` (1 a 100)

### TOPUP — Rechargement de compte

Workflow : **Paiement → Credit compte → Event COMPLETED**

Champs requis : `accountId`

Contraintes : montant entre 5,00 EUR et 1 000,00 EUR

---

## Resilience : Retry + Circuit Breaker + DLQ

### Retry Kafka (@RetryableTopic)

```
Tentative 1 : immediat      (topic: order.created)
Tentative 2 : +1 s          (topic: order.created-retry-1000)
Tentative 3 : +2 s          (topic: order.created-retry-2000)
Tentative 4 : +4 s          (topic: order.created-retry-4000)
→ Echec definitif :         (topic: order.created.DLT)
```

- `TransientException` → retry (erreur reseau, timeout, 5xx)
- `PermanentException` → DLQ directement, sans retry (erreur metier, 4xx)

### Circuit Breaker (Resilience4j)

Applique aux adapters `LicenseApiAdapter` et `CreditApiAdapter` :

| Parametre                        | Valeur |
|----------------------------------|--------|
| Fenetre glissante                | 10 appels |
| Seuil d'echec                    | 50 %   |
| Appels minimum                   | 5      |
| Duree en etat OPEN               | 30 s   |
| Appels autorises en HALF_OPEN    | 3      |

### Retry Resilience4j (APIs externes)

| Parametre         | Valeur                    |
|-------------------|---------------------------|
| Tentatives max    | 3                         |
| Delai initial     | 500 ms                    |
| Multiplicateur    | x2 (backoff exponentiel)  |
| Retry sur         | `TransientException`      |
| Ignore            | `PermanentException`      |

### Dead Letter Queue (DLQ)

Les messages exhaustes sont persistes en base (`dead_letter_queue`) via `R2dbcDlqRepository` :

| Statut      | Signification                             |
|-------------|-------------------------------------------|
| `PENDING`   | Message en echec, en attente d'action     |
| `REPLAYED`  | Message rejoue manuellement              |
| `IGNORED`   | Message abandonne (bug non corrigeable)   |

---

## Exemples de requetes

### Creer une commande PHYSICAL

```bash
curl -X POST http://localhost:8080/api/v1/orders \
  -H "Content-Type: application/json" \
  -H "X-Correlation-ID: corr-001" \
  -d '{
    "customerId": "cust-123",
    "type": "PHYSICAL",
    "amount": 150.00,
    "currency": "EUR",
    "shippingAddress": "1 rue de la Paix",
    "shippingCity": "Paris",
    "shippingCountry": "France"
  }'
```

Logs attendus :
```
[MockPayment]   Charging orderId=xxx amount=150.00 EUR
[MockPayment]   Payment successful chargeId=charge_xxxxxxxx
[MockInventory] Reserving stock orderId=xxx
[MockInventory] Stock reserved orderId=xxx
```

---

### Creer une commande DIGITAL

```bash
curl -X POST http://localhost:8080/api/v1/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "cust-456",
    "type": "DIGITAL",
    "amount": 49.99,
    "currency": "EUR",
    "productKey": "PROD-KEY-XYZ",
    "licenseCount": 3
  }'
```

Logs attendus :
```
[MockPayment] Charging orderId=xxx amount=49.99 EUR
[MockPayment] Payment successful chargeId=charge_xxxxxxxx
[MockLicense] Activating productKey=PROD-KEY-XYZ count=3
[MockLicense] Activated activationId=act_xxxxxxxx keys=[KEY-PROD-KEY-XYZ-0, ...]
```

---

### Creer une commande TOPUP

```bash
curl -X POST http://localhost:8080/api/v1/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "cust-789",
    "type": "TOPUP",
    "amount": 50.00,
    "currency": "EUR",
    "accountId": "ACC-123"
  }'
```

Logs attendus :
```
[MockPayment] Charging orderId=xxx amount=50.00 EUR
[MockCredit]  Crediting accountId=ACC-123 amount=50.00 EUR
[MockCredit]  Credited txId=tx_xxxxxxxx newBalance=50.00 EUR
```

---

### Simuler une erreur permanente → DLQ

```bash
# productKey "INVALID-*" → PermanentException → DLQ sans retry
curl -X POST http://localhost:8080/api/v1/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "cust-456",
    "type": "DIGITAL",
    "amount": 49.99,
    "currency": "EUR",
    "productKey": "INVALID-PROD",
    "licenseCount": 3
  }'
```

Comportement :
```
→ PermanentException levee
→ @RetryableTopic : aucun retry (exclude = PermanentException)
→ Message envoye dans order.created.DLT
→ DlqRepository.save() : record persiste avec status=PENDING
```

---

### Consulter une commande

```bash
curl http://localhost:8080/api/v1/orders/{orderId}
```

Reponse :
```json
{
  "orderId": "3f7a1b2c-...",
  "status": "COMPLETED",
  "type": "DIGITAL",
  "customerId": "cust-456",
  "message": null
}
```

### Lister les commandes d'un client

```bash
curl "http://localhost:8080/api/v1/orders?customerId=cust-123"
```

---

## Lancer les tests

```bash
# Tous les tests
./mvnw test

# Tests unitaires uniquement (pas de Spring context, pas de Kafka, pas de base)
./mvnw test -Dtest="MoneyTest,CreateOrderServiceTest,ProcessOrderServiceTest,\
PhysicalOrderStrategyTest,DigitalOrderStrategyTest,TopUpOrderStrategyTest,\
OrderStrategyFactoryTest,OrderValidatorTest"

# Tests BDD Cucumber uniquement
./mvnw test -Dtest="CucumberTestRunner"
```

---

## Schema de base de donnees

```sql
-- Table principale des commandes (conception polymorphique : 1 table, 3 types)
CREATE TABLE orders (
    order_id         VARCHAR(36)    PRIMARY KEY,
    customer_id      VARCHAR(100)   NOT NULL,
    amount           DECIMAL(15,2)  NOT NULL,
    currency         VARCHAR(3)     NOT NULL,
    status           VARCHAR(20)    NOT NULL,   -- PENDING|PROCESSING|COMPLETED|FAILED
    type             VARCHAR(20)    NOT NULL,   -- PHYSICAL|DIGITAL|TOPUP
    created_at       TIMESTAMP      NOT NULL,
    correlation_id   VARCHAR(36),
    -- Champs PHYSICAL
    shipping_address VARCHAR(255),
    shipping_city    VARCHAR(100),
    shipping_country VARCHAR(100),
    -- Champs DIGITAL
    product_key      VARCHAR(100),
    license_count    INTEGER,
    -- Champs TOPUP
    account_id       VARCHAR(100)
);

-- Table d'audit Dead Letter Queue
CREATE TABLE dead_letter_queue (
    order_id          VARCHAR(36)  PRIMARY KEY,
    correlation_id    VARCHAR(36),
    original_topic    VARCHAR(200) NOT NULL,
    original_offset   BIGINT,
    exception_class   VARCHAR(500),
    exception_message VARCHAR(2000),
    raw_payload       TEXT,
    arrived_at        TIMESTAMP    NOT NULL,
    status            VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
);
```

---

## Topics Kafka

| Topic                      | Producteur              | Consommateur            | Description                   |
|----------------------------|-------------------------|-------------------------|-------------------------------|
| `order.created`            | `KafkaEventPublisher`   | `OrderCreatedConsumer`  | Nouvelle commande creee        |
| `order.created-retry-*`    | Spring Kafka (auto)     | `OrderCreatedConsumer`  | Topics de retry (auto-generes) |
| `order.created.DLT`        | Spring Kafka (auto)     | `DlqConsumer`           | Messages exhaustes             |
| `order.completed`          | `KafkaEventPublisher`   | —                       | Commande traitee avec succes   |
| `order.failed`             | `KafkaEventPublisher`   | —                       | Echec apres retries            |

---

## Regles d'architecture

| Couche         | Peut dependre de       | Ne peut jamais dependre de      |
|----------------|------------------------|---------------------------------|
| `domain`       | Rien (Java pur)        | Spring, Kafka, R2DBC, Lombok    |
| `application`  | `domain` uniquement    | Spring Kafka, WebFlux, R2DBC    |
| `infrastructure` | `application` + `domain` | (tout est permis)           |

---

## Prochaines evolutions

- [ ] Implementer les vrais adapters Payment et Inventory (profil `prod`)
- [ ] Migrer H2 → PostgreSQL R2DBC en production
- [ ] Ajouter Flyway ou Liquibase pour les migrations de schema
- [ ] Endpoint admin REST pour rejouer les messages DLQ (`POST /api/v1/dlq/{orderId}/replay`)
- [ ] OpenTelemetry pour le tracing distribue (W3C Trace Context)
- [ ] Avro + Schema Registry pour la serialisation Kafka en production
- [ ] Tableau de bord Grafana (metriques Prometheus + circuit breaker)
