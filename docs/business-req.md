# Product Sales Application — Business Requirements Document

> **Document Status:** Draft v0.1
> **Language of Record:** English (source material in Traditional Chinese)
> **Last Updated:** 2025-07-11
> **Open Questions:** See §6

---

## Table of Contents

1. [Overview](#1-overview)
2. [User Stories](#2-user-stories)
3. [Business Rules](#3-business-rules)
4. [Business-Level Gherkin (BDD)](#4-business-level-gherkin-bdd)
5. [Glossary](#5-glossary)
6. [Open Questions](#6-open-questions)

---

## 1. Overview

The **Product Sales Application** is a microservice-based e-commerce platform composed of three bounded contexts:

| Microservice | Responsibility |
|---|---|
| **Sales** | Product enquiry, product purchase, product return |
| **Account** | Credit-card pre-authorisation, credit-card charge, credit-card refund |
| **Inventory** | Stock-level enquiry, stock deduction on sale, stock increment on return |

The three services collaborate to fulfil end-to-end purchase and return journeys. Orchestration of cross-service transactions follows the **SAGA pattern**.

---

## 2. User Stories

### Epic 1 — Product Enquiry

#### US-01 · Query Product Stock Level

> **As a** Consumer,
> **I want to** query the current available stock quantity of a product (e.g., iPhone 17),
> **so that** I can decide whether to place an order.

**Acceptance Criteria:**

- The Sales service accepts a stock-enquiry request for a named product.
- The Sales service retrieves the current stock quantity from the Inventory service.
- The Sales service returns the stock quantity to the Consumer.
- The response reflects the stock level at the time of the request.

---

### Epic 2 — Product Purchase

#### US-02 · Purchase a Product

> **As a** Consumer,
> **I want to** purchase a specified quantity of a product (e.g., iPhone 17),
> **so that** the product is reserved, paid for, and allocated to me.

**Acceptance Criteria:**

- The Consumer submits a purchase request specifying the product and desired quantity.
- The Sales service orchestrates the following steps in order:
  1. Pre-authorises the payment amount on the Consumer's credit card via the Account service.
  2. Confirms that available stock is greater than or equal to the requested quantity via the Inventory service.
  3. Charges the pre-authorised amount via the Account service.
- The Sales service returns a success or failure outcome to the Consumer.
- If any step fails, compensating transactions are triggered (SAGA compensation).

#### US-03 · Receive Purchase Outcome Notification

> **As a** Consumer,
> **I want to** receive a clear success or failure response after submitting a purchase,
> **so that** I know whether my order has been confirmed.

**Acceptance Criteria:**

- On success: the Consumer receives a confirmation that the purchase is complete.
- On failure: the Consumer receives a meaningful failure reason.

---

### Epic 3 — Product Return

#### US-04 · Return a Purchased Product

> **As a** Consumer,
> **I want to** return a previously purchased product,
> **so that** I receive a refund and the stock is restored.

**Acceptance Criteria:**

- The Consumer submits a return request for a previously purchased product and quantity.
- The Sales service orchestrates:
  1. Refund of the charged amount to the Consumer's credit card via the Account service.
  2. Increment of the product stock quantity in the Inventory service.
- The Sales service returns a success or failure outcome to the Consumer.

> ⚠️ **Open Question OQ-01:** The source document does not describe the detailed return flow steps or their ordering. See §6.

---

## 3. Business Rules

### BR-01 · Product Unit Price

| Rule ID | Description |
|---|---|
| BR-01 | The unit price of **iPhone 17** is **TWD 30,000**. |

> ⚠️ **Open Question OQ-02:** Is TWD 30,000 a fixed catalogue price or a configurable value? Is it per unit? See §6.

---

### BR-02 · Pre-Authorisation Before Stock Check

| Rule ID | Description |
|---|---|
| BR-02 | The Account service **must** pre-authorise the full payment amount **before** the Inventory service is queried for stock availability during a purchase. |

---

### BR-03 · Stock Availability Gate

| Rule ID | Description |
|---|---|
| BR-03 | A purchase may only proceed to the charge step if the available stock quantity is **greater than or equal to** the Consumer's requested quantity. |

---

### BR-04 · Charge Only After Stock Confirmation

| Rule ID | Description |
|---|---|
| BR-04 | The Account service **must not** be instructed to charge the Consumer until the Inventory service has confirmed sufficient stock. |

---

### BR-05 · SAGA Compensation on Failure

| Rule ID | Description |
|---|---|
| BR-05 | If any step in the purchase SAGA fails, all previously completed steps within that transaction **must** be compensated (e.g., a pre-authorisation must be released if stock is insufficient or charge fails). |

> ⚠️ **Open Question OQ-03:** What are the explicit compensation actions for each failure scenario? See §6.

---

### BR-06 · Stock Deduction on Successful Sale

| Rule ID | Description |
|---|---|
| BR-06 | The Inventory service **must** deduct the sold quantity from available stock only upon a confirmed successful sale. |

> ⚠️ **Open Question OQ-04:** The source document does not explicitly state when stock is deducted (after charge confirmation vs. after stock check). See §6.

---

### BR-07 · Stock Increment on Return

| Rule ID | Description |
|---|---|
| BR-07 | The Inventory service **must** increment the available stock by the returned quantity upon a successful return. |

---

### BR-08 · Payment Method

| Rule ID | Description |
|---|---|
| BR-08 | The only supported payment method is **credit card**. |

---

### BR-09 · Currency

| Rule ID | Description |
|---|---|
| BR-09 | All monetary amounts are denominated in **New Taiwan Dollar (TWD)**. |

---

## 4. Business-Level Gherkin (BDD)

> **Convention:** These scenarios are written at the **business level** — they describe *what* the system does, not *how*. Implementation details (HTTP status codes, JSON fields, etc.) belong in lower-level contract tests.

---

### Feature: Product Stock Enquiry

```gherkin
Feature: Product Stock Enquiry
  As a Consumer
  I want to query the available stock of a product
  So that I can make an informed purchase decision

  Background:
    Given the Sales service is available
    And the Inventory service is available

  Scenario: Successfully query stock for an available product
    Given the product "iPhone 17" has 50 units in stock
    When the Consumer queries the stock level of "iPhone 17"
    Then the Sales service returns a stock quantity of 50 for "iPhone 17"

  Scenario: Query stock for a product with zero stock
    Given the product "iPhone 17" has 0 units in stock
    When the Consumer queries the stock level of "iPhone 17"
    Then the Sales service returns a stock quantity of 0 for "iPhone 17"

  Scenario: Query stock when the Inventory service is unavailable
    Given the Inventory service is unavailable
    When the Consumer queries the stock level of "iPhone 17"
    Then the Sales service returns an error indicating the stock information is temporarily unavailable
```

---

### Feature: Product Purchase

```gherkin
Feature: Product Purchase
  As a Consumer
  I want to purchase a product using my credit card
  So that the product is paid for and allocated to me

  Background:
    Given the Sales service is available
    And the Account service is available
    And the Inventory service is available
    And the unit price of "iPhone 17" is TWD 30,000

  Scenario: Successfully purchase a single unit of iPhone 17
    Given the Consumer's credit card has sufficient credit
    And the product "iPhone 17" has 10 units in stock
    When the Consumer submits a purchase request for 1 unit of "iPhone 17"
    Then the Account service pre-authorises TWD 30,000 on the Consumer's credit card
    And the Inventory service confirms that 10 units are available, which is sufficient for 1 unit
    And the Account service charges TWD 30,000 to the Consumer's credit card
    And the Sales service returns a purchase success confirmation to the Consumer

  Scenario: Successfully purchase multiple units of iPhone 17
    Given the Consumer's credit card has sufficient credit
    And the product "iPhone 17" has 10 units in stock
    When the Consumer submits a purchase request for 3 units of "iPhone 17"
    Then the Account service pre-authorises TWD 90,000 on the Consumer's credit card
    And the Inventory service confirms that 10 units are available, which is sufficient for 3 units
    And the Account service charges TWD 90,000 to the Consumer's credit card
    And the Sales service returns a purchase success confirmation to the Consumer

  Scenario: Purchase fails due to insufficient stock
    Given the Consumer's credit card has sufficient credit
    And the product "iPhone 17" has 0 units in stock
    When the Consumer submits a purchase request for 1 unit of "iPhone 17"
    Then the Account service pre-authorises TWD 30,000 on the Consumer's credit card
    And the Inventory service reports that 0 units are available, which is insufficient for 1 unit
    And the Account service releases the pre-authorisation of TWD 30,000
    And the Sales service returns a purchase failure to the Consumer indicating insufficient stock

  Scenario: Purchase fails due to credit card pre-authorisation failure
    Given the Consumer's credit card has insufficient credit
    And the product "iPhone 17" has 10 units in stock
    When the Consumer submits a purchase request for 1 unit of "iPhone 17"
    Then the Account service fails to pre-authorise TWD 30,000 on the Consumer's credit card
    And the Sales service returns a purchase failure to the Consumer indicating payment pre-authorisation failed

  Scenario: Purchase fails due to credit card charge failure after stock confirmation
    Given the Consumer's credit card pre-authorisation succeeds for TWD 30,000
    And the product "iPhone 17" has 10 units in stock
    When the Consumer submits a purchase request for 1 unit of "iPhone 17"
    Then the Account service pre-authorises TWD 30,000 on the Consumer's credit card
    And the Inventory service confirms sufficient stock
    And the Account service fails to charge TWD 30,000 to the Consumer's credit card
    And the Account service releases the pre-authorisation of TWD 30,000
    And the Sales service returns a purchase failure to the Consumer indicating payment charge failed
```

---

### Feature: Product Return

```gherkin
Feature: Product Return
  As a Consumer
  I want to return a previously purchased product
  So that I receive a refund and the stock is restored

  Background:
    Given the Sales service is available
    And the Account service is available
    And the Inventory service is available
    And the unit price of "iPhone 17" is TWD 30,000

  Scenario: Successfully return a single unit of iPhone 17
    Given the Consumer has a valid prior purchase of 1 unit of "iPhone 17"
    When the Consumer submits a return request for 1 unit of "iPhone 17"
    Then the Account service refunds TWD 30,000 to the Consumer's credit card
    And the Inventory service increments the stock of "iPhone 17" by 1 unit
    And the Sales service returns a return success confirmation to the Consumer

  Scenario: Return fails due to refund failure
    Given the Consumer has a valid prior purchase of 1 unit of "iPhone 17"
    When the Consumer submits a return request for 1 unit of "iPhone 17"
    And the Account service fails to process the refund
    Then the Inventory service does not increment the stock of "iPhone 17"
    And the Sales service returns a return failure to the Consumer indicating refund failed
```

> ⚠️ **Open Question OQ-01 (repeated):** The ordering of return steps (refund first vs. stock increment first) and compensation rules for partial return failures are not defined in the source document.

---

## 5. Glossary

| Term | Definition |
|---|---|
| **Consumer** | An end-user who interacts with the Sales service to query products, make purchases, or submit returns. |
| **Sales Service** | The microservice that acts as the primary entry point for Consumers. It orchestrates purchase and return workflows by coordinating with the Account and Inventory services. |
| **Account Service** | The microservice responsible for all credit-card financial operations: pre-authorisation, charge, and refund. |
| **Inventory Service** | The microservice responsible for tracking product stock levels. It supports stock enquiry, stock deduction (on sale), and stock increment (on return). |
| **Product** | A sellable item managed by the application. The initial product in scope is **iPhone 17**. |
| **iPhone 17** | The specific product referenced in the business scenarios. Unit price: TWD 30,000. |
| **Stock Level** | The current number of units of a product available for sale, as maintained by the Inventory service. |
| **Pre-Authorisation** | A temporary hold placed on a Consumer's credit card for a specified amount, reserving funds before a charge is confirmed. |
| **Charge** | The finalisation of a credit-card transaction, transferring the pre-authorised amount from the Consumer's account. |
| **Refund** | The return of a previously charged amount to the Consumer's credit card. |
| **SAGA Pattern** | A distributed transaction pattern in which a long-running business transaction is decomposed into a sequence of local transactions, each with a corresponding compensating transaction to undo its effect if a subsequent step fails. |
| **Compensating Transaction** | An action that reverses or neutralises the effect of a previously completed step within a SAGA, invoked when the overall transaction cannot be completed. |
| **TWD** | New Taiwan Dollar — the currency used for all monetary values in this application. |
| **Bounded Context** | A DDD concept defining the explicit boundary within which a particular domain model applies. Each microservice represents one bounded context. |
| **Microservice** | An independently deployable service with a single, well-defined business responsibility. |

---

## 6. Open Questions

| ID | Question | Impact | Raised By |
|---|---|---|---|
| **OQ-01** | What is the exact sequence of steps in the **return flow**? Specifically: (a) Is the refund always processed before the stock increment, or vice versa? (b) What compensating actions are required if the refund succeeds but the stock increment fails, or vice versa? | BR-07, US-04, Return Gherkin scenarios | Analyst |
| **OQ-02** | Is TWD 30,000 a **fixed catalogue price** for iPhone 17, or is it configurable per environment/promotion? Is the price always per single unit, and how is the total calculated for multi-unit orders (i.e., unit price × quantity)? | BR-01, Purchase Gherkin scenarios | Analyst |
| **OQ-03** | What are the **explicit compensation actions** for each failure scenario in the purchase SAGA? Specifically: (a) If stock check fails — should the pre-authorisation be released immediately? (b) If the charge fails — should the pre-authorisation be released? (c) Are there any retry policies before compensation is triggered? | BR-05, Purchase Gherkin scenarios | Analyst |
| **OQ-04** | At which exact step is **stock deducted** from the Inventory service during a purchase? The source document describes pre-authorisation → stock check → charge, but does not explicitly state when `deduct stock` is called. Is it after the charge succeeds? | BR-06, Purchase Gherkin scenarios | Analyst |
| **OQ-05** | Is there an **order or transaction record** created in the Sales service when a purchase is confirmed? If so, what data does it contain, and is it required for processing a return (i.e., must a return reference a prior order ID)? | US-04, Return flow | Analyst |
| **OQ-06** | Are there any **Consumer authentication or authorisation** requirements? For example, must a Consumer be logged in, and does the Account service validate card ownership? | All user stories | Analyst |
| **OQ-07** | What are the **supported quantities** for a single purchase or return request? Is there a minimum (e.g., 1) or maximum quantity per transaction? | US-02, US-04 | Analyst |
| **OQ-08** | What happens if a Consumer attempts to **return more units than they originally purchased**, or return a product they did not purchase? | US-04 | Analyst |
| **OQ-09** | Is the **Inventory service the system of record** for stock, or does the Sales service maintain its own product catalogue? Who is responsible for initially seeding stock levels? | US-01, BR-06, BR-07 | Analyst |
| **OQ-10** | Are there any **SLA or timeout requirements** for the purchase or return flows? For example, how long should the Sales service wait for a response from Account or Inventory before treating the step as failed? | BR-05, SAGA design | Analyst |

---

*End of Document*