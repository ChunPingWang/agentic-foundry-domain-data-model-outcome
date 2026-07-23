# 產品銷售應用 — Technical Requirements Document

---

## ⚠️ Architecture Constraint Flags — Confirmation Required

Before proceeding, the following items were **not specified** in the input and require customer confirmation:

| # | Item | Question |
|---|------|----------|
| F-01 | **ORM / Persistence Framework** | Spring Data JPA (Hibernate 7)? jOOQ? Spring Data JDBC? |
| F-02 | **Authentication & Authorization** | OAuth2 / JWT / API Key / None for MVP? |
| F-03 | **Inter-service Communication Style** | Synchronous REST only, or also async messaging (Kafka/RabbitMQ) for SAGA compensations? |
| F-04 | **Spring Boot 4 availability** | Spring Boot 4 is not yet GA as of knowledge cut-off. Confirm: Spring Boot 3.x (latest stable) or pre-release snapshot? |
| F-05 | **Apache Camel SAGA — Coordinator** | Local Camel SAGA (in-memory) or distributed coordinator (e.g., Camel + LRA / Narayana)? |
| F-06 | **Service Discovery / API Gateway** | Spring Cloud Gateway? Netflix Eureka? Kubernetes Ingress? None? |
| F-07 | **Logging aggregation** | ELK stack? Loki + Grafana? stdout only? |
| F-08 | **Distributed Tracing** | OpenTelemetry + Jaeger/Zipkin? |
| F-09 | **Contract Testing direction** | Producer-driven or Consumer-driven (Pact / Spring Cloud Contract)? |
| F-10 | **Database isolation** | One PostgreSQL schema per service, or separate PostgreSQL instances? |
| F-11 | **Optimistic Locking** | Confirm version-column optimistic locking required on Inventory and Account aggregates? |
| F-12 | **退貨 (Return) business flow** | Full return flow details not provided — only purchase flow was described. Confirm rules (partial return? refund timing? inventory restore sequence)? |

> **Assumption applied for this document**: Items marked with a tentative answer below are used to produce the document. Customer must confirm or override.
>
> - F-03 → Synchronous REST between services; Camel SAGA handles compensation calls over REST  
> - F-04 → Spring Boot **3.4.x** (latest stable); document notes "upgrade to 4.x when GA"  
> - F-05 → Camel SAGA with **LRA (Long Running Action) coordinator** via MicroProfile LRA  
> - F-10 → **Separate PostgreSQL schema per service** within one PostgreSQL instance  
> - F-11 → **Yes**, optimistic locking confirmed as best practice for inventory/account  

---

## Table of Contents

1. [System Overview](#1-system-overview)
2. [Architecture Constraints](#2-architecture-constraints)
3. [Bounded Contexts & Domain Model](#3-bounded-contexts--domain-model)
4. [Hexagonal Architecture Layout](#4-hexagonal-architecture-layout)
5. [Relational Data Model (Customer Schema — Immutable)](#5-relational-data-model-customer-schema--immutable)
6. [Anti-Corruption Mapper Layer Design](#6-anti-corruption-mapper-layer-design)
7. [API Specifications](#7-api-specifications)
8. [Apache Camel SAGA Pattern Design](#8-apache-camel-saga-pattern-design)
9. [Sequence Diagrams](#9-sequence-diagrams)
10. [Testing Strategy](#10-testing-strategy)
11. [Mono Repo Structure](#11-mono-repo-structure)
12. [Non-Functional Requirements](#12-non-functional-requirements)

---

## 1. System Overview

```
┌─────────────┐     REST      ┌──────────────────┐
│  Consumer   │──────────────▶│  Sales Service   │
└─────────────┘               └────────┬─────────┘
                                        │ REST (Camel SAGA orchestration)
                          ┌─────────────┴──────────────┐
                          ▼                             ▼
               ┌──────────────────┐        ┌──────────────────┐
               │ Account Service  │        │Inventory Service │
               └──────────────────┘        └──────────────────┘
                          │                             │
                    ┌─────▼─────┐               ┌──────▼─────┐
                    │  acct_db  │               │  inv_db    │
                    │ (schema)  │               │ (schema)   │
                    └───────────┘               └────────────┘
                                        ┌──────────────────┐
                                        │  sales_db        │
                                        │  (schema)        │
                                        └──────────────────┘
```

---

## 2. Architecture Constraints

### 2.1 Confirmed Constraints

| Category | Constraint | Value |
|----------|-----------|-------|
| **Language** | Java Version | **Java 23** (LTS features: virtual threads, pattern matching) |
| **Framework** | Application Framework | **Spring Boot 3.4.x** *(upgrade path to 4.x documented — see F-04)* |
| **Build Tool** | Build System | **Gradle 8.x** (Kotlin DSL `build.gradle.kts`) |
| **Repository** | Repo Strategy | **Mono Repo** — single Git repository, multi-project Gradle build |
| **API Style** | External & Internal APIs | **RESTful** (JSON, HTTP/1.1 + HTTP/2) |
| **Database** | RDBMS | **PostgreSQL 16** |
| **ORM** | Persistence *(pending F-01 confirmation)* | **Spring Data JPA 3.x / Hibernate 7** |
| **Architecture** | Structural Pattern | **Hexagonal Architecture** (Ports & Adapters) |
| **Design** | Domain Design | **DDD** — Aggregates, Value Objects, Domain Events, Repositories |
| **Principles** | Code Quality | **SOLID**, Clean Code |
| **Integration** | SAGA Orchestration | **Apache Camel 4.x** with SAGA EIP |
| **Auth** | *(pending F-02)* | **TBD — flagged F-02** |
| **Logging** | Structured Logging | **SLF4J + Logback**, JSON format, MDC trace propagation |
| **Tracing** | *(pending F-08)* | **OpenTelemetry SDK** (exporter TBD) |
| **Testing — Unit** | Framework | **JUnit 5 (Jupiter)** + **Mockito 5** |
| **Testing — BDD** | Framework | **Cucumber 7** (Gherkin feature files) |
| **Testing — Contract** | Framework | **Spring Cloud Contract 4.x** |
| **Testing — Integration** | Containers | **Testcontainers 1.20.x** (PostgreSQL module) |
| **Testing — Approach** | Methodology | **TDD** (unit/integration), **BDD** (acceptance scenarios) |

### 2.2 Spring Boot 4 Upgrade Path Note

```
// build.gradle.kts — version catalog entry
[versions]
springBoot = "3.4.x"          # current
# springBoot = "4.0.0-SNAPSHOT" # uncomment when GA; validate virtual-thread
#                                  auto-config and Hibernate 7 dialect changes
```

---

## 3. Bounded Contexts & Domain Model

### 3.1 Bounded Context Map

```
┌─────────────────────────────────────────────────────────────────┐
│                    SALES Bounded Context                        │
│                                                                 │
│  Aggregates:  Order, Product (read model)                       │
│  Value Objects: OrderLine, Money, OrderStatus                   │
│  Domain Events: OrderPlaced, OrderConfirmed, OrderCancelled,    │
│                 ReturnRequested, ReturnCompleted                 │
│  Domain Services: PurchaseOrchestrationService                  │
└──────────────────────────┬──────────────────────────────────────┘
                           │ ACL (Anti-Corruption Layer)
          ┌────────────────┴────────────────┐
          ▼                                 ▼
┌─────────────────────┐         ┌──────────────────────────┐
│  ACCOUNT BC         │         │  INVENTORY BC            │
│                     │         │                          │
│  Aggregates:        │         │  Aggregates:             │
│    CreditCard       │         │    StockItem             │
│  Value Objects:     │         │  Value Objects:          │
│    Money, AuthCode  │         │    Quantity, SKU         │
│    TransactionId    │         │  Domain Events:          │
│  Domain Events:     │         │    StockReserved,        │
│    AmountAuthorized │         │    StockDeducted,        │
│    PaymentCharged   │         │    StockRestored         │
│    PaymentRefunded  │         │                          │
│    AuthReleased     │         │                          │
└─────────────────────┘         └──────────────────────────┘
```

### 3.2 Domain Model — Sales Service

```java
// Aggregate Root
public final class Order {
    private final OrderId id;
    private final CustomerId customerId;
    private final List<OrderLine> lines;       // Value Object collection
    private OrderStatus status;                // Enum Value Object
    private final Money totalAmount;           // Value Object
    private int version;                       // optimistic lock carrier
    private final List<DomainEvent> events;

    // Pure domain behaviour — NO JPA annotations, NO DB concerns
    public void confirm() { ... }
    public void cancel(CancellationReason reason) { ... }
    public void requestReturn(ReturnReason reason) { ... }
    public List<DomainEvent> pullEvents() { ... }
}

// Value Objects (immutable records)
public record OrderId(UUID value) {}
public record CustomerId(UUID value) {}
public record Money(BigDecimal amount, Currency currency) {
    public Money add(Money other) { ... }
    public Money subtract(Money other) { ... }
}
public record OrderLine(SKU sku, Quantity quantity, Money unitPrice) {}
public record SKU(String value) {}
public record Quantity(int value) {
    public Quantity { if (value < 0) throw new InvalidQuantityException(value); }
}

public enum OrderStatus { PENDING, AUTHORIZED, CONFIRMED, CANCELLED, RETURN_REQUESTED, RETURNED }
```

### 3.3 Domain Model — Account Service

```java
public final class CreditCard {
    private final CreditCardId id;
    private final CustomerId customerId;
    private Money availableCredit;
    private Money reservedAmount;
    private int version;

    public AuthCode authorize(Money amount) { ... }   // pre-authorize
    public TransactionId charge(AuthCode authCode) { ... }
    public void release(AuthCode authCode) { ... }    // compensation
    public void refund(TransactionId txId, Money amount) { ... }
}

public record AuthCode(UUID value) {}
public record TransactionId(UUID value) {}
```

### 3.4 Domain Model — Inventory Service

```java
public final class StockItem {
    private final StockItemId id;
    private final SKU sku;
    private Quantity onHand;
    private Quantity reserved;
    private int version;

    public ReservationId reserve(Quantity qty) { ... }
    public void deduct(ReservationId reservationId) { ... }
    public void restore(Quantity qty) { ... }         // compensation / return
    public boolean canFulfil(Quantity qty) { ... }
}
```

---

## 4. Hexagonal Architecture Layout

Each microservice follows the **same hexagonal structure**:

```
service-<name>/
├── domain/                          # Pure domain — ZERO framework dependencies
│   ├── model/                       # Aggregates, Value Objects, Enums
│   ├── event/                       # Domain Events (plain Java records)
│   ├── exception/                   # Domain Exceptions
│   ├── port/
│   │   ├── inbound/                 # Use-case interfaces (Primary Ports)
│   │   │   └── PurchaseProductUseCase.java
│   │   └── outbound/                # Repository & external service interfaces (Secondary Ports)
│   │       ├── OrderRepository.java
│   │       └── AccountServicePort.java
│   └── service/                     # Domain Services (stateless, pure logic)
│
├── application/                     # Orchestration — depends on domain only
│   └── usecase/                     # Use-case implementations
│       └── PurchaseProductService.java
│
└── adapter/                         # Framework-specific — depends on application + domain
    ├── inbound/
    │   └── rest/                    # Spring MVC Controllers (Primary Adapters)
    │       ├── SalesController.java
    │       └── dto/                 # Request/Response DTOs
    ├── outbound/
    │   ├── persistence/             # JPA Repositories + Mappers (Secondary Adapters)
    │   │   ├── entity/              # JPA @Entity classes (table records)
    │   │   ├── repository/          # Spring Data JPA interfaces
    │   │   └── mapper/              # Domain ↔ Entity mappers (ACL)
    │   └── client/                  # REST clients to other services
    │       ├── AccountServiceClient.java
    │       └── InventoryServiceClient.java
```

### 4.1 Dependency Rule

```
adapter → application → domain
                ↑
         (no reverse dependency)
```

---

## 5. Relational Data Model (Customer Schema — Immutable)

> **Policy**: The schemas below are treated as **immutable contracts**. No DDL changes are permitted. Domain objects are kept persistence-free. All translation is handled by the mapper layer (§6).

### 5.1 Sales Schema (`sales`)

```sql
CREATE SCHEMA IF NOT EXISTS sales;

CREATE TABLE sales.orders (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id     UUID        NOT NULL,
    status          VARCHAR(30) NOT NULL,
    total_amount    NUMERIC(15,2) NOT NULL,
    currency        CHAR(3)     NOT NULL DEFAULT 'TWD',
    version         INTEGER     NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_order_status CHECK (
        status IN ('PENDING','AUTHORIZED','CONFIRMED','CANCELLED',
                   'RETURN_REQUESTED','RETURNED')
    )
);

CREATE TABLE sales.order_lines (
    id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id    UUID        NOT NULL REFERENCES sales.orders(id),
    sku         VARCHAR(50) NOT NULL,
    quantity    INTEGER     NOT NULL CHECK (quantity > 0),
    unit_price  NUMERIC(15,2) NOT NULL,
    currency    CHAR(3)     NOT NULL DEFAULT 'TWD'
);

CREATE TABLE sales.products (
    sku             VARCHAR(50)   PRIMARY KEY,
    name            VARCHAR(200)  NOT NULL,
    list_price      NUMERIC(15,2) NOT NULL,
    currency        CHAR(3)       NOT NULL DEFAULT 'TWD'
);
```

### 5.2 Account Schema (`account`)

```sql
CREATE SCHEMA IF NOT EXISTS account;

CREATE TABLE account.credit_cards (
    id               UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id      UUID          NOT NULL,
    available_credit NUMERIC(15,2) NOT NULL,
    reserved_amount  NUMERIC(15,2) NOT NULL DEFAULT 0,
    currency         CHAR(3)       NOT NULL DEFAULT 'TWD',
    version          INTEGER       NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE TABLE account.authorizations (
    auth_code       UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    credit_card_id  UUID          NOT NULL REFERENCES account.credit_cards(id),
    amount          NUMERIC(15,2) NOT NULL,
    currency        CHAR(3)       NOT NULL DEFAULT 'TWD',
    status          VARCHAR(20)   NOT NULL,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT chk_auth_status CHECK (status IN ('ACTIVE','CHARGED','RELEASED'))
);

CREATE TABLE account.transactions (
    id              UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    auth_code       UUID          NOT NULL REFERENCES account.authorizations(auth_code),
    credit_card_id  UUID          NOT NULL REFERENCES account.credit_cards(id),
    amount          NUMERIC(15,2) NOT NULL,
    currency        CHAR(3)       NOT NULL DEFAULT 'TWD',
    type            VARCHAR(20)   NOT NULL,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT chk_tx_type CHECK (type IN ('CHARGE','REFUND'))
);
```

### 5.3 Inventory Schema (`inventory`)

```sql
CREATE SCHEMA IF NOT EXISTS inventory;

CREATE TABLE inventory.stock_items (
    id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    sku         VARCHAR(50) NOT NULL UNIQUE,
    on_hand     INTEGER     NOT NULL CHECK (on_hand >= 0),
    reserved    INTEGER     NOT NULL DEFAULT 0 CHECK (reserved >= 0),
    version     INTEGER     NOT NULL DEFAULT 0,
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE inventory.reservations (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    stock_item_id   UUID        NOT NULL REFERENCES inventory.stock_items(id),
    quantity        INTEGER     NOT NULL CHECK (quantity > 0),
    status          VARCHAR(20) NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_reservation_status CHECK (status IN ('ACTIVE','FULFILLED','CANCELLED'))
);
```

---

## 6. Anti-Corruption Mapper Layer Design

### 6.1 Design Principles

| Principle | Implementation |
|-----------|---------------|
| **Domain objects are persistence-free** | No `@Entity`, `@Column`, `@Id` on domain classes |
| **Table records are framework-bound** | JPA `@Entity` classes live exclusively in `adapter.outbound.persistence.entity` |
| **Mapper is the only translation point** | No domain logic in entities; no persistence logic in domain |
| **Aggregate ↔ multiple tables** | One mapper method assembles/disassembles across all related tables in one transaction |
| **Value Objects ↔ column groups** | Mapper constructs VOs from column sets; writes VOs back to column sets |
| **Status Enums ↔ CHECK constraints** | Mapper converts `OrderStatus` enum ↔ `VARCHAR` with explicit mapping table |
| **Optimistic lock version carried through** | `version` field read from entity, set on domain aggregate, written back on save |

### 6.2 JPA Entity Classes (Adapter Layer Only)

```java
// adapter/outbound/persistence/entity/OrderEntity.java
@Entity
@Table(schema = "sales", name = "orders")
@Version  // JPA optimistic lock
public class OrderEntity {
    @Id UUID id;
    UUID customerId;
    String status;          // raw VARCHAR — enum conversion in mapper
    BigDecimal totalAmount;
    String currency;
    @Version int version;   // ← optimistic lock column
    Instant createdAt;
    Instant updatedAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    List<OrderLineEntity> lines;
}

@Entity
@Table(schema = "sales", name = "order_lines")
public class OrderLineEntity {
    @Id UUID id;
    @ManyToOne @JoinColumn(name = "order_id") OrderEntity order;
    String sku;
    int quantity;
    BigDecimal unitPrice;
    String currency;
}
```

### 6.3 Mapper Interface & Implementation

```java
// domain/port/outbound/mapper/OrderMapper.java  (interface in domain — no framework import)
public interface OrderMapper {
    Order toDomain(OrderEntity entity);
    OrderEntity toEntity(Order aggregate);
    void updateEntity(Order aggregate, OrderEntity existingEntity); // for updates
}
```

```java
// adapter/outbound/persistence/mapper/OrderMapperImpl.java
@Component
public class OrderMapperImpl implements OrderMapper {

    @Override
    public Order toDomain(OrderEntity entity) {
        List<OrderLine> lines = entity.getLines().stream()
            .map(l -> new OrderLine(
                new SKU(l.getSku()),
                new Quantity(l.getQuantity()),
                new Money(l.getUnitPrice(), Currency.getInstance(l.getCurrency()))
            ))
            .toList();

        return Order.reconstitute(          // factory method — bypasses invariant checks
            new OrderId(entity.getId()),
            new CustomerId(entity.getCustomerId()),
            lines,
            OrderStatus.valueOf(entity.getStatus()),   // VARCHAR → Enum
            new Money(entity.getTotalAmount(),
                      Currency.getInstance(entity.getCurrency())),
            entity.getVersion()             // ← version carried into domain aggregate
        );
    }

    @Override
    public OrderEntity toEntity(Order aggregate) {
        OrderEntity entity = new OrderEntity();
        entity.setId(aggregate.getId().value());
        entity.setCustomerId(aggregate.getCustomerId().value());
        entity.setStatus(aggregate.getStatus().name());   // Enum → VARCHAR
        entity.setTotalAmount(aggregate.getTotalAmount().amount());
        entity.setCurrency(aggregate.getTotalAmount().currency().getCurrencyCode());
        entity.setVersion(aggregate.getVersion());        // ← version written back

        List<OrderLineEntity> lineEntities = aggregate.getLines().stream()
            .map(l -> {
                OrderLineEntity le = new OrderLineEntity();
                le.setId(UUID.randomUUID());
                le.setOrder(entity);
                le.setSku(l.sku().value());
                le.setQuantity(l.quantity().value());
                le.setUnitPrice(l.unitPrice().amount());
                le.setCurrency(l.unitPrice().currency().getCurrencyCode());
                return le;
            }).toList();

        entity.setLines(lineEntities);
        return entity;
    }

    @Override
    public void updateEntity(Order aggregate, OrderEntity existingEntity) {
        // Only mutable fields updated; id/createdAt preserved
        existingEntity.setStatus(aggregate.getStatus().name());
        existingEntity.setVersion(aggregate.getVersion());  // JPA @Version handles CAS
        existingEntity.setUpdatedAt(Instant.now());
        // lines: orphanRemoval handles deletions; re-map additions
        existingEntity.getLines().clear();
        existingEntity.getLines().addAll(
            aggregate.getLines().stream()
                .map(l -> toLineEntity(l, existingEntity))
                .toList()
        );
    }
}
```

### 6.4 Mapper Design Summary Table

| Mapping Concern | Domain Side | Table Side | Mapper Responsibility |
|----------------|-------------|------------|-----------------------|
| Aggregate root | `Order` (POJO) | `orders` row | `toDomain()` / `toEntity()` |
| Child collection | `List<OrderLine>` (VOs) | `order_lines` rows | Cascade map in same transaction |
| Money Value Object | `Money(amount, currency)` | `total_amount + currency` columns | Decompose/compose two columns |
| Status Enum | `OrderStatus.CONFIRMED` | `'CONFIRMED'` VARCHAR | `Enum.name()` ↔ `Enum.valueOf()` |
| Optimistic Lock | `int version` field on aggregate | `version INTEGER` column | Read on load → set on domain; write on save via `@Version` |
| Aggregate reconstitution | `Order.reconstitute(...)` static factory | N/A | Mapper calls reconstitute, not constructor, to skip creation invariants |
| New aggregate creation | `Order.create(...)` static factory | INSERT | Mapper calls create factory, then `toEntity()` |

### 6.5 Repository Adapter (Wiring Mapper + Spring Data)

```java
// adapter/outbound/persistence/OrderRepositoryAdapter.java
@Repository
@Transactional
public class OrderRepositoryAdapter implements OrderRepository {  // domain port

    private final OrderJpaRepository jpa;   // Spring Data JPA interface
    private final OrderMapper mapper;

    @Override
    public Optional<Order> findById(OrderId id) {
        return jpa.findById(id.value()).map(mapper::toDomain);
    }

    @Override
    public Order save(Order aggregate) {
        OrderEntity entity = jpa.findById(aggregate.getId().value())
            .map(existing -> { mapper.updateEntity(aggregate, existing); return existing; })
            .orElseGet(() -> mapper.toEntity(aggregate));
        OrderEntity saved = jpa.save(entity);   // @Version triggers OptimisticLockException
        return mapper.toDomain(saved);
    }
}
```

---

## 7. API Specifications

### 7.1 Sales Service (`/api/v1/sales`)

| Method | Path | Description | Request Body | Response |
|--------|------|-------------|-------------|----------|
| `GET` | `/products/{sku}/stock` | Query product stock | — | `StockResponse` |
| `POST` | `/orders` | Purchase product | `PurchaseRequest` | `OrderResponse` |
| `POST` | `/orders/{orderId}/returns` | Return product | `ReturnRequest` | `ReturnResponse` |

```json
// POST /api/v1/sales/orders — PurchaseRequest
{
  "customerId": "uuid",
  "lines": [
    { "sku": "IPHONE-17", "quantity": 1 }
  ]
}

// OrderResponse
{
  "orderId": "uuid",
  "status": "CONFIRMED",
  "totalAmount": 30000,
  "currency": "TWD",
  "transactionId": "uuid"
}
```

### 7.2 Account Service (`/api/v1/account`)

| Method | Path | Description |
|--------|------|-------------|
| `POST` | `/authorizations` | Pre-authorize amount |
| `POST` | `/authorizations/{authCode}/charge` | Charge authorized amount |
| `DELETE` | `/authorizations/{authCode}` | Release authorization (compensation) |
| `POST` | `/transactions/{transactionId}/refund` | Refund charged amount |

### 7.3 Inventory Service (`/api/v1/inventory`)

| Method | Path | Description |
|--------|------|-------------|
| `GET` | `/stock/{sku}` | Query stock quantity |
| `POST` | `/stock/{sku}/reservations` | Reserve stock |
| `POST` | `/reservations/{reservationId}/deduct` | Confirm deduction |
| `DELETE` | `/reservations/{reservationId}` | Cancel reservation (compensation) |
| `POST` | `/stock/{sku}/restore` | Restore stock (return flow) |

---

## 8. Apache Camel SAGA Pattern Design

### 8.1 SAGA Participants

```
┌─────────────────────────────────────────────────────────────────┐
│              SAGA Orchestrator (Sales Service — Camel)          │
│                                                                 │
│  Step 1: Authorize Payment     → Compensation: Release Auth     │
│  Step 2: Reserve Inventory     → Compensation: Cancel Reserve   │
│  Step 3: Charge Payment        → Compensation: Refund Payment   │
│  Step 4: Deduct Inventory      → Compensation: Restore Stock    │
│  Step 5: Confirm Order         → (terminal — no compensation)   │
└─────────────────────────────────────────────────────────────────┘
```

### 8.2 Camel Route Definition

```java
// adapter/outbound/camel/PurchaseSagaRoute.java
@Component
public class PurchaseSagaRoute extends RouteBuilder {

    @Override
    public void configure() {
        from("direct:purchase-saga")
            .saga()
                .propagation(SagaPropagation.REQUIRED)
                .option("orderId", body().ognl("request.body.orderId"))

            // Step 1 — Authorize
            .to("direct:authorize-payment")
            .saga().compensation("direct:release-authorization")

            // Step 2 — Reserve Inventory
            .to("direct:reserve-inventory")
            .saga().compensation("direct:cancel-reservation")

            // Step 3 — Charge
            .to("direct:charge-payment")
            .saga().compensation("direct:refund-payment")

            // Step 4 — Deduct Inventory
            .to("direct:deduct-inventory")
            .saga().compensation("direct:restore-stock")

            // Step 5 — Confirm Order (terminal)
            .to("direct:confirm-order")

            .end();

        // Compensation routes
        from("direct:release-authorization")
            .bean(AccountServiceClient.class, "releaseAuthorization");

        from("direct:cancel-reservation")
            .bean(InventoryServiceClient.class, "cancelReservation");

        from("direct:refund-payment")
            .bean(AccountServiceClient.class, "refundPayment");

        from("direct:restore-stock")
            .bean(InventoryServiceClient.class, "restoreStock");
    }
}
```

### 8.3 SAGA State Transitions

```
PENDING ──[authorize OK]──▶ AUTHORIZED ──[reserve OK]──▶ STOCK_RESERVED
    │                           │                              │
    │                    [authorize FAIL]              [reserve FAIL]
    │                           │                              │
    ▼                           ▼                              ▼
CANCELLED ◀──────────── CANCELLED ◀──────── [compensate: release auth] ── CANCELLED

STOCK_RESERVED ──[charge OK]──▶ CHARGED ──[deduct OK]──▶ CONFIRMED
                    │                          │
              [charge FAIL]             [deduct FAIL]
                    │                          │
                    ▼                          ▼
    [compensate: cancel reserve]   [compensate: refund + cancel reserve]
                    │                          │
                    ▼                          ▼
               CANCELLED                  CANCELLED
```

---

## 9. Sequence Diagrams

### 9.1 Scenario 1 — Query Product Stock

```
Consumer          Sales Service         Inventory Service
   │                    │                       │
   │ GET /products/     │                       │
   │   IPHONE-17/stock  │                       │
   │───────────────────▶│                       │
   │                    │ GET /stock/IPHONE-17   │
   │                    │──────────────────────▶│
   │                    │                       │ query stock_items
   │                    │                       │ WHERE sku='IPHONE-17'
   │                    │  200 { onHand: 50 }   │
   │                    │◀──────────────────────│
   │  200 { quantity:50}│                       │
   │◀───────────────────│                       │
```

### 9.2 Scenario 2 — Purchase Product (Happy Path, per-context)

#### 9.2.1 Sales Service — Internal Flow

```
Consumer          SalesController    PurchaseProductService    OrderRepository
   │                    │                    │                       │
   │ POST /orders       │                    │                       │
   │───────────────────▶│                    │                       │
   │                    │ purchase(cmd)      │                       │
   │                    │───────────────────▶│                       │
   │                    │                    │ Order.create(...)     │
   │                    │                    │ save(order)           │
   │                    │                    │──────────────────────▶│
   │                    │                    │ trigger Camel SAGA    │
   │                    │                    │──────┐                │
   │                    │                    │      │ (see E2E)      │
   │                    │                    │◀─────┘                │
   │                    │                    │ order.confirm()       │
   │                    │                    │ save(order)           │
   │                    │                    │──────────────────────▶│
   │  201 OrderResponse │                    │                       │
   │◀───────────────────│                    │                       │
```

#### 9.2.2 Account Service — Authorize Flow

```
Sales/Camel       AccountController    AuthorizePaymentService    CreditCardRepository
     │                   │                      │                        │
     │ POST /authorizations                     │                        │
     │──────────────────▶│                      │                        │
     │                   │ authorize(cmd)        │                        │
     │                   │─────────────────────▶│                        │
     │                   │                      │ findByCustomerId()     │
     │                   │                      │───────────────────────▶│
     │                   │                      │◀───────────────────────│
     │                   │                      │ card.authorize(money)  │
     │                   │                      │ → AuthCode             │
     │                   │                      │ save(card)             │
     │                   │                      │ save(authorization)    │
     │                   │                      │───────────────────────▶│
     │  201 { authCode } │                      │                        │
     │◀──────────────────│                      │                        │
```

#### 9.2.3 Inventory Service — Reserve Flow

```
Sales/Camel       InventoryController    ReserveStockService    StockItemRepository
     │                   │                      │                      │
     │ POST /stock/IPHONE-17/reservations        │                      │
     │──────────────────▶│                      │                      │
     │                   │ reserve(cmd)          │                      │
     │                   │─────────────────────▶│                      │
     │                   │                      │ findBySku(sku)       │
     │                   │                      │─────────────────────▶│
     │                   │                      │◀─────────────────────│
     │                   │                      │ item.reserve(qty)    │
     │                   │                      │ → ReservationId      │
     │                   │                      │ save(item)           │
     │                   │                      │ save(reservation)    │
     │                   │                      │─────────────────────▶│
     │ 201{reservationId}│                      │                      │
     │◀──────────────────│                      │                      │
```

### 9.3 End-to-End (E2E) — Full Purchase Business Flow

```
Consumer    SalesCtrl   PurchaseSvc   CamelSAGA   AccountSvc   InventorySvc   OrderRepo
   │            │             │            │            │              │            │
   │ POST       │             │            │            │              │            │
   │ /orders    │             │            │            │              │            │
   │───────────▶│             │            │            │              │            │
   │            │ purchase()  │            │            │              │            │
   │            │────────────▶│            │            │              │            │
   │            │             │ Order      │            │              │            │
   │            │             │ .create()  │            │              │            │
   │            │             │ save(PENDING)           │              │            │
   │            │             │────────────────────────────────────────────────────▶│
   │            │             │            │            │              │            │
   │            │             │ startSAGA()│            │              │            │
   │            │             │───────────▶│            │              │            │
   │            │             │            │            │              │            │
   │            │             │            │ ①POST /authorizations     │            │
   │            │             │            │───────────▶│              │            │
   │            │             │            │            │ authorize()  │            │
   │            │             │            │            │ card.authorize(30000 TWD) │
   │            │             │            │            │ save(card+auth)           │
   │            │             │            │ 201{authCode}             │            │
   │            │             │            │◀───────────│              │            │
   │            │             │            │            │              │            │
   │            │             │            │ ②POST /stock/IPHONE-17/reservations    │
   │            │             │            │────────────────────────────▶           │
   │            │             │            │            │              │ reserve()  │
   │            │             │            │            │              │ item.reserve(qty)
   │            │             │            │            │              │ save(item+reservation)
   │            │             │            │ 201{reservationId}        │            │
   │            │             │            │◀────────────────────────── │            │
   │            │             │            │            │              │            │
   │            │             │            │ ③POST /authorizations/{authCode}/charge│
   │            │             │            │───────────▶│              │            │
   │            │             │            │            │ charge()     │            │
   │            │             │            │            │ card.charge(authCode)     │
   │            │             │            │            │ save(card+tx)│            │
   │            │             │            │ 200{transactionId}        │            │
   │            │             │            │◀───────────│              │            │
   │            │             │            │            │              │            │
   │            │             │            │ ④POST /reservations/{id}/deduct        │
   │            │             │            │────────────────────────────▶           │
   │            │             │            │            │              │ deduct()   │
   │            │             │            │            │              │ item.deduct(reservationId)
   │            │             │            │            │              │ save(item+reservation)
   │            │             │            │ 200 OK     │              │            │
   │            │             │            │◀────────────────────────── │            │
   │            │             │            │            │              │            │
   │            │             │ SAGA complete           │              │            │
   │            │             │◀───────────│            │              │            │
   │            │             │            │            │              │            │
   │            │             │ order.confirm()         │              │            │
   │            │             │ save(CONFIRMED)         │              │            │
   │            │             │────────────────────────────────────────────────────▶│
   │            │             │            │            │              │            │
   │ 201{orderId,CONFIRMED,   │            │            │              │            │
   │     transactionId}       │            │            │              │            │
   │◀───────────│             │            │            │              │            │
```

### 9.4 E2E — Purchase Compensation Flow (Inventory Unavailable)

```
Consumer    SalesCtrl   CamelSAGA   AccountSvc   InventorySvc   OrderRepo
   │            │            │            │              │            │
   │ POST /orders            │            │              │            │
   │───────────▶│            │            │              │            │
   │            │ startSAGA()│            │              │            │
   │            │───────────▶│            │              │            │
   │            │            │ ①POST /authorizations     │            │
   │            │            │───────────▶│              │            │
   │            │            │ 201{authCode}             │            │
   │            │            │◀───────────│              │            │
   │            │            │            │              │            │
   │            │            │ ②POST /stock/IPHONE-17/reservations    │
   │            │            │────────────────────────────▶           │
   │            │            │ 409 INSUFFICIENT_STOCK    │            │
   │            │            │◀────────────────────────── │            │
   │            │            │            │              │            │
   │            │            │ SAGA COMPENSATE           │            │
   │            │            │            │              │            │
   │            │            │ ①COMP: DELETE /authorizations/{authCode}
   │            │            │───────────▶│              │            │
   │            │            │            │ card.release(authCode)    │
   │            │            │            │ save(card)   │            │
   │            │            │ 204 OK     │              │            │
   │            │            │◀───────────│              │            │
   │            │            │            │              │            │
   │            │ SAGA failed │            │              │            │
   │            │◀───────────│            │              │            │
   │            │ order.cancel()          │              │            │
   │            │ save(CANCELLED)         │              │            │
   │            │────────────────────────────────────────────────────▶│
   │ 422 { reason: INSUFFICIENT_STOCK }   │              │            │
   │◀───────────│            │            │              │            │
```

---

## 10. Testing Strategy

### 10.1 Test Pyramid

```
        ┌──────────────────────┐
        │   E2E / BDD Tests    │  ← Cucumber + Testcontainers (full stack)
        │   (few, slow)        │
        ├──────────────────────┤
        │  Contract Tests      │  ← Spring Cloud Contract (per service pair)
        ├──────────────────────┤
        │  Integration Tests   │  ← Testcontainers + PostgreSQL
        ├──────────────────────┤
        │  Unit Tests          │  ← JUnit 5 + Mockito (domain + application)
        │  (many, fast)        │
        └──────────────────────┘
```

### 10.2 Unit Tests (TDD)

```java
// domain/model/OrderTest.java
class OrderTest {

    @Test
    @DisplayName("Order should transition to CONFIRMED when confirm() is called on AUTHORIZED order")
    void shouldConfirmAuthorizedOrder() {
        // Given
        Order order = Order.create(new CustomerId(UUID.randomUUID()),
            List.of(new OrderLine(new SKU("IPHONE-17"), new Quantity(1),
                                  new Money(BigDecimal.valueOf(30000), Currency.getInstance("TWD")))));
        order.authorize();

        // When
        order.confirm();

        // Then
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(order.pullEvents())
            .hasSize(1)
            .first().isInstanceOf(OrderConfirmed.class);
    }

    @Test
    @DisplayName("Quantity should reject negative values")
    void shouldRejectNegativeQuantity() {
        assertThatThrownBy(() -> new Quantity(-1))
            .isInstanceOf(InvalidQuantityException.class);
    }
}
```

### 10.3 BDD Acceptance Tests (Cucumber)

```gherkin
# features/purchase_product.feature
Feature: Purchase Product
  As a consumer
  I want to purchase an iPhone 17
  So that I can receive the product

  Background:
    Given the product "IPHONE-17" has 10 units in stock
    And the customer has a credit card with 50000 TWD available credit

  Scenario: Successful purchase
    When the consumer purchases 1 unit of "IPHONE-17"
    Then the order status should be "CONFIRMED"
    And the credit card available credit should be 20000 TWD
    And the stock for "IPHONE-17" should be 9 units

  Scenario: Purchase fails due to insufficient stock
    Given the product "IPHONE-17" has 0 units in stock
    When the consumer purchases 1 unit of "IPHONE-17"
    Then the order status should be "CANCELLED"
    And the credit card available credit should be 50000 TWD
    And the error reason should be "INSUFFICIENT_STOCK"
```

### 10.4 Spring Cloud Contract

```groovy
// contracts/sales-to-account/authorize_payment.groovy
Contract.make {
    description "Sales service authorizes payment via Account service"
    request {
        method POST()
        url '/api/v1/account/authorizations'
        headers { contentType(applicationJson()) }
        body([
            customerId: $(consumer(regex('[0-9a-f-]{36}')), producer('550e8400-e29b-41d4-a716-446655440000')),
            amount: 30000,
            currency: 'TWD'
        ])
    }
    response {
        status 201
        body([
            authCode: $(producer(regex('[0-9a-f-]{36}')), consumer('auth-code-uuid'))
        ])
    }
}
```

### 10.5 Testcontainers Integration Test

```java
@SpringBootTest
@Testcontainers
class OrderRepositoryAdapterIT {

    @Container
    static PostgreSQLContainer<?> postgres =
        new PostgreSQLContainer<>("postgres:16")
            .withInitScript("db/migration/sales-schema.sql");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired OrderRepositoryAdapter repository;

    @Test
    void shouldPersistAndReconstituteDomainAggregate() {
        Order order = Order.create(...);
        Order saved = repository.save(order);
        Order found = repository.findById(saved.getId()).orElseThrow();

        assertThat(found.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(found.getVersion()).isEqualTo(0);
        assertThat(found.getLines()).hasSize(1);
    }

    @Test
    void shouldThrowOptimisticLockExceptionOnConcurrentUpdate() {
        Order order = repository.save(Order.create(...));
        Order copy1 = repository.findById(order.getId()).orElseThrow();
        Order copy2 = repository.findById(order.getId()).orElseThrow();

        copy1.confirm();
        repository.save(copy1);

        copy2.confirm();
        assertThatThrownBy(() -> repository.save(copy2))
            .isInstanceOf(OptimisticLockingFailureException.class);
    }
}
```

---

## 11. Mono Repo Structure

```
product-sales-app/                          ← Git root
├── settings.gradle.kts
├── build.gradle.kts                        ← root build (shared deps, plugins)
├── gradle/
│   └── libs.versions.toml                  ← version catalog
│
├── services/
│   ├── sales-service/
│   │   ├── build.gradle.kts
│   │   └── src/
│   │       ├── main/java/com/example/sales/
│   │       │   ├── domain/
│   │       │   │   ├── model/
│   │       │   │   ├── event/
│   │       │   │   ├── exception/
│   │       │   │   ├── port/
│   │       │   │   │   ├── inbound/
│   │       │   │   │   └── outbound/
│   │       │   │   └── service/
│   │       │   ├── application/
│   │       │   │   └── usecase/
│   │       │   └── adapter/
│   │       │       ├── inbound/rest/
│   │       │       └── outbound/
│   │       │           ├── persistence/
│   │       │           │   ├── entity/
│   │       │           │   ├── repository/
│   │       │           │   └── mapper/
│   │       │           ├── client/
│   │       │           └── camel/
│   │       ├── test/java/...
│   │       └── test/resources/
│   │           ├── features/               ← Cucumber .feature files
│   │           └── contracts/              ← Spring Cloud Contract stubs
│   │
│   ├── account-service/
│   │   └── src/main/java/com/example/account/
│   │       ├── domain/ ...
│   │       ├── application/ ...
│   │       └── adapter/ ...
│   │
│   └── inventory-service/
│       └── src/main/java/com/example/inventory/
│           ├── domain/ ...
│           ├── application/ ...
│           └── adapter/ ...
│
├── shared/
│   ├── domain-primitives/                  ← shared VOs (Money, SKU) if needed
│   └── test-support/                       ← shared Testcontainers base classes
│
└── db/
    ├── sales/
    │   └── V1__initial_schema.sql
    ├── account/
    │   └── V1__initial_schema.sql
    └── inventory/
        └── V1__initial_schema.sql
```

### 11.1 Root Version Catalog (`libs.versions.toml`)

```toml
[versions]
java = "23"
springBoot = "3.4.x"
springCloud = "2024.0.x"
camel = "4.8.x"
junit = "5.11.x"
testcontainers = "1.20.x"
cucumber = "7.18.x"
mockito = "5.x"
postgresql = "42.7.x"
hibernate = "7.0.x"

[libraries]
spring-boot-starter-web        = { module = "org.springframework.boot:spring-boot-starter-web" }
spring-boot-starter-data-jpa   = { module = "org.springframework.boot:spring-boot-starter-data-jpa" }
camel-spring-boot-starter      = { module = "org.apache.camel.springboot:camel-spring-boot-starter", version.ref = "camel" }
camel-saga                     = { module = "org.apache.camel:camel-saga", version.ref = "camel" }
spring-cloud-contract-verifier = { module = "org.springframework.cloud:spring-cloud-contract-verifier" }
testcontainers-postgresql       = { module = "org.testcontainers:postgresql", version.ref = "testcontainers" }
cucumber-spring                = { module = "io.cucumber:cucumber-spring", version.ref = "cucumber" }
junit-jupiter                  = { module = "org.junit.jupiter:junit-jupiter", version.ref = "junit" }
```

---

## 12. Non-Functional Requirements

| Category | Requirement | Target |
|----------|-------------|--------|
| **Performance** | Purchase API p99 latency | < 2 seconds (excluding network) |
| **Availability** | Each service uptime | 99.9% |
| **Concurrency** | Virtual Threads (Java 23) | Enabled via `spring.threads.virtual.enabled=true` |
| **Optimistic Locking** | Conflict retry | Max 3 retries with exponential backoff |
| **SAGA Timeout** | Max SAGA duration before auto-compensate | 30 seconds |
| **Idempotency** | All POST endpoints | Idempotency-Key header required; deduplicated within 24h |
| **Structured Logging** | Format | JSON with `traceId`, `spanId`, `orderId`, `customerId` in MDC |
| **Database Migrations** | Tool | Flyway 10.x; scripts in `db/<service>/` |
| **Code Coverage** | Minimum | Domain layer: 90%; Application layer: 80% |
| **Contract Tests** | CI gate | Contract tests must pass before service deployment |

---

## Appendix A — Open Items Tracker

| ID | Item | Owner | Status |
|----|------|-------|--------|
| F-01 | ORM confirmation | Customer | ⏳ Pending |
| F-02 | Auth mechanism | Customer | ⏳ Pending |
| F-03 | Async messaging for SAGA | Customer | ⏳ Pending |
| F-04 | Spring Boot 4 vs 3.4.x | Customer | ⏳ Pending |
| F-05 | Camel SAGA coordinator type | Customer | ⏳ Pending |
| F-06 | Service discovery / gateway | Customer | ⏳ Pending |
| F-07 | Log aggregation platform | Customer | ⏳ Pending |
| F-08 | Distributed tracing exporter | Customer | ⏳ Pending |
| F-09 | Contract test direction | Customer | ⏳ Pending |
| F-10 | DB isolation strategy | Customer | ⏳ Pending |
| F-11 | Optimistic locking confirmation | Customer | ⏳ Pending |
| F-12 | Return flow business rules | Customer | ⏳ Pending |

---

*Document version: 1.0 — Awaiting customer confirmation on flagged items before detailed design phase begins.*