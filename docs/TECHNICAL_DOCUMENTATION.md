# Documentation Technique — Smart Order Orchestrator (Partie 2)

> Version : 2.0.0-SNAPSHOT
> Date : Mars 2026
> Auteur : Equipe Architecture

---

## Table des matieres

1. [Vue d'ensemble](#1-vue-densemble)
2. [Architecture hexagonale](#2-architecture-hexagonale)
3. [Modele de domaine](#3-modele-de-domaine)
4. [Couche application](#4-couche-application)
5. [Couche infrastructure](#5-couche-infrastructure)
6. [Persistance R2DBC](#6-persistance-r2dbc)
7. [Messagerie Kafka](#7-messagerie-kafka)
8. [Resilience](#8-resilience)
9. [API REST](#9-api-rest)
10. [Configuration](#10-configuration)
11. [Tests](#11-tests)
12. [Features Java 17 utilisees](#12-features-java-17-utilisees)
13. [Decisions d'architecture](#13-decisions-darchitecture)

---

## 1. Vue d'ensemble

### Contexte

Le **Smart Order Orchestrator** est un microservice reactif d'orchestration de commandes.
La Partie 2 enrichit la Partie 1 avec :

- **Persistance reactive** des commandes via Spring Data R2DBC
- **Resilience** des appels externes via Resilience4j (Circuit Breaker + Retry)
- **Audit trail DLQ** : tout message tombé en Dead Letter est trace en base
- **Consultation** des commandes par ID ou par client

### Responsabilites du service

| Responsabilite              | Description                                                  |
|-----------------------------|--------------------------------------------------------------|
| Creer une commande          | Valider, persister, publier `OrderCreatedEvent`              |
| Traiter une commande        | Orchestrer les appels externes selon le type de commande     |
| Publier les evenements      | `OrderCompletedEvent` ou `OrderFailedEvent` apres traitement |
| Gerer les echecs            | Retry exponentiel Kafka + DLQ + persistance audit            |
| Exposer l'etat              | API REST pour consulter les commandes et leur statut         |

### Ce que le service ne fait PAS

- Il ne gere pas l'authentification (deleguee a une API Gateway)
- Il ne traite pas directement les paiements (port externe)
- Il ne stocke pas les licences ni les soldes (services externes)

---

## 2. Architecture hexagonale

### Principe

L'architecture hexagonale (Ports & Adapters) isole le coeur metier de tout framework.
Le domaine ne sait pas qu'il tourne avec Spring, Kafka ou R2DBC.

```
┌─────────────────────────────────────────────────────────────────┐
│                         INFRASTRUCTURE                           │
│                                                                   │
│  ┌──────────┐  ┌──────────┐  ┌──────────┐  ┌────────────────┐  │
│  │  REST    │  │  Kafka   │  │  R2DBC   │  │  External APIs │  │
│  │Controller│  │Consumer  │  │Repository│  │  (WebClient)   │  │
│  └────┬─────┘  └────┬─────┘  └────┬─────┘  └───────┬────────┘  │
│       │              │              │                 │           │
│  ╔════╧══════════════╧══════════════╧═════════════════╧════════╗ │
│  ║                   PORTS (interfaces)                        ║ │
│  ║  IN:  CreateOrderUseCase  ProcessOrderUseCase  GetOrderUseCase ║│
│  ║  OUT: OrderRepositoryPort EventPublisherPort DlqRepositoryPort ║│
│  ║       PaymentPort  InventoryPort  LicensePort  CreditPort   ║ │
│  ╚════════════════════════════╤════════════════════════════════╝ │
└───────────────────────────────│────────────────────────────────── │
                                │
┌───────────────────────────────▼────────────────────────────────┐
│                        APPLICATION                              │
│                                                                  │
│   CreateOrderService    ProcessOrderService    GetOrderService  │
│   OrderValidator        OrderStrategyFactory                    │
│   PhysicalOrderStrategy DigitalOrderStrategy  TopUpOrderStrategy│
└───────────────────────────────┬────────────────────────────────┘
                                │
┌───────────────────────────────▼────────────────────────────────┐
│                           DOMAIN                                │
│                                                                  │
│   Order (sealed)   Money (record)   OrderStatus   OrderType    │
│   OrderEvent (sealed)   DomainException hierarchy              │
└────────────────────────────────────────────────────────────────┘
```

### Regles de dependance

```
domain        ← aucune dependance externe
application   ← depend uniquement de domain
infrastructure ← depend de application + domain + frameworks
```

La violation de ces regles est detectee a la compilation : les interfaces de ports
garantissent que les services applicatifs n'importent jamais de classes Spring/Kafka/R2DBC.

---

## 3. Modele de domaine

### Hierarchie Order (sealed interface + records)

```java
public sealed interface Order permits PhysicalOrder, DigitalOrder, TopUpOrder {
    String orderId();
    String customerId();
    Money amount();
    OrderStatus status();
    OrderType type();
    Instant createdAt();
    String correlationId();
}
```

L'interface scellee (`sealed`) garantit a la compilation que seuls trois types de commandes
existent. Tout `switch` exhaustif sur `Order` sera verifie par le compilateur.

| Implementation  | Champs specifiques                                         |
|-----------------|------------------------------------------------------------|
| `PhysicalOrder` | `shippingAddress`, `shippingCity`, `shippingCountry`       |
| `DigitalOrder`  | `productKey`, `licenseCount`                               |
| `TopUpOrder`    | `accountId`                                                |

Les trois implementations sont des **records** Java 17 : immuables par construction,
avec `equals`, `hashCode` et `toString` generes automatiquement.

### Value Object Money

```java
public record Money(BigDecimal amount, String currency) {
    // Constructeur compact : validation a la creation
    public Money {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) < 0)
            throw new IllegalArgumentException("Amount must be >= 0");
        if (currency == null || currency.isBlank())
            throw new IllegalArgumentException("Currency required");
        amount = amount.setScale(2, RoundingMode.HALF_UP); // normalisation
    }

    public static Money of(double amount, String currency) { ... }
    public boolean isGreaterThan(Money other) { ... }
    public Money add(Money other) { ... }
}
```

**Invariant** : `Money` est toujours valide — impossible de creer un montant negatif
ou une devise vide. La validation a lieu dans le constructeur compact du record.

### Cycle de vie d'une commande

```
PENDING ──────────────────► PROCESSING ──────────────► COMPLETED
  │         ProcessOrder                  Strategies        │
  │         Service                       reussies          │
  │                                                         │
  └──────────────────────────────────────────────────► FAILED
                                           Erreur apres
                                           epuisement retries
```

Les transitions valides sont encodees dans l'enum `OrderStatus` via une methode
`canTransitionTo(OrderStatus next)` utilisant un switch expression exhaustif.

### Hierarchie des evenements (sealed interface + records)

```java
public sealed interface OrderEvent permits OrderCreatedEvent, OrderCompletedEvent, OrderFailedEvent {
    String orderId();
    String correlationId();
    Instant occurredAt();
}
```

Chaque evenement est un record immuable. La sealed interface garantit que
`KafkaEventPublisher` couvre tous les cas sans clause `default` risquee.

### Hierarchie des exceptions

```
DomainException (abstract)
├── OrderCreationException  extends PermanentException
├── PermanentException      ← erreur metier, pas de retry
└── TransientException      ← erreur technique, retry possible
```

Cette distinction est centrale pour la strategie de retry Kafka :
`PermanentException` va directement en DLQ, `TransientException` est retentee.

---

## 4. Couche application

### Ports entrants (Input Ports)

| Interface              | Methode                                           | Appele par           |
|------------------------|---------------------------------------------------|----------------------|
| `CreateOrderUseCase`   | `Mono<OrderResult> createOrder(CreateOrderCommand)` | `OrderController`  |
| `GetOrderUseCase`      | `Mono<Order> getById(String)`                     | `OrderController`    |
|                        | `Flux<Order> getByCustomerId(String)`             | `OrderController`    |
| `ProcessOrderUseCase`  | `Mono<OrderResult> process(Order)`                | `OrderCreatedConsumer` |

### Ports sortants (Output Ports)

| Interface              | Responsabilite                             | Implementations                      |
|------------------------|--------------------------------------------|--------------------------------------|
| `OrderRepositoryPort`  | Persister et lire les commandes            | `R2dbcOrderRepository`               |
| `EventPublisherPort`   | Publier les evenements domaine             | `KafkaEventPublisher`                |
| `DlqRepositoryPort`    | Persister l'audit trail DLQ               | `R2dbcDlqRepository`                 |
| `PaymentPort`          | Debiter le client                          | `MockPaymentAdapter` / (a impl.)     |
| `InventoryPort`        | Reserver le stock                          | `MockInventoryAdapter` / (a impl.)   |
| `LicensePort`          | Activer les licences logicielles           | `MockLicenseAdapter` / `LicenseApiAdapter` |
| `CreditPort`           | Crediter un compte                         | `MockCreditAdapter` / `CreditApiAdapter`   |

### CreateOrderService — Pipeline de creation

```
1. Validation metier (OrderValidator)
   └─ Regles specifiques a chaque type (champs obligatoires, plafonds)

2. Idempotence check
   └─ orderRepository.existsById(orderId)
   └─ Rejet avec OrderCreationException si doublon

3. Persistance
   └─ orderRepository.save(order)
   └─ Garantit qu'aucun evenement ne part sans trace en base

4. Publication Kafka
   └─ eventPublisher.publish(OrderCreatedEvent.from(order))
```

**Design decision** : la persistance precede toujours la publication Kafka.
En cas de crash entre les deux, le message Kafka ne sera pas envoye mais la commande
sera en base (reconciliable manuellement). L'inverse (Kafka sans base) est inacceptable.

### ProcessOrderService — Pipeline de traitement

```
1. Idempotence : skip si order.status == COMPLETED ou FAILED
2. Mise a jour statut : PENDING → PROCESSING (persistee en base)
3. Selection de la strategie : OrderStrategyFactory.getStrategy(order.type())
4. Execution de la strategie (reactif, non-bloquant)
5. Mise a jour statut : PROCESSING → COMPLETED ou FAILED
```

### Pattern Strategy — Orchestration par type de commande

`OrderStrategyFactory` selectionne la strategie appropriee au demarrage :

```java
// Map<OrderType, OrderProcessingStrategy> construite par injection Spring
private final Map<OrderType, OrderProcessingStrategy> strategies;

// Fail-fast : si une strategie manque, l'application ne demarre pas
@PostConstruct
void validateStrategies() {
    Arrays.stream(OrderType.values())
        .filter(type -> !strategies.containsKey(type))
        .findFirst()
        .ifPresent(missing -> { throw new IllegalStateException(...); });
}
```

| Strategie               | Workflow                                         |
|-------------------------|--------------------------------------------------|
| `PhysicalOrderStrategy` | `PaymentPort` → `InventoryPort` → `CompletedEvent` |
| `DigitalOrderStrategy`  | `PaymentPort` → `LicensePort` → `CompletedEvent`   |
| `TopUpOrderStrategy`    | `PaymentPort` → `CreditPort` → `CompletedEvent`    |

En cas d'echec dans une strategie : `onErrorResume` publie `OrderFailedEvent`
et retourne `OrderResult.failed(...)` sans lever d'exception.

### OrderValidator — Regles metier par type

```
PHYSICAL : shippingAddress, shippingCity, shippingCountry requis
DIGITAL  : productKey requis + 1 <= licenseCount <= 100
TOPUP    : accountId requis + 5.00 EUR <= amount <= 1000.00 EUR
```

Le validateur est appele dans `CreateOrderService` avant la construction de `Order`,
garantissant qu'aucun `Order` invalide n'entre dans le domaine.

---

## 5. Couche infrastructure

### Adapters entrants

| Adapter                 | Protocole | Point d'entree                          |
|-------------------------|-----------|-----------------------------------------|
| `OrderController`       | HTTP REST | `POST /api/v1/orders`                   |
|                         |           | `GET /api/v1/orders/{orderId}`          |
|                         |           | `GET /api/v1/orders?customerId=...`     |
| `OrderCreatedConsumer`  | Kafka     | Topic `order.created` (+ retry topics) |
| `DlqConsumer`           | Kafka     | Topic `order.created.DLT`               |

### Adapters sortants — Services externes

#### LicenseApiAdapter (@Profile("prod"))

```java
@CircuitBreaker(name = "licenseApi", fallbackMethod = "licenseFallback")
@Retry(name = "licenseApi")
public Mono<LicenseResult> activate(String productKey, int licenseCount) {
    return licenseWebClient.post()
        .uri("/licenses/activate")
        .bodyValue(new ActivationRequest(productKey, licenseCount))
        .retrieve()
        .bodyToMono(ActivationResponse.class)
        .onErrorMap(WebClientResponseException.class, ex ->
            ex.getStatusCode().is4xxClientError()
                ? new PermanentException(...)   // 4xx → pas de retry
                : new TransientException(...)   // 5xx → retry possible
        );
}
```

La classification 4xx/5xx est fondamentale : une erreur 404 (produit inconnu) ne doit
jamais etre retentee (c'est un bug metier). Une erreur 503 (service indisponible)
doit l'etre (probleme infrastructure transitoire).

#### CreditApiAdapter (@Profile("prod"))

Meme pattern que `LicenseApiAdapter` avec le meme Circuit Breaker + Retry.

### GlobalExceptionHandler

Capture et traduit les exceptions domaine en reponses HTTP coherentes :

| Exception                      | HTTP Status | Message                          |
|--------------------------------|-------------|----------------------------------|
| `OrderCreationException`       | 400         | Erreur de validation metier      |
| `MethodArgumentNotValidException` | 400      | Violation de contrainte Jakarta  |
| `WebExchangeBindException`     | 400         | Erreur de binding de requete     |
| Toute autre `Exception`        | 500         | Erreur interne                   |

---

## 6. Persistance R2DBC

### Conception — Table unique polymorphique

Un seul schema SQL pour les trois types de commandes. Les colonnes specifiques
(`shipping_*`, `product_key`, `license_count`, `account_id`) sont `NULL`able.

**Avantages** : schema simple, requetes directes, pas de jointures.
**Inconvenients** : colonnes `NULL` pour les types non concernes (acceptable pour ce POC).

### Mapping domaine ↔ SQL

Le mapping est centralise dans `R2dbcOrderRepository` :

```
Order (sealed, immuable)
    ↕ toEntity()  /  toDomain()
OrderEntity (@Table, mutable, Lombok @Data)
    ↕ SpringDataOrderRepository (ReactiveCrudRepository)
Table SQL `orders`
```

La methode `toEntity()` utilise le Pattern Matching instanceof (Java 16) :

```java
private OrderEntity toEntity(Order order) {
    OrderEntity.OrderEntityBuilder b = OrderEntity.builder()
        .orderId(order.orderId())
        // ... champs communs ...

    if (order instanceof PhysicalOrder p) {
        return b.shippingAddress(p.shippingAddress())...build();
    } else if (order instanceof DigitalOrder d) {
        return b.productKey(d.productKey())...build();
    } else if (order instanceof TopUpOrder t) {
        return b.accountId(t.accountId()).build();
    }
    throw new IllegalArgumentException("Unknown order type: " + order.getClass().getSimpleName());
}
```

La methode `toDomain()` utilise un switch expression sur l'enum `OrderType` (Java 14) :

```java
private Order toDomain(OrderEntity e) {
    return switch (e.getType()) {
        case PHYSICAL -> new PhysicalOrder(...);
        case DIGITAL  -> new DigitalOrder(...);
        case TOPUP    -> new TopUpOrder(...);
    };
}
```

### Mise a jour de statut optimisee

Les changements de statut (`PENDING → PROCESSING`, `PROCESSING → COMPLETED`) passent
par une requete SQL directe via `DatabaseClient` plutot que par un `save()` complet :

```java
dbClient.sql("UPDATE orders SET status = :status WHERE order_id = :id")
    .bind("status", newStatus.name())
    .bind("id", orderId)
    .fetch().rowsUpdated()
    .then();
```

**Raison** : evite de charger, mapper et re-sauvegarder l'entite entiere juste
pour changer un champ. Plus efficace et moins risque de conflits.

### Table dead_letter_queue

```sql
CREATE TABLE dead_letter_queue (
    order_id          VARCHAR(36)  PRIMARY KEY,
    correlation_id    VARCHAR(36),
    original_topic    VARCHAR(200) NOT NULL,  -- topic source (order.created)
    original_offset   BIGINT,                 -- offset Kafka pour audit
    exception_class   VARCHAR(500),           -- classe de l'exception
    exception_message VARCHAR(2000),          -- message d'erreur
    raw_payload       TEXT,                   -- payload JSON original
    arrived_at        TIMESTAMP    NOT NULL,
    status            VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
);
```

---

## 7. Messagerie Kafka

### Configuration du cluster

Kafka tourne en mode **KRaft** (sans ZooKeeper) via Docker Compose.
Le broker ecoute sur `localhost:9092`.

### Serialisation

- **Producteur** : `JsonSerializer` — les evenements sont serialises en JSON
- **Consommateur** : `JsonDeserializer` avec type fixe `OrderCreatedEvent`
  (pas de headers de type pour eviter les dependances inter-services)

```yaml
spring.json.use.type.headers: false
spring.json.value.default.type: com.company.order.domain.event.OrderCreatedEvent
```

### KafkaEventPublisher — Resolution du topic

```java
private String resolveTopic(OrderEvent event) {
    if (event instanceof OrderCreatedEvent)   return KafkaConfig.ORDER_CREATED;
    if (event instanceof OrderCompletedEvent) return KafkaConfig.ORDER_COMPLETED;
    if (event instanceof OrderFailedEvent)    return KafkaConfig.ORDER_FAILED;
    throw new IllegalArgumentException("Unknown event type: " + event.getClass().getSimpleName());
}
```

La cle Kafka est l'`orderId` : tous les evenements d'une meme commande atterrissent
dans la meme partition, preservant l'ordre chronologique.

### OrderCreatedConsumer — Retry exponentiel

```java
@RetryableTopic(
    attempts = "4",
    backoff = @Backoff(delay = 1000, multiplier = 2),
    include = {TransientException.class},
    exclude = {PermanentException.class},
    dltTopicSuffix = ".DLT",
    autoCreateTopics = "true"
)
@KafkaListener(topics = KafkaConfig.ORDER_CREATED, groupId = "...")
public void onOrderCreated(@Payload OrderCreatedEvent event, ...) {
    processOrderUseCase.process(event.order())
        .block(Duration.ofSeconds(30)); // timeout securise
}
```

**Note sur `.block()`** : le consumer Kafka de Spring est synchrone par nature
(le listener s'execute dans un thread pool dedie). Le `.block(Duration.ofSeconds(30))`
est intentionnel et securise : il empeche le consumer de passer au message suivant
avant que le traitement soit termine, et le timeout de 30 s evite tout blocage indefini.

### DlqConsumer — Persistance de l'audit

```java
@KafkaListener(topics = KafkaConfig.ORDER_DLT, groupId = "dlq-handler-group")
public void onDeadLetter(ConsumerRecord<String, String> record, ...) {
    DlqRecord dlqRecord = DlqRecord.of(orderId, correlationId,
        record.topic(), record.offset(),
        exceptionClass, exceptionMessage, record.value());

    dlqRepository.save(dlqRecord)
        .doOnSuccess(r -> log.warn("DLQ persisted orderId={}", r.orderId()))
        .onErrorResume(e -> { log.error(...); return Mono.empty(); })
        .subscribe();
}
```

Le `.subscribe()` est correct ici : le consumer Kafka est synchrone, mais la
persistance DLQ est non-bloquante (best-effort). Une erreur de persistance DLQ
ne doit pas faire echouer l'acquittement du message.

---

## 8. Resilience

### Architecture de resilience en couches

```
Appel HTTP sortant (LicenseApiAdapter / CreditApiAdapter)
        │
        ▼
┌─────────────────┐
│   @Retry        │  3 tentatives, 500ms * 2^n, sur TransientException
│  (Resilience4j) │
└────────┬────────┘
         │ (si toutes les tentatives echouent)
         ▼
┌─────────────────┐
│ @CircuitBreaker │  CLOSED → OPEN si > 50% d'echecs sur 10 appels
│  (Resilience4j) │  OPEN → HALF_OPEN apres 30s
└────────┬────────┘
         │ (si circuit OPEN)
         ▼
┌─────────────────┐
│ fallbackMethod  │  retourne TransientException (sera retenté par Kafka)
└─────────────────┘
        │
        ▼ (si TransientException propagee)
┌─────────────────┐
│ @RetryableTopic │  4 tentatives Kafka (1s, 2s, 4s)
│  (Spring Kafka) │
└────────┬────────┘
         │ (si toutes les tentatives Kafka echouent)
         ▼
  order.created.DLT → DlqConsumer → dead_letter_queue (status=PENDING)
```

### Etats du Circuit Breaker

```
CLOSED (normal)
   │ > 50% d'echecs sur >= 5 appels dans une fenetre de 10
   ▼
OPEN (bloque)
   │ apres 30 secondes
   ▼
HALF-OPEN (test)
   │ 3 appels autorises
   ├─► >= 1 echec → retour OPEN
   └─► tous reussis → retour CLOSED
```

### Strategie de classification des erreurs

| Type d'erreur          | Exception         | Retry Resilience4j | Retry Kafka | DLQ |
|------------------------|-------------------|--------------------|-------------|-----|
| HTTP 4xx (client)      | PermanentException | Non               | Non         | Oui |
| HTTP 5xx (serveur)     | TransientException | Oui               | Oui         | Si epuise |
| Timeout reseau         | TransientException | Oui               | Oui         | Si epuise |
| Regle metier violee    | PermanentException | Non               | Non         | Oui |
| Circuit OPEN           | TransientException (fallback) | Non    | Oui         | Si epuise |

---

## 9. API REST

### Endpoints

#### `POST /api/v1/orders` — Creer une commande

**Request Headers**

| Header            | Requis | Description                                |
|-------------------|--------|--------------------------------------------|
| `Content-Type`    | Oui    | `application/json`                         |
| `X-Correlation-ID`| Non    | Identifiant de correlation (trace logging) |

**Request Body**

```json
{
  "customerId": "string (requis)",
  "type": "PHYSICAL | DIGITAL | TOPUP (requis)",
  "amount": "number > 0 (requis)",
  "currency": "string (requis, ex: EUR)",
  "shippingAddress": "string (requis si PHYSICAL)",
  "shippingCity": "string (requis si PHYSICAL)",
  "shippingCountry": "string (requis si PHYSICAL)",
  "productKey": "string (requis si DIGITAL)",
  "licenseCount": "integer 1-100 (requis si DIGITAL)",
  "accountId": "string (requis si TOPUP)"
}
```

**Response — 202 Accepted**

```json
{
  "orderId": "3f7a1b2c-...",
  "status": "PENDING",
  "message": "Order accepted and queued for processing"
}
```

**Codes d'erreur**

| Code | Cas                                          |
|------|----------------------------------------------|
| 400  | Validation Jakarta echouee                   |
| 400  | Regle metier violee (OrderCreationException) |
| 400  | Commande dupliquee (meme orderId)            |
| 500  | Erreur interne inattendue                    |

---

#### `GET /api/v1/orders/{orderId}` — Consulter une commande

**Response — 200 OK**

```json
{
  "orderId": "3f7a1b2c-...",
  "status": "COMPLETED",
  "type": "DIGITAL",
  "customerId": "cust-456",
  "message": null
}
```

**Codes d'erreur**

| Code | Cas                    |
|------|------------------------|
| 404  | Commande non trouvee   |

---

#### `GET /api/v1/orders?customerId={id}` — Lister les commandes d'un client

**Response — 200 OK**

```json
[
  { "orderId": "...", "status": "COMPLETED", "type": "PHYSICAL", ... },
  { "orderId": "...", "status": "PENDING",   "type": "TOPUP",    ... }
]
```

---

### Correlation ID

Si le header `X-Correlation-ID` est fourni, il est :
1. Stocke dans `correlationId` de la commande (base de donnees)
2. Propage dans le MDC SLF4J → visible dans chaque ligne de log
3. Transmis dans les evenements Kafka

Format de log avec correlationId :
```
10:23:45.123 [corr-abc123] INFO  CreateOrderService - Order persisted orderId=xxx
```

---

## 10. Configuration

### application.yml — Parametres cles

```yaml
# Kafka
spring.kafka.bootstrap-servers: localhost:9092
spring.kafka.consumer.group-id: order-orchestrator-group
spring.kafka.consumer.auto-offset-reset: earliest

# R2DBC
spring.r2dbc.url: r2dbc:h2:mem:///orderdb;DB_CLOSE_DELAY=-1

# Circuit Breaker licenseApi
resilience4j.circuitbreaker.instances.licenseApi:
  slidingWindowSize: 10
  minimumNumberOfCalls: 5
  waitDurationInOpenState: 30s
  failureRateThreshold: 50

# Retry licenseApi
resilience4j.retry.instances.licenseApi:
  maxAttempts: 3
  waitDuration: 500ms
  exponentialBackoffMultiplier: 2

# APIs externes (profil prod)
external.license-api.base-url: http://localhost:8081
external.credit-api.base-url: http://localhost:8082
```

### Variables d'environnement pour la production

| Variable                        | Defaut              | Description                     |
|---------------------------------|---------------------|---------------------------------|
| `SPRING_R2DBC_URL`              | H2 in-memory        | URL de base de donnees          |
| `SPRING_R2DBC_USERNAME`         | `sa`                | Utilisateur base de donnees     |
| `SPRING_R2DBC_PASSWORD`         | (vide)              | Mot de passe base de donnees    |
| `SPRING_KAFKA_BOOTSTRAP_SERVERS`| `localhost:9092`    | Adresse(s) du cluster Kafka     |
| `EXTERNAL_LICENSE_API_BASE_URL` | `http://localhost:8081` | URL de l'API Licence        |
| `EXTERNAL_CREDIT_API_BASE_URL`  | `http://localhost:8082` | URL de l'API Credit         |

### Profils Spring

| Profil  | Adapters externes | Base de donnees | Usage                   |
|---------|-------------------|-----------------|-------------------------|
| `dev`   | Mocks en memoire  | H2 in-memory    | Developpement local      |
| `test`  | Mocks en memoire  | H2 in-memory    | Tests automatises        |
| `prod`  | Vrais WebClients  | PostgreSQL R2DBC | Production              |

---

## 11. Tests

### Pyramide de tests

```
       ╔══════════╗
       ║   BDD    ║   5 scenarios Cucumber  (Spring context + Kafka mock)
      ╔╩══════════╩╗
     ╔╩════════════╩╗
    ╔╩══════════════╩╗  Tests unitaires (0 Spring, 0 Kafka, 0 base)
    ║  Unit Tests    ║  MoneyTest, CreateOrderServiceTest, StrategyTests...
    ╚════════════════╝
```

### Tests unitaires

| Classe de test                 | Cible                          | Approche                          |
|--------------------------------|--------------------------------|-----------------------------------|
| `MoneyTest`                    | `Money` record                 | Tests des invariants du VO        |
| `CreateOrderServiceTest`       | `CreateOrderService`           | Mocks des ports, StepVerifier     |
| `ProcessOrderServiceTest`      | `ProcessOrderService`          | Mocks des strategies, idempotence |
| `PhysicalOrderStrategyTest`    | `PhysicalOrderStrategy`        | Mocks PaymentPort + InventoryPort |
| `DigitalOrderStrategyTest`     | `DigitalOrderStrategy`         | Mocks PaymentPort + LicensePort   |
| `TopUpOrderStrategyTest`       | `TopUpOrderStrategy`           | Mocks PaymentPort + CreditPort    |
| `OrderStrategyFactoryTest`     | `OrderStrategyFactory`         | Fail-fast, selection de strategie |
| `OrderValidatorTest`           | `OrderValidator`               | Regles par type, positif/negatif  |

### Tests BDD (Cucumber)

Fichier de features : `src/test/resources/features/order_processing.feature`

```gherkin
Scenario: Successful physical order processing
  Given a physical order with valid shipping details
  When the order is processed
  Then the order status should be COMPLETED
  And an OrderCompletedEvent should be published

Scenario: Digital order with invalid product key goes to DLQ
  Given a digital order with product key "INVALID-PROD"
  When the order is processed
  Then a PermanentException should be raised
  And no retry should occur
```

### Execution des tests

```bash
# Suite complete
./mvnw test

# Tests unitaires uniquement (< 5 secondes)
./mvnw test -Dtest="MoneyTest,CreateOrderServiceTest,ProcessOrderServiceTest,\
PhysicalOrderStrategyTest,DigitalOrderStrategyTest,TopUpOrderStrategyTest,\
OrderStrategyFactoryTest,OrderValidatorTest"

# BDD uniquement
./mvnw test -Dtest="CucumberTestRunner"

# Rapport HTML Cucumber (genere dans target/cucumber-reports/)
./mvnw test -Dtest="CucumberTestRunner" && open target/cucumber-reports/cucumber.html
```

---

## 12. Features Java 17 utilisees

### Sealed interfaces (JEP 409 — Java 17)

```java
// Garantit a la compilation que seuls 3 types de commandes existent
public sealed interface Order permits PhysicalOrder, DigitalOrder, TopUpOrder { ... }

// Garantit que seuls 3 types d'evenements existent
public sealed interface OrderEvent permits OrderCreatedEvent, OrderCompletedEvent, OrderFailedEvent { ... }
```

**Benefice** : tout switch sur ces types est verifie exhaustivement par le compilateur.
Ajouter un nouveau type de commande force la mise a jour de tous les switch.

### Records (JEP 395 — Java 16)

Utilises systematiquement pour les value objects immuables :

```java
// Modele domaine
public record Money(BigDecimal amount, String currency) { ... }
public record PhysicalOrder(...) implements Order { }

// Evenements
public record OrderCreatedEvent(...) implements OrderEvent { }

// Commandes applicatives
public record CreateOrderCommand(...) { }

// DTOs REST
public record OrderResponse(...) { }
public record CreateOrderRequest(...) { }
public record ErrorResponse(int status, String error, String message, Instant timestamp) { }

// Value objects de ports
record DlqRecord(...) { }
record CreditResult(String transactionId, Money newBalance) { }
record LicenseResult(String activationId, List<String> licenseKeys) { }
```

### Pattern Matching instanceof (JEP 394 — Java 16)

```java
// Dans R2dbcOrderRepository.toEntity()
if (order instanceof PhysicalOrder p) {
    return b.shippingAddress(p.shippingAddress())...build();
} else if (order instanceof DigitalOrder d) {
    return b.productKey(d.productKey())...build();
} else if (order instanceof TopUpOrder t) {
    return b.accountId(t.accountId()).build();
}
```

La variable de binding (`p`, `d`, `t`) est disponible dans le scope du bloc
sans cast explicite — plus sur et plus lisible.

### Switch expressions (JEP 361 — Java 14)

```java
// OrderStatus.canTransitionTo() — switch expression exhaustif sur enum
public boolean canTransitionTo(OrderStatus next) {
    return switch (this) {
        case PENDING     -> next == PROCESSING;
        case PROCESSING  -> next == COMPLETED || next == FAILED;
        case COMPLETED, FAILED -> false;
    };
}

// R2dbcOrderRepository.toDomain() — switch expression sur enum
return switch (e.getType()) {
    case PHYSICAL -> new PhysicalOrder(...);
    case DIGITAL  -> new DigitalOrder(...);
    case TOPUP    -> new TopUpOrder(...);
};

// CreateOrderService.buildOrder() — switch expression sur enum
return switch (command.type()) {
    case PHYSICAL -> new PhysicalOrder(...);
    case DIGITAL  -> new DigitalOrder(...);
    case TOPUP    -> new TopUpOrder(...);
};
```

### Pourquoi pas Java 21 ?

Le `pom.xml` cible Java 17 (`<java.version>17</java.version>`).
Le Pattern Matching for Switch avec types (`case PhysicalOrder p ->`)
est une feature **finalisee en Java 21** (JEP 441) — preview seulement en Java 17.

Ce code a ete corrige pour utiliser `if-else instanceof` (Java 16, stable en Java 17)
a la place du switch avec type patterns.

---

## 13. Decisions d'architecture

### ADR-001 : Architecture Hexagonale

**Contexte** : Comment isoler le domaine metier des frameworks ?

**Decision** : Hexagonal Architecture (Ports & Adapters)

**Consequences** :
- Le domaine (`domain/`) et la couche application (`application/`) ne dependent d'aucun framework
- Les tests unitaires des services applicatifs ne necessitent pas Spring
- Swap possible de Kafka par RabbitMQ, R2DBC par MongoDB, sans toucher au domaine

---

### ADR-002 : Sealed interfaces pour Order et OrderEvent

**Contexte** : Comment modeliser les differents types de commandes ?

**Decision** : `sealed interface Order permits PhysicalOrder, DigitalOrder, TopUpOrder`

**Consequences** :
- Le compilateur garantit l'exhaustivite de tout `switch` sur `Order`
- L'ajout d'un nouveau type force la mise a jour de tous les points de traitement
- Les records implementent l'interface : immuabilite garantie

**Alternative rejetee** : enum `OrderType` seul, sans hierarchy de types. Cela
aurait necessité des casts explicites et des champs optionnels partout.

---

### ADR-003 : Persistance avant publication Kafka

**Contexte** : Que faire en cas de crash entre la persistance et la publication ?

**Decision** : persister TOUJOURS avant de publier sur Kafka

**Consequences** :
- Si crash apres `save()` mais avant `publish()` : la commande est en base avec
  statut `PENDING`, aucun message Kafka. Reconciliation manuelle possible.
- Si crash apres `publish()` : le consumer va traiter la commande. L'idempotence
  en base (`existsById`) protege contre le double-traitement.
- L'inverse (Kafka sans base) serait inacceptable : message traite sans trace.

---

### ADR-004 : Classification TransientException / PermanentException

**Contexte** : Comment distinguer les erreurs retentables des erreurs definitives ?

**Decision** : deux classes d'exception dans le domaine, utilisees par tous les adapters

**Consequences** :
- `TransientException` : reseau, timeout, 5xx → retry Kafka + Resilience4j
- `PermanentException` : regle metier, 4xx, produit inconnu → DLQ directement
- Le domaine definit la semantique, l'infrastructure la route

---

### ADR-005 : Table unique pour les commandes (polymorphisme par table)

**Contexte** : Comment persister les trois types de commandes ?

**Decision** : une seule table `orders` avec colonnes nullables par type

**Consequences** :
- Schema simple, pas de jointures pour lire une commande
- Colonnes nullables (`shipping_*`, `product_key`, `account_id`)
- Acceptable pour un POC — en production, envisager table par type ou JSON column

**Alternative** : trois tables (`physical_orders`, `digital_orders`, `topup_orders`).
Rejetee car complexifie les requetes transverses (lister toutes les commandes d'un client).

---

*Fin de la documentation technique — Smart Order Orchestrator Partie 2*
