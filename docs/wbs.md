# Work Breakdown Structure — Product Sales Application

**Document Version:** 1.0
**Based On:** Business Requirements Document Draft v0.1
**Prepared By:** Delivery Lead
**Date:** 2025-07-11

---

## Table of Contents

1. [WBS Overview](#1-wbs-overview)
2. [Epic & Story Map](#2-epic--story-map)
3. [Full WBS Decomposition](#3-full-wbs-decomposition)
4. [Dependency Register](#4-dependency-register)
5. [Task-to-Technical-Constraint Mapping](#5-task-to-technical-constraint-mapping)
6. [Open Questions — Delivery Impact](#6-open-questions--delivery-impact)
7. [Definition of Done](#7-definition-of-done)

---

## 1. WBS Overview

```
Product Sales Application
│
├── EP-0  · Foundation & Cross-Cutting
├── EP-1  · Product Enquiry
├── EP-2  · Product Purchase (SAGA)
├── EP-3  · Product Return (SAGA)
└── EP-4  · Quality, Observability & Release
```

Three microservices participate across all epics:

| Code | Service | Primary Role |
|---|---|---|
| SVC-S | Sales | Orchestrator — owns all SAGA coordination |
| SVC-A | Account | Credit-card pre-auth, charge, refund |
| SVC-I | Inventory | Stock enquiry, deduction, increment |

---

## 2. Epic & Story Map

| Epic | User Story | Business Rules | BDD Features |
|---|---|---|---|
| EP-0 Foundation | — | BR-08, BR-09 | — |
| EP-1 Product Enquiry | US-01 | — | Feature: Product Stock Enquiry |
| EP-2 Product Purchase | US-02, US-03 | BR-01–BR-06 | Feature: Product Purchase |
| EP-3 Product Return | US-04 | BR-07, BR-05 | Feature: Product Return *(pending OQ-01)* |
| EP-4 Quality & Release | — | All | All |

---

## 3. Full WBS Decomposition

---

### EP-0 · Foundation & Cross-Cutting

> **Goal:** Establish the technical skeleton all three services share before feature work begins.

---

#### STORY-0.1 · Service Scaffolding

*As a development team, we need three independently deployable microservice skeletons so that feature teams can work in parallel.*

| Task ID | Task Description | Owner Service | Notes |
|---|---|---|---|
| T-0.1.1 | Create repository structure (mono-repo or poly-repo decision) | All | Requires ADR |
| T-0.1.2 | Scaffold SVC-S (Sales) service skeleton with health endpoint | SVC-S | |
| T-0.1.3 | Scaffold SVC-A (Account) service skeleton with health endpoint | SVC-A | |
| T-0.1.4 | Scaffold SVC-I (Inventory) service skeleton with health endpoint | SVC-I | |
| T-0.1.5 | Define shared API contract standards (versioning, error envelope) | All | Feeds T-0.2.x |
| T-0.1.6 | Establish CI pipeline (lint, build, unit test gate) per service | All | Blocks all story DoD |

---

#### STORY-0.2 · Inter-Service Contract Definitions

*As a delivery team, we need agreed API contracts between services so that teams can develop and test in isolation.*

| Task ID | Task Description | Owner Service | Notes |
|---|---|---|---|
| T-0.2.1 | Define SVC-S → SVC-I contract: stock enquiry request/response | SVC-S + SVC-I | Feeds EP-1 |
| T-0.2.2 | Define SVC-S → SVC-A contract: pre-authorisation request/response | SVC-S + SVC-A | Feeds EP-2 |
| T-0.2.3 | Define SVC-S → SVC-I contract: stock check (purchase) request/response | SVC-S + SVC-I | Feeds EP-2 |
| T-0.2.4 | Define SVC-S → SVC-A contract: charge request/response | SVC-S + SVC-A | Feeds EP-2 |
| T-0.2.5 | Define SVC-S → SVC-I contract: stock deduction request/response | SVC-S + SVC-I | Feeds EP-2; blocked by OQ-04 |
| T-0.2.6 | Define SVC-S → SVC-A contract: refund request/response | SVC-S + SVC-A | Feeds EP-3 |
| T-0.2.7 | Define SVC-S → SVC-I contract: stock increment request/response | SVC-S + SVC-I | Feeds EP-3 |
| T-0.2.8 | Publish contracts as OpenAPI / AsyncAPI specs and store in repo | All | Enables consumer-driven contract tests |

---

#### STORY-0.3 · SAGA Infrastructure

*As a development team, we need SAGA orchestration infrastructure so that cross-service transactions can be coordinated and compensated.*

| Task ID | Task Description | Owner Service | Notes |
|---|---|---|---|
| T-0.3.1 | Select and document SAGA orchestration approach (choreography vs. orchestrator) | SVC-S | ADR required; impacts EP-2, EP-3 |
| T-0.3.2 | Implement SAGA state machine / orchestrator skeleton in SVC-S | SVC-S | Depends on T-0.3.1 |
| T-0.3.3 | Implement compensation handler registry in SVC-S | SVC-S | Depends on T-0.3.2; required by BR-05 |
| T-0.3.4 | Define SAGA transaction log / persistence store | SVC-S | Required for idempotency and recovery |
| T-0.3.5 | Write unit tests for SAGA state transitions (happy path + compensation) | SVC-S | Depends on T-0.3.2, T-0.3.3 |

---

#### STORY-0.4 · Currency & Pricing Infrastructure

*As a development team, we need a consistent currency model so that all monetary values are handled in TWD without rounding errors.*

| Task ID | Task Description | Owner Service | Notes |
|---|---|---|---|
| T-0.4.1 | Define monetary value type (integer minor units vs. decimal) | All | BR-09; required before any pricing work |
| T-0.4.2 | Implement/import currency utility (TWD, no FX conversion needed at this stage) | All | BR-09 |
| T-0.4.3 | Define product price catalogue structure (static config or DB table) | SVC-S | BR-01, OQ-02 — flag as provisional until OQ-02 resolved |
| T-0.4.4 | Seed iPhone 17 unit price = TWD 30,000 in catalogue | SVC-S | BR-01; depends on T-0.4.3 |

---

### EP-1 · Product Enquiry

> **Goal:** Allow a Consumer to query the real-time stock level of a product via the Sales service.
> **Source:** US-01, Feature: Product Stock Enquiry

---

#### STORY-1.1 · Sales Service — Stock Enquiry Endpoint

*As a Consumer, I want to query the current available stock quantity of a product so that I can decide whether to place an order.*

| Task ID | Task Description | Owner Service | Notes |
|---|---|---|---|
| T-1.1.1 | Implement stock enquiry API endpoint in SVC-S (accept product name) | SVC-S | Depends on T-0.1.2, T-0.2.1 |
| T-1.1.2 | Implement SVC-S client call to SVC-I stock enquiry endpoint | SVC-S | Depends on T-0.2.1 |
| T-1.1.3 | Implement response mapping: SVC-I stock quantity → Consumer response | SVC-S | |
| T-1.1.4 | Implement error handling: SVC-I unavailable → meaningful error to Consumer | SVC-S | BDD Scenario 3 |
| T-1.1.5 | Write unit tests for SVC-S stock enquiry logic | SVC-S | |
| T-1.1.6 | Write consumer-driven contract test: SVC-S → SVC-I stock enquiry | SVC-S | Depends on T-0.2.8 |

---

#### STORY-1.2 · Inventory Service — Stock Enquiry Endpoint

*As the Sales service, I need the Inventory service to expose a stock level query so that I can retrieve real-time stock data.*

| Task ID | Task Description | Owner Service | Notes |
|---|---|---|---|
| T-1.2.1 | Implement stock enquiry API endpoint in SVC-I (accept product identifier) | SVC-I | Depends on T-0.1.4, T-0.2.1 |
| T-1.2.2 | Implement stock data store / repository in SVC-I | SVC-I | |
| T-1.2.3 | Seed test data: iPhone 17 with configurable stock quantity | SVC-I | |
| T-1.2.4 | Return stock quantity reflecting state at time of request | SVC-I | US-01 AC point 4 |
| T-1.2.5 | Write unit tests for SVC-I stock enquiry logic | SVC-I | |
| T-1.2.6 | Write provider contract test: SVC-I stock enquiry (validates T-1.1.6) | SVC-I | Depends on T-0.2.8 |

---

#### STORY-1.3 · BDD Acceptance Tests — Product Stock Enquiry

| Task ID | Task Description | Owner | Notes |
|---|---|---|---|
| T-1.3.1 | Implement BDD scenario: Successfully query stock for available product | QA | Depends on T-1.1.x, T-1.2.x |
| T-1.3.2 | Implement BDD scenario: Query stock for product with zero stock | QA | |
| T-1.3.3 | Implement BDD scenario: Query stock when Inventory service unavailable | QA | Requires fault-injection capability |

---

### EP-2 · Product Purchase (SAGA)

> **Goal:** Orchestrate a three-step purchase transaction (pre-auth → stock check → charge) with full SAGA compensation on any failure.
> **Source:** US-02, US-03, BR-01–BR-06, Feature: Product Purchase

---

#### STORY-2.1 · Account Service — Pre-Authorisation

*As the Sales service, I need the Account service to pre-authorise a payment amount so that funds are reserved before stock is checked.*

| Task ID | Task Description | Owner Service | Notes |
|---|---|---|---|
| T-2.1.1 | Implement pre-authorisation endpoint in SVC-A | SVC-A | Depends on T-0.1.3, T-0.2.2 |
| T-2.1.2 | Implement pre-auth hold logic (reserve funds, return auth token/ID) | SVC-A | |
| T-2.1.3 | Implement pre-auth release (compensation) endpoint in SVC-A | SVC-A | BR-05; required for SAGA compensation |
| T-2.1.4 | Enforce credit card as sole payment method | SVC-A | BR-08 |
| T-2.1.5 | Enforce TWD as currency on all monetary operations | SVC-A | BR-09 |
| T-2.1.6 | Write unit tests for pre-auth and pre-auth release logic | SVC-A | |
| T-2.1.7 | Write consumer-driven contract test: SVC-S → SVC-A pre-auth | SVC-S | Depends on T-0.2.2, T-0.2.8 |
| T-2.1.8 | Write provider contract test: SVC-A pre-auth (validates T-2.1.7) | SVC-A | |

---

#### STORY-2.2 · Inventory Service — Stock Check (Purchase)

*As the Sales service, I need the Inventory service to confirm sufficient stock before a charge is made.*

| Task ID | Task Description | Owner Service | Notes |
|---|---|---|---|
| T-2.2.1 | Implement stock availability check endpoint in SVC-I (qty ≥ requested) | SVC-I | BR-03; depends on T-0.2.3 |
| T-2.2.2 | Return explicit sufficient/insufficient stock result | SVC-I | BR-03 |
| T-2.2.3 | Write unit tests for stock availability check logic | SVC-I | |
| T-2.2.4 | Write consumer-driven contract test: SVC-S → SVC-I stock check | SVC-S | Depends on T-0.2.3, T-0.2.8 |
| T-2.2.5 | Write provider contract test: SVC-I stock check (validates T-2.2.4) | SVC-I | |

---

#### STORY-2.3 · Account Service — Charge

*As the Sales service, I need the Account service to capture a pre-authorised charge after stock is confirmed.*

| Task ID | Task Description | Owner Service | Notes |
|---|---|---|---|
| T-2.3.1 | Implement charge (capture) endpoint in SVC-A | SVC-A | BR-04; depends on T-0.2.4 |
| T-2.3.2 | Enforce that charge references a valid pre-auth ID | SVC-A | BR-04 |
| T-2.3.3 | Write unit tests for charge logic | SVC-A | |
| T-2.3.4 | Write consumer-driven contract test: SVC-S → SVC-A charge | SVC-S | Depends on T-0.2.4, T-0.2.8 |
| T-2.3.5 | Write provider contract test: SVC-A charge (validates T-2.3.4) | SVC-A | |

---

#### STORY-2.4 · Inventory Service — Stock Deduction

*As the Sales service, I need the Inventory service to deduct stock only after a confirmed successful charge.*

| Task ID | Task Description | Owner Service | Notes |
|---|---|---|---|
| T-2.4.1 | Implement stock deduction endpoint in SVC-I | SVC-I | BR-06; depends on T-0.2.5 |
| T-2.4.2 | Enforce deduction only occurs post-charge confirmation | SVC-I / SVC-S | BR-06; **blocked by OQ-04** — document provisional decision |
| T-2.4.3 | Write unit tests for stock deduction logic | SVC-I | |
| T-2.4.4 | Write consumer-driven contract test: SVC-S → SVC-I stock deduction | SVC-S | Depends on T-0.2.5, T-0.2.8 |
| T-2.4.5 | Write provider contract test: SVC-I stock deduction (validates T-2.4.4) | SVC-I | |

---

#### STORY-2.5 · Sales Service — Purchase SAGA Orchestration

*As a Consumer, I want to purchase a product so that the pre-auth, stock check, and charge steps are coordinated correctly with compensation on failure.*

| Task ID | Task Description | Owner Service | Notes |
|---|---|---|---|
| T-2.5.1 | Implement purchase request endpoint in SVC-S (product, quantity) | SVC-S | Depends on T-0.1.2 |
| T-2.5.2 | Implement purchase amount calculation (qty × unit price) | SVC-S | BR-01; depends on T-0.4.3, T-0.4.4 |
| T-2.5.3 | Implement SAGA step 1: invoke SVC-A pre-auth | SVC-S | BR-02; depends on T-2.1.1, T-0.3.2 |
| T-2.5.4 | Implement SAGA step 2: invoke SVC-I stock check | SVC-S | BR-03; depends on T-2.2.1, T-0.3.2 |
| T-2.5.5 | Implement SAGA step 3: invoke SVC-A charge | SVC-S | BR-04; depends on T-2.3.1, T-0.3.2 |
| T-2.5.6 | Implement SAGA step 4: invoke SVC-I stock deduction | SVC-S | BR-06; depends on T-2.4.1, T-0.3.2 |
| T-2.5.7 | Implement compensation: release pre-auth if stock insufficient | SVC-S | BR-05; depends on T-2.1.3, T-0.3.3 |
| T-2.5.8 | Implement compensation: release pre-auth if charge fails | SVC-S | BR-05; depends on T-2.1.3, T-0.3.3 |
| T-2.5.9 | Implement compensation: reverse stock deduction if post-charge step fails | SVC-S | BR-05; **blocked by OQ-03** — implement stub |
| T-2.5.10 | Implement success response to Consumer (US-03) | SVC-S | US-03 |
| T-2.5.11 | Implement failure response to Consumer with meaningful reason (US-03) | SVC-S | US-03 |
| T-2.5.12 | Write unit tests for SAGA orchestration (all branches) | SVC-S | |
| T-2.5.13 | Write integration tests for full purchase happy path | SVC-S | Depends on all T-2.x stories |
| T-2.5.14 | Write integration tests for each SAGA compensation path | SVC-S | Depends on T-2.5.7–T-2.5.9 |

---

#### STORY-2.6 · BDD Acceptance Tests — Product Purchase

| Task ID | Task Description | Owner | Notes |
|---|---|---|---|
| T-2.6.1 | Implement BDD scenario: Successfully purchase single unit of iPhone 17 | QA | Depends on all EP-2 stories |
| T-2.6.2 | Implement BDD scenario: Purchase fails — insufficient credit | QA | |
| T-2.6.3 | Implement BDD scenario: Purchase fails — insufficient stock | QA | |
| T-2.6.4 | Implement BDD scenario: Purchase fails — charge step fails | QA | |
| T-2.6.5 | Implement BDD scenario: Purchase of multiple units (price × qty) | QA | BR-01 |

---

### EP-3 · Product Return (SAGA)

> **Goal:** Orchestrate a return transaction (refund → stock increment) with SAGA compensation.
> **Source:** US-04, BR-05, BR-07
> ⚠️ **Partially blocked by OQ-01 and OQ-03** — tasks marked accordingly.

---

#### STORY-3.1 · Account Service — Refund

*As the Sales service, I need the Account service to refund a previously charged amount to the Consumer's credit card.*

| Task ID | Task Description | Owner Service | Notes |
|---|---|---|---|
| T-3.1.1 | Implement refund endpoint in SVC-A | SVC-A | Depends on T-0.2.6 |
| T-3.1.2 | Implement refund logic (reference original charge ID) | SVC-A | |
| T-3.1.3 | Write unit tests for refund logic | SVC-A | |
| T-3.1.4 | Write consumer-driven contract test: SVC-S → SVC-A refund | SVC-S | Depends on T-0.2.6, T-0.2.8 |
| T-3.1.5 | Write provider contract test: SVC-A refund (validates T-3.1.4) | SVC-A | |

---

#### STORY-3.2 · Inventory Service — Stock Increment

*As the Sales service, I need the Inventory service to restore stock when a product is returned.*

| Task ID | Task Description | Owner Service | Notes |
|---|---|---|---|
| T-3.2.1 | Implement stock increment endpoint in SVC-I | SVC-I | BR-07; depends on T-0.2.7 |
| T-3.2.2 | Enforce increment equals returned quantity | SVC-I | BR-07 |
| T-3.2.3 | Write unit tests for stock increment logic | SVC-I | |
| T-3.2.4 | Write consumer-driven contract test: SVC-S → SVC-I stock increment | SVC-S | Depends on T-0.2.7, T-0.2.8 |
| T-3.2.5 | Write provider contract test: SVC-I stock increment (validates T-3.2.4) | SVC-I | |

---

#### STORY-3.3 · Sales Service — Return SAGA Orchestration

*As a Consumer, I want to return a purchased product so that I receive a refund and stock is restored.*

| Task ID | Task Description | Owner Service | Notes |
|---|---|---|---|
| T-3.3.1 | Implement return request endpoint in SVC-S (product, quantity) | SVC-S | **Blocked by OQ-01** — step ordering TBD |
| T-3.3.2 | Implement SAGA step 1: invoke SVC-A refund | SVC-S | Depends on T-3.1.1, T-0.3.2 |
| T-3.3.3 | Implement SAGA step 2: invoke SVC-I stock increment | SVC-S | BR-07; depends on T-3.2.1, T-0.3.2 |
| T-3.3.4 | Implement compensation: reverse stock increment if refund step fails | SVC-S | BR-05; **blocked by OQ-03** |
| T-3.3.5 | Implement compensation: reverse refund if stock increment fails | SVC-S | BR-05; **blocked by OQ-03** |
| T-3.3.6 | Implement success/failure response to Consumer | SVC-S | US-04 |
| T-3.3.7 | Write unit tests for return SAGA orchestration | SVC-S | |
| T-3.3.8 | Write integration tests for return happy path | SVC-S | Depends on T-3.1.x, T-3.2.x |
| T-3.3.9 | Write integration tests for return compensation paths | SVC-S | **Blocked by OQ-01, OQ-03** |

---

#### STORY-3.4 · BDD Acceptance Tests — Product Return

| Task ID | Task Description | Owner | Notes |
|---|---|---|---|
| T-3.4.1 | Implement BDD scenario: Successfully return a purchased product | QA | **Blocked by OQ-01** |
| T-3.4.2 | Implement BDD scenario: Return fails — refund rejected | QA | **Blocked by OQ-01, OQ-03** |
| T-3.4.3 | Implement BDD scenario: Return fails — stock increment fails | QA | **Blocked by OQ-01, OQ-03** |

---

### EP-4 · Quality, Observability & Release

> **Goal:** Ensure the system is production-ready with adequate observability, end-to-end test coverage, and a deployable release.

---

#### STORY-4.1 · Observability

| Task ID | Task Description | Owner | Notes |
|---|---|---|---|
| T-4.1.1 | Implement structured logging (correlation ID across all three services) | All | Required for SAGA tracing |
| T-4.1.2 | Implement distributed tracing (e.g., OpenTelemetry) | All | |
| T-4.1.3 | Implement health/readiness endpoints on all services | All | Depends on T-0.1.x |
| T-4.1.4 | Define and implement key business metrics (purchase success rate, compensation rate) | All | |

---

#### STORY-4.2 · End-to-End Testing

| Task ID | Task Description | Owner | Notes |
|---|---|---|---|
| T-4.2.1 | Stand up integrated test environment (all three services) | DevOps | Depends on all EP-1, EP-2, EP-3 |
| T-4.2.2 | Execute full purchase journey E2E test | QA | |
| T-4.2.3 | Execute full return journey E2E test | QA | **Blocked by OQ-01** |
| T-4.2.4 | Execute SAGA compensation E2E tests (all failure scenarios) | QA | **Blocked by OQ-03** |
| T-4.2.5 | Execute stock enquiry E2E test | QA | |
| T-4.2.6 | Performance / load test: purchase flow under concurrent load | QA | |

---

#### STORY-4.3 · Release Readiness

| Task ID | Task Description | Owner | Notes |
|---|---|---|---|
| T-4.3.1 | Define and document deployment topology (container, orchestration) | DevOps | |
| T-4.3.2 | Create deployment pipeline (build → test → deploy) per service | DevOps | Depends on T-0.1.6 |
| T-4.3.3 | Resolve all open questions (OQ-01 through OQ-04) and update BRD | BA / PO | **Blocks** T-2.4.2, T-3.3.1, T-3.3.4, T-3.3.5, T-3.4.x |
| T-4.3.4 | Conduct security review (payment flow, credit card data handling) | Security | BR-08 |
| T-4.3.5 | Conduct final BDD regression run | QA | |
| T-4.3.6 | Obtain sign-off from Product Owner | PO | |

---

## 4. Dependency Register

> **Legend:** `→` means "must complete before"

### Critical Path Dependencies

```
T-0.1.x (Scaffolding) → All feature tasks

T-0.2.x (Contracts)   → All consumer/provider contract tests
                       → All inter-service integration tasks

T-0.3.x (SAGA Infra)  → T-2.5.x (Purchase SAGA)
                       → T-3.3.x (Return SAGA)

T-0.4.x (Currency)    → T-2.5.2 (Price calculation)
```

### Epic-Level Dependencies

| Dependency | From | To | Reason |
|---|---|---|---|
| D-01 | EP-0 complete | EP-1, EP-2, EP-3 start | Foundation required |
| D-02 | EP-1 complete | EP-4 E2E (partial) | Stock enquiry E2E |
| D-03 | EP-2 complete | EP-4 E2E (purchase) | Purchase E2E |
| D-04 | EP-3 complete | EP-4 E2E (return) | Return E2E |
| D-05 | OQ-01 resolved | EP-3 unblocked | Return step ordering unknown |
| D-06 | OQ-03 resolved | Compensation tasks unblocked | Compensation actions undefined |
| D-07 | OQ-04 resolved | T-2.4.2 finalised | Stock deduction timing |

### Story-Level Dependencies

| Dependency | From | To |
|---|---|---|
| D-10 | STORY-0.2 | STORY-1.1, STORY-1.2 |
| D-11 | STORY-0.3 | STORY-2.5, STORY-3.3 |
| D-12 | STORY-1.2 (SVC-I endpoint) | STORY-1.1 (SVC-S client) |
| D-13 | STORY-2.1 (pre-auth) | STORY-2.5 step 1 |
| D-14 | STORY-2.2 (stock check) | STORY-2.5 step 2 |
| D-15 | STORY-2.3 (charge) | STORY-2.5 step 3 |
| D-16 | STORY-2.4 (deduction) | STORY-2.5 step 4 |
| D-17 | STORY-2.5 | STORY-2.6 (BDD) |
| D-18 | STORY-3.1 (refund) | STORY-3.3 step 1 |
| D-19 | STORY-3.2 (increment) | STORY-3.3 step 2 |
| D-20 | STORY-3.3 | STORY-3.4 (BDD) |

### Task-Level Key Dependencies

| Task | Depends On | Blocks |
|---|---|---|
| T-2.5.3 (SAGA pre-auth) | T-2.1.1, T-0.3.2 | T-2.5.4 |
| T-2.5.4 (SAGA stock check) | T-2.2.1, T-2.5.3 | T-2.5.5 |
| T-2.5.5 (SAGA charge) | T-2.3.1, T-2.5.4 | T-2.5.6 |
| T-2.5.6 (SAGA deduction) | T-2.4.1, T-2.5.5 | T-2.5.10 |
| T-2.5.7 (comp: pre-auth release) | T-2.1.3, T-0.3.3 | T-2.6.3 |
| T-3.3.1 (return endpoint) | OQ-01 resolved | T-3.3.2, T-3.3.3 |
| T-4.3.3 (resolve OQs) | BA/PO action | T-2.4.2, T-3.3.x, T-3.4.x |

---

## 5. Task-to-Technical-Constraint Mapping

| Task ID | Task | Technical Constraint | Source Rule |
|---|---|---|---|
| T-0.4.1 | Define monetary value type | Must avoid floating-point arithmetic for currency; use integer (minor units) or `Decimal` type | BR-09 |
| T-0.4.2 | Currency utility | TWD only; no FX conversion; no decimal sub-units (TWD has no minor unit subdivision in practice) | BR-09 |
| T-0.4.3 | Price catalogue structure | Must be resolvable at purchase time; provisional static config until OQ-02 resolved | BR-01, OQ-02 |
| T-0.4.4 | Seed iPhone 17 price | Hard-coded value TWD 30,000 is provisional; must be replaceable without code change if OQ-02 resolves to configurable | BR-01, OQ-02 |
| T-2.1.1 | Pre-auth endpoint | Must return a pre-auth reference ID usable by the charge step; must be idempotent | BR-02, BR-04 |
| T-2.1.3 | Pre-auth release | Must be callable as a SAGA compensation action; must be idempotent (safe to call twice) | BR-05 |
| T-2.1.4 | Payment method enforcement | Reject any payment method other than credit card at the API boundary | BR-08 |
| T-2.2.1 | Stock availability check | Must evaluate `available_qty >= requested_qty`; must not decrement stock | BR-03 |
| T-2.3.1 | Charge endpoint | Must reference a valid pre-auth ID; must reject charge without prior pre-auth | BR-04 |
| T-2.4.1 | Stock deduction endpoint | Must only be invoked after charge confirmation; deduction amount = purchased quantity | BR-06 |
| T-2.4.2 | Deduction timing enforcement | Orchestration constraint: SVC-S must not call deduction before receiving charge success response | BR-06, OQ-04 |
| T-2.5.3 | SAGA step ordering — pre-auth first | Pre-auth must be step 1; stock check must not precede pre-auth | BR-02 |
| T-2.5.5 | SAGA step ordering — charge after stock | Charge must not be invoked unless stock check returned sufficient | BR-03, BR-04 |
| T-2.5.7 | Compensation — pre-auth release on stock fail | If stock check returns insufficient, SVC-S must call pre-auth release before returning failure | BR-05 |
| T-2.5.8 | Compensation — pre-auth release on charge fail | If charge fails, SVC-S must call pre-auth release before returning failure | BR-05 |
| T-2.5.9 | Compensation — post-charge failures | Compensation actions undefined; **blocked by OQ-03**; implement as no-op stub with alert | BR-05, OQ-03 |
| T-3.1.1 | Refund endpoint | Must reference original charge ID; must be idempotent | BR-07 |
| T-3.2.1 | Stock increment endpoint | Increment must equal returned quantity exactly | BR-07 |
| T-3.3.1 | Return SAGA step ordering | Step ordering (refund first vs. stock first) **blocked by OQ-01**; provisional: refund → increment | OQ-01 |
| T-3.3.4 | Return compensation — reverse increment | Must be idempotent; **blocked by OQ-03** | BR-05, OQ-03 |
| T-3.3.5 | Return compensation — reverse refund | Reversing a refund (re-charging) is operationally complex; requires explicit business decision | BR-05, OQ-03 |
| T-0.3.4 | SAGA transaction log | Must persist SAGA state durably to survive service restarts; required for at-least-once delivery guarantees | BR-05 |
| T-0.2.8 | API contract publication | Contracts must be versioned; breaking changes require version increment; enables consumer-driven contract testing | All inter-service rules |
| T-4.1.1 | Correlation ID logging | A single correlation ID must propagate across SVC-S → SVC-A and SVC-S → SVC-I calls within one transaction | Operational; SAGA tracing |
| T-4.3.4 | Security review | Credit card data must not be logged or persisted in SVC-S; SVC-A owns all card data | BR-08 |

---

## 6. Open Questions — Delivery Impact

| OQ ID | Question | Blocked Tasks | Recommended Action | Priority |
|---|---|---|---|---|
| OQ-01 | Return flow step ordering and detailed steps undefined | T-3.3.1–T-3.3.9, T-3.4.x, T-4.2.3, T-4.2.4 | BA to clarify with business stakeholder; provisional assumption: refund → stock increment | **HIGH — blocks EP-3** |
| OQ-02 | Is iPhone 17 price fixed (TWD 30,000) or configurable? Per unit? | T-0.4.3, T-0.4.4 | Implement as configurable from day one to avoid rework; confirm with PO | **MEDIUM** |
| OQ-03 | Explicit compensation actions for each failure scenario undefined | T-2.5.9, T-3.3.4, T-3.3.5, T-3.4.2, T-3.4.3, T-4.2.4 | BA to produce compensation matrix; implement stubs with monitoring alerts in interim | **HIGH — blocks compensation completeness** |
| OQ-04 | When exactly is stock deducted — after charge confirmation or after stock check? | T-2.4.2 | Provisional decision: after charge confirmation (aligns with BR-06 wording); document as ADR | **MEDIUM — affects SAGA step 4 placement** |

### Recommended Compensation Matrix (Provisional — pending OQ-03)

| SAGA | Step That Fails | Compensation Required |
|---|---|---|
| Purchase | Pre-auth fails | None (nothing to undo) |
| Purchase | Stock check fails | Release pre-auth |
| Purchase | Charge fails | Release pre-auth |
| Purchase | Stock deduction fails | Reverse charge (refund), release pre-auth |
| Return | Refund fails | None (nothing to undo) |
| Return | Stock increment fails | Reverse refund *(complex — needs business decision)* |

> ⚠️ This matrix is provisional. It must be reviewed and approved before T-2.5.9, T-3.3.4, and T-3.3.5 are implemented beyond stub level.

---

## 7. Definition of Done

The following criteria apply to **every task** unless explicitly overridden:

| # | Criterion |
|---|---|
| 1 | Code reviewed and approved by at least one peer |
| 2 | Unit tests written and passing (coverage ≥ threshold agreed by team) |
| 3 | Consumer-driven contract tests passing (for any inter-service call) |
| 4 | BDD acceptance scenarios passing for the story |
| 5 | No open blocker bugs |
| 6 | Relevant ADRs documented for architectural decisions |
| 7 | Open questions affecting the task are resolved or a provisional decision is documented |
| 8 | Observability: structured logs and trace spans present for the implemented flow |
| 9 | Code deployed to integration environment and smoke-tested |

---

*End of Work Breakdown Structure*