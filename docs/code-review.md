# Code Review Report

## Summary

The generated code is reviewed against the Technical Requirements Document (TRD). Several critical deviations and numerous lesser issues are identified below.

---

## ERROR Severity Findings

### ERR-01: Wrong Build Tool — Maven Used Instead of Gradle (Kotlin DSL)

**File:** `pom.xml`
**Requirement:** Section 2.1 — *"Build Tool: Gradle 8.x (Kotlin DSL `build.gradle.kts`)"*

The generated code uses a Maven `pom.xml`. The TRD explicitly mandates Gradle 8.x with Kotlin DSL. This is a hard architectural constraint, not a preference.

**Required:** Replace `pom.xml` with a `settings.gradle.kts` + root `build.gradle.kts` + per-subproject `build.gradle.kts` files in a multi-project Gradle layout.

---

### ERR-02: Wrong Spring Boot Version — 4.1.0 Used Instead of 3.4.x

**File:** `pom.xml`, line 8
```xml
<version>4.1.0</version>
```
**Requirement:** Section 2.1 and F-04 — *"Spring Boot 3.4.x (latest stable); document notes 'upgrade to 4.x when GA'"*

The TRD explicitly confirms Spring Boot **3.4.x**. Spring Boot 4.x is not yet GA per the TRD's knowledge cut-off. Ironically, the orchestrator comment (`PurchaseSagaOrchestrator.java`) references "Spring Boot 4.1" as the reason Camel is incompatible, which is internally inconsistent — the code uses 4.1 in the POM but the comment treats it as a constraint. This is a self-contradicting error.

**Required:** Downgrade to `spring-boot-starter-parent:3.4.x`.

---

### ERR-03: Mono-Repo Multi-Service Structure Not Implemented

**Requirement:** Section 11 — *"Mono Repo Structure"*, Section 1 — Three distinct services: `sales-service`, `account-service`, `inventory-service`

The generated code is a single flat Spring Boot application with all three bounded contexts collapsed into one deployable JAR. The TRD mandates:
- A mono-repo with **separate Gradle subprojects** per service
- Each service has its own `main` class, its own schema, its own database connection
- Inter-service communication via **REST calls** (Camel SAGA orchestration over REST)

**Current state:** All code lives under `com.example.sales.*` in one application. `SalesApplication.java` is the only entry point. There are no `AccountApplication` or `InventoryApplication` classes.

**Impact:** The entire architecture is wrong. The SAGA pattern as described in Section 8 requires network calls between services; the current implementation is in-process method calls, which eliminates the distributed consistency problem the SAGA is meant to solve.

---

### ERR-04: Apache Camel SAGA Not Implemented

**Requirement:** Section 8 — *"Apache Camel SAGA Pattern Design"*, F-05 — *"Camel SAGA with LRA coordinator via MicroProfile LRA"*

The `PurchaseSagaOrchestrator` is a plain Spring `@Service` with try/catch compensation. There is no:
- `camel-spring-boot-starter` dependency
- `camel-lra` or MicroProfile LRA dependency
- Camel `RouteBuilder` with `.saga()` / `.compensation()` / `.completion()` DSL
- LRA coordinator configuration

The comment in `PurchaseSagaOrchestrator.java` attempts to justify this as a "fallback" due to Camel incompatibility with Spring Boot 4.1 — but this is circular reasoning created by ERR-02 (using the wrong Spring Boot version). With the correct Spring Boot 3.4.x, Camel SAGA is fully supported.

**Required:** Add `camel-spring-boot-starter`, `camel-lra`, implement `RouteBuilder` with proper SAGA DSL.

---

### ERR-05: No Schema Separation Per Service

**Requirement:** F-10 — *"Separate PostgreSQL schema per service within one PostgreSQL instance"*

**File:** `application.properties`, `AbstractPostgresTest.java`

There is a single datasource pointing to a single schema (`sales`). The TRD requires three schemas: `sales_db`, `acct_db`, `inv_db` (as shown in the architecture diagram in Section 1).

**Required:** Each service must configure its own `spring.datasource` pointing to its dedicated schema, with schema-qualified table names or `spring.jpa.properties.hibernate.default_schema`.

---

### ERR-06: No Database Migration Tool

**Requirement:** Implied by production-grade constraints; `spring.jpa.hibernate.ddl-auto=update` is explicitly an anti-pattern for production.

**File:** `application.properties`, `src/test/resources/application.properties`

```properties
spring.jpa.hibernate.ddl-auto=update
```

The TRD references PostgreSQL 16 as the RDBMS and a production-grade system. `ddl-auto=update` is dangerous in production (cannot drop columns, silent schema drift). The standard for this stack is **Flyway** or **Liquibase**. Neither is present in the dependencies.

**Required:** Add Flyway/Liquibase, set `ddl-auto=validate` or `none`, provide migration scripts.

---

### ERR-07: No Authentication / Authorization Layer

**Requirement:** F-02 — Listed as a confirmation item; even if MVP has no auth, the TRD requires explicit confirmation and documentation of the decision.

No security configuration, no `spring-boot-starter-security`, no API key filter, no JWT validation. The REST endpoints are fully open. This must be explicitly addressed (even if the decision is "none for MVP"), not silently omitted.

---

## WARNING Severity Findings

### WARN-01: `StockQueryTest` Has State Pollution Risk

**File:** `src/test/java/com/example/sales/StockQueryTest.java`

```java
inventoryPort.increment("iPhone 17", 50);
int qty = salesUseCase.queryStock("iPhone 17");
assertEquals(50, qty);
```

If another test has previously incremented `"iPhone 17"`, this assertion will fail. Tests share the same Testcontainer database with no rollback between tests (`@Transactional` is not used on test methods, and `@SpringBootTest` does not auto-rollback). The assertion should use `>=50` or the test should seed a unique product name, or use `@Transactional` + `@Rollback`.

---

### WARN-02: `ChargeFailureCompensationTest` — `@TestConfiguration` Bean May Not Override Correctly

**File:** `src/test/java/com/example/sales/ChargeFailureCompensationTest.java`

The `@TestConfiguration` with `@Primary` `PaymentPort` bean is declared as a static inner class. In `@SpringBootTest`, inner `@TestConfiguration` classes are only picked up if the test class is annotated with `@Import(ChargeFailureCompensationTest.FailingChargeConfig.class)` or if it is a top-level `@TestConfiguration`. Without `@Import`, the inner configuration may be silently ignored, causing the real `PaymentAdapter` to be used and the test to pass for the wrong reason.

**Required:** Add `@Import(ChargeFailureCompensationTest.FailingChargeConfig.class)` to the test class.

---

### WARN-03: `Product.unitPrice()` Falls Back Silently for Unknown Products

**File:** `src/main/java/com/example/sales/sales/domain/Product.java`

```java
// Default catalogue price for any other known product.
return Money.of(30_000);
```

Any unknown product name silently returns TWD 30,000. This will cause incorrect billing for products not in the catalogue. Should throw `ProductNotFoundException` or `IllegalArgumentException` for unknown products.

---

### WARN-04: `InventoryPortDefaults.java` Is Dead Code

**File:** `src/main/java/com/example/sales/inventory/application/InventoryPortDefaults.java`

```java
public interface InventoryPortDefaults {
    // intentionally empty placeholder (kept to preserve file count clarity)
}
```

This file serves no purpose. "Preserve file count clarity" is not a valid engineering reason. It adds noise and confusion to the codebase.

---

### WARN-05: `StockRepositoryAdapter.save()` Loses Optimistic Locking Version

**File:** `src/main/java/com/example/sales/inventory/adapter/out/persistence/StockRepositoryAdapter.java`

```java
StockItemEntity entity = jpa.findByProductName(item.getProductName())
        .orElseGet(() -> new StockItemEntity(item.getProductName(), item.getQuantity()));
entity.setQuantity(item.getQuantity());
jpa.save(entity);
return item;
```

**Requirement:** F-11 — *"Optimistic locking confirmed as best practice for inventory/account"*

The domain `StockItem` object does not carry the `@Version` value. When `save()` is called, the adapter fetches the entity (with its version), updates it, and saves — this works correctly **only if** the entity is fetched and modified within the same persistence context. However, the domain object `StockItem` is detached from the version tracking. If the flow is: fetch → map to domain → business logic → map back → save, and the entity is re-fetched in `save()`, the version from the original fetch is discarded, defeating optimistic locking. The version must be threaded through the domain object or the entity must remain managed throughout the transaction.

---

### WARN-06: Return Flow Compensation Is Incomplete

**File:** `src/main/java/com/example/sales/sales/application/PurchaseSagaOrchestrator.java`

```java
} catch (RuntimeException ex) {
    return ReturnResult.fail(ex.getMessage() + (refunded ? " (refund issued, restock failed)" : ""));
}
```

**Requirement:** F-12 — Return flow compensation rules not fully specified, but the current implementation does not attempt to reverse the refund if `increment` fails. The error message acknowledges "refund issued, restock failed" but takes no compensating action. This leaves the system in an inconsistent state (money returned, stock not restored). At minimum, this should be logged as a dead-letter/manual intervention case, and the TRD gap (F-12) should be surfaced.

---

### WARN-07: No Distributed Tracing or Structured Logging

**Requirement:** F-07 (logging aggregation), F-08 (distributed tracing — OpenTelemetry + Jaeger/Zipkin)

No `micrometer-tracing`, no `opentelemetry` dependency, no MDC correlation IDs, no structured logging configuration. For a multi-service SAGA, trace propagation across service boundaries is critical for debugging compensation failures.

---

### WARN-08: `InventoryController` Exposes Internal Increment Endpoint Without Guard

**File:** `src/main/java/com/example/sales/inventory/adapter/in/web/InventoryController.java`

```java
@PostMapping("/increment")
public void increment(@RequestParam("product") String product,
                      @RequestParam("quantity") int quantity) {
```

This endpoint allows arbitrary stock increments with no authentication, no input validation (negative quantity?), and no authorization. Combined with ERR-07, this is a data integrity risk.

---

### WARN-09: No Contract Tests

**Requirement:** Section 10 — *"Testing Strategy"*, F-09 — *"Contract Testing direction (Pact / Spring Cloud Contract)"*

No consumer-driven or producer-driven contract tests are present. The TRD explicitly lists contract testing as part of the testing strategy.

---

### WARN-10: `application.properties` Missing Required Datasource Configuration

**File:** `src/main/resources/application.properties`

```properties
spring.jpa.hibernate.ddl-auto=update
spring.jpa.open-in-view=false
```

No `spring.datasource.url`, `spring.datasource.username`, `spring.datasource.password`, or `spring.datasource.driver-class-name`. The application cannot start without these. They may be expected via environment variables, but there is no documentation, no `application.yml` with placeholders, and no Docker Compose / Kubernetes manifest provided.

---

## INFO Severity Findings

### INFO-01: `Money` Currency Field Is Unused

**File:** `src/main/java/com/example/sales/account/domain/Money.java`

```java
public static final String CURRENCY = "TWD";
```

The `CURRENCY` constant is declared but never used in validation or serialization. If currency is fixed to TWD (BR-09), this should be enforced (e.g., in `PaymentEntity` or API responses).

---

### INFO-02: `PaymentEntity` Missing `getCardId()` Accessor

**File:** `src/main/java/com/example/sales/account/adapter/out/persistence/PaymentEntity.java`

`cardId` field has no getter. While not currently needed externally, this is inconsistent with `getAuthId()` and `getStatus()` being exposed, and will cause issues if auditing or refund-by-authId flows are added.

---

### INFO-03: `InventoryQuerySupport` Interface Is Unused

**File:** `src/main/java/com/example/sales/inventory/application/InventoryQuerySupport.java`

`InventoryService` does not implement `InventoryQuerySupport`. `InventoryAvailability` is used instead. This interface is orphaned.

---

### INFO-04: No `@Transactional` Boundary on SAGA Orchestrator

**File:** `src/main/java/com/example/sales/sales/application/PurchaseSagaOrchestrator.java`

The `purchase()` method calls multiple transactional services. Each service method runs in its own transaction. There is no outer transaction wrapping the SAGA steps (which is correct for a SAGA — you do NOT want a distributed transaction). However, this should be explicitly documented with `@Transactional(propagation = NOT_SUPPORTED)` or similar to make the intent clear and prevent accidental transaction propagation if the call stack changes.

---

### INFO-05: Test Class Naming Inconsistency

Test classes use both `*Test` and `*Tests` conventions inconsistently (all use `*Test` here, which is fine), but `AbstractPostgresTest` is not a test itself — it should be named `AbstractPostgresTestSupport` or `PostgresTestBase` to avoid Surefire/Gradle test runner attempting to execute it directly.

---

## Recommended Decision

```
DECISION: REJECT — DO NOT MERGE
```

**Rationale:**

The generated code contains **7 ERROR-level findings**, all of which represent fundamental deviations from confirmed architectural constraints:

1. Wrong build tool (Maven vs. Gradle Kotlin DSL) — ERR-01
2. Wrong Spring Boot version (4.1.0 vs. 3.4.x) — ERR-02
3. Single-application monolith instead of three separate microservices — ERR-03
4. Apache Camel SAGA not implemented — ERR-04
5. No schema separation per service — ERR-05
6. No database migration tooling (`ddl-auto=update` in production config) — ERR-06
7. No authentication/authorization — ERR-07

ERR-03 and ERR-04 alone represent a complete architectural mismatch. The code does not implement the distributed SAGA pattern described in Section 8; it implements an in-process orchestrator with try/catch, which solves a fundamentally different problem. The compensation logic is correct in spirit but is not a SAGA — it provides no durability guarantees across process failures.

**Minimum remediation required before re-review:**
- Restructure as Gradle multi-project mono-repo with three Spring Boot applications
- Downgrade to Spring Boot 3.4.x
- Implement Apache Camel SAGA with LRA coordinator
- Add per-service schema configuration
- Replace `ddl-auto=update` with Flyway migrations
- Address WARN-02 (test configuration override) and WARN-05 (optimistic locking bypass)