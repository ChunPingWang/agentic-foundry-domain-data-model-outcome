# Technical Gherkin Test Cases — Product Sales Application

**Generated from:** Business Requirements Document v0.1 + Business-Level Gherkin
**Date:** 2025-07-11
**Scope constraint (D1):** Only Features present in the business Gherkin are expanded — no new Features are introduced.

---

## Coverage Mapping Index

| Business Scenario | Technical Scenarios Generated | Rules Covered |
|---|---|---|
| Stock Enquiry — available product | STOCK-H-01 | US-01, AC-01–04 |
| Stock Enquiry — zero stock | STOCK-H-02 | US-01, AC-04 |
| Stock Enquiry — Inventory unavailable | STOCK-N-01 | US-01, AC-04 |
| *(edge)* Stock Enquiry — unknown product | STOCK-E-01 | US-01 |
| *(edge)* Stock Enquiry — Sales unavailable | STOCK-N-02 | US-01 |
| *(edge)* Stock Enquiry — empty product name | STOCK-N-03 | US-01 |
| Purchase — single unit success | PURCH-H-01 | US-02, US-03, BR-01–04, BR-06, BR-08, BR-09 |
| Purchase — multi-unit success | PURCH-H-02 | US-02, BR-01, BR-03 |
| Purchase — pre-auth fails | PURCH-N-01 | US-02, US-03, BR-05 |
| Purchase — insufficient stock | PURCH-N-02 | US-02, US-03, BR-03, BR-05 |
| Purchase — charge fails | PURCH-N-03 | US-02, US-03, BR-04, BR-05 |
| *(edge)* Purchase — exact stock boundary | PURCH-E-01 | BR-03 |
| *(edge)* Purchase — zero quantity | PURCH-N-04 | US-02 |
| *(edge)* Purchase — quantity exceeds stock by 1 | PURCH-E-02 | BR-03 |
| *(edge)* Purchase — Account service unavailable at pre-auth | PURCH-N-05 | BR-02, BR-05 |
| *(edge)* Purchase — Inventory service unavailable at stock check | PURCH-N-06 | BR-03, BR-05 |
| *(edge)* Purchase — Account service unavailable at charge | PURCH-N-07 | BR-04, BR-05 |
| *(edge)* Purchase — pre-auth ordering enforced before stock check | PURCH-E-03 | BR-02 |
| *(edge)* Purchase — stock not deducted on failed charge | PURCH-E-04 | BR-06 |
| Return — success | RETN-H-01 | US-04, BR-07 |
| *(edge)* Return — refund fails | RETN-N-01 | US-04 |
| *(edge)* Return — stock increment fails | RETN-N-02 | US-04, BR-07 |
| *(edge)* Return — Account service unavailable | RETN-N-03 | US-04 |
| *(edge)* Return — Inventory service unavailable | RETN-N-04 | US-04, BR-07 |
| *(edge)* Return — zero quantity | RETN-N-05 | US-04 |

---

## Feature: Product Stock Enquiry

```gherkin
Feature: Product Stock Enquiry
  As a Consumer
  I want to query the available stock of a product via the Sales service
  So that I can make an informed purchase decision

  # ─────────────────────────────────────────────
  # Background — shared preconditions
  # ─────────────────────────────────────────────
  Background:
    Given the Sales service is running and accepting requests
    And the Inventory service is running and accepting requests

  # ═══════════════════════════════════════════
  # HAPPY PATH
  # ═══════════════════════════════════════════

  # STOCK-H-01
  # Covers: US-01 AC-01 AC-02 AC-03 AC-04
  # Verifies: Sales delegates to Inventory and returns the exact quantity reported
  Scenario: STOCK-H-01 — Successfully query stock for a product with available units
    Given the Inventory service holds a stock record for product "iPhone 17" with quantity 50
    When the Consumer sends a stock-enquiry request for product "iPhone 17" to the Sales service
    Then the Sales service forwards the enquiry to the Inventory service for product "iPhone 17"
    And the Inventory service responds with quantity 50
    And the Sales service returns a successful stock-enquiry response to the Consumer
    And the response contains product "iPhone 17" with stock quantity 50
    And the stock quantity in the response reflects the value held by the Inventory service at the time of the request

  # STOCK-H-02
  # Covers: US-01 AC-04
  # Verifies: Zero stock is a valid, non-error response
  Scenario: STOCK-H-02 — Successfully query stock for a product with zero units
    Given the Inventory service holds a stock record for product "iPhone 17" with quantity 0
    When the Consumer sends a stock-enquiry request for product "iPhone 17" to the Sales service
    Then the Sales service returns a successful stock-enquiry response to the Consumer
    And the response contains product "iPhone 17" with stock quantity 0

  # ═══════════════════════════════════════════
  # EDGE CASES
  # ═══════════════════════════════════════════

  # STOCK-E-01
  # Covers: US-01
  # Verifies: Sales service handles a product that does not exist in Inventory
  Scenario: STOCK-E-01 — Query stock for a product that does not exist in the catalogue
    Given the Inventory service has no stock record for product "iPhone 99"
    When the Consumer sends a stock-enquiry request for product "iPhone 99" to the Sales service
    Then the Sales service returns an error response to the Consumer
    And the error indicates that the product "iPhone 99" was not found

  # ═══════════════════════════════════════════
  # NEGATIVE / FAILURE CASES
  # ═══════════════════════════════════════════

  # STOCK-N-01
  # Covers: US-01 AC-04 (Inventory unavailable)
  # Verifies: Sales surfaces a meaningful error when Inventory is down
  Scenario: STOCK-N-01 — Query stock when the Inventory service is unavailable
    Given the Inventory service is unavailable
    When the Consumer sends a stock-enquiry request for product "iPhone 17" to the Sales service
    Then the Sales service returns an error response to the Consumer
    And the error indicates that stock information is temporarily unavailable
    And no stock quantity is included in the response

  # STOCK-N-02
  # Covers: US-01
  # Verifies: Consumer receives an appropriate error when Sales itself is unreachable
  Scenario: STOCK-N-02 — Query stock when the Sales service is unavailable
    Given the Sales service is unavailable
    When the Consumer sends a stock-enquiry request for product "iPhone 17" to the Sales service
    Then the Consumer receives a service-unavailable error response
    And the Inventory service is never contacted

  # STOCK-N-03
  # Covers: US-01
  # Verifies: Input validation rejects a blank product identifier
  Scenario: STOCK-N-03 — Query stock with an empty product name
    When the Consumer sends a stock-enquiry request with an empty product name to the Sales service
    Then the Sales service returns a validation error response to the Consumer
    And the error indicates that the product name must not be empty
    And the Inventory service is never contacted
```

---

## Feature: Product Purchase

```gherkin
Feature: Product Purchase
  As a Consumer
  I want to purchase a product using my credit card
  So that the product is paid for and allocated to me

  # ─────────────────────────────────────────────
  # Background — shared preconditions
  # ─────────────────────────────────────────────
  Background:
    Given the Sales service is running and accepting requests
    And the Account service is running and accepting requests
    And the Inventory service is running and accepting requests
    And the unit price of "iPhone 17" is TWD 30,000 per unit
    And the only accepted payment method is credit card

  # ═══════════════════════════════════════════
  # HAPPY PATH
  # ═══════════════════════════════════════════

  # PURCH-H-01
  # Covers: US-02 US-03 BR-01 BR-02 BR-03 BR-04 BR-06 BR-08 BR-09
  # Verifies: Full successful SAGA for a single unit — correct ordering and amounts
  Scenario: PURCH-H-01 — Successfully purchase a single unit of iPhone 17
    Given the Consumer's credit card has a credit limit of at least TWD 30,000
    And the product "iPhone 17" has 10 units in stock in the Inventory service
    When the Consumer submits a purchase request for 1 unit of "iPhone 17" using their credit card
    Then the Sales service sends a pre-authorisation request to the Account service for TWD 30,000
    And the Account service successfully pre-authorises TWD 30,000 on the Consumer's credit card
    And only after the pre-authorisation succeeds, the Sales service sends a stock-check request to the Inventory service for 1 unit of "iPhone 17"
    And the Inventory service confirms that 10 units are available, which is greater than or equal to 1
    And only after the stock check confirms sufficient stock, the Sales service sends a charge request to the Account service for TWD 30,000
    And the Account service successfully charges TWD 30,000 to the Consumer's credit card
    And the Inventory service deducts 1 unit from the stock of "iPhone 17" resulting in 9 units
    And the Sales service returns a purchase-success response to the Consumer
    And the response confirms that the purchase of 1 unit of "iPhone 17" for TWD 30,000 is complete

  # PURCH-H-02
  # Covers: US-02 US-03 BR-01 BR-03 BR-09
  # Verifies: Multi-unit purchase — total amount scales correctly with quantity
  Scenario: PURCH-H-02 — Successfully purchase multiple units of iPhone 17
    Given the Consumer's credit card has a credit limit of at least TWD 90,000
    And the product "iPhone 17" has 10 units in stock in the Inventory service
    When the Consumer submits a purchase request for 3 units of "iPhone 17" using their credit card
    Then the Sales service sends a pre-authorisation request to the Account service for TWD 90,000
    And the Account service successfully pre-authorises TWD 90,000 on the Consumer's credit card
    And the Inventory service confirms that 10 units are available, which is greater than or equal to 3
    And the Account service successfully charges TWD 90,000 to the Consumer's credit card
    And the Inventory service deducts 3 units from the stock of "iPhone 17" resulting in 7 units
    And the Sales service returns a purchase-success response to the Consumer
    And the response confirms that the purchase of 3 units of "iPhone 17" for TWD 90,000 is complete

  # ═══════════════════════════════════════════
  # EDGE CASES
  # ═══════════════════════════════════════════

  # PURCH-E-01
  # Covers: BR-03
  # Verifies: Purchase succeeds when requested quantity exactly equals available stock (boundary)
  Scenario: PURCH-E-01 — Purchase quantity exactly equals available stock
    Given the Consumer's credit card has a credit limit of at least TWD 30,000
    And the product "iPhone 17" has exactly 1 unit in stock in the Inventory service
    When the Consumer submits a purchase request for 1 unit of "iPhone 17" using their credit card
    Then the Inventory service confirms that 1 unit is available, which is equal to the requested 1
    And the Account service successfully charges TWD 30,000 to the Consumer's credit card
    And the Inventory service deducts 1 unit from the stock of "iPhone 17" resulting in 0 units
    And the Sales service returns a purchase-success response to the Consumer

  # PURCH-E-02
  # Covers: BR-03 BR-05
  # Verifies: Purchase fails when requested quantity exceeds available stock by exactly 1 (boundary)
  Scenario: PURCH-E-02 — Purchase quantity exceeds available stock by exactly one unit
    Given the Consumer's credit card has a credit limit of at least TWD 60,000
    And the product "iPhone 17" has exactly 1 unit in stock in the Inventory service
    When the Consumer submits a purchase request for 2 units of "iPhone 17" using their credit card
    Then the Account service successfully pre-authorises TWD 60,000 on the Consumer's credit card
    And the Inventory service reports only 1 unit available, which is less than the requested 2
    And the Sales service sends a pre-authorisation release request to the Account service for TWD 60,000
    And the Account service releases the pre-authorisation of TWD 60,000
    And the Inventory service stock for "iPhone 17" remains at 1 unit
    And the Sales service returns a purchase-failure response to the Consumer
    And the failure reason indicates insufficient stock

  # PURCH-E-03
  # Covers: BR-02
  # Verifies: The Inventory service is never contacted before pre-authorisation completes
  Scenario: PURCH-E-03 — Pre-authorisation step is enforced before stock check
    Given the Consumer's credit card has a credit limit of at least TWD 30,000
    And the product "iPhone 17" has 10 units in stock in the Inventory service
    When the Consumer submits a purchase request for 1 unit of "iPhone 17" using their credit card
    Then the Sales service contacts the Account service for pre-authorisation before contacting the Inventory service
    And the Inventory service receives a stock-check request only after the Account service has confirmed pre-authorisation

  # PURCH-E-04
  # Covers: BR-06
  # Verifies: Stock is not deducted when the charge step fails
  Scenario: PURCH-E-04 — Stock is not deducted when the charge step fails after stock confirmation
    Given the Consumer's credit card has a credit limit of at least TWD 30,000
    And the product "iPhone 17" has 10 units in stock in the Inventory service
    And the Account service will fail the charge request
    When the Consumer submits a purchase request for 1 unit of "iPhone 17" using their credit card
    Then the Account service successfully pre-authorises TWD 30,000 on the Consumer's credit card
    And the Inventory service confirms that 10 units are available
    And the Account service fails the charge request
    And the Inventory service stock for "iPhone 17" remains at 10 units
    And the Sales service returns a purchase-failure response to the Consumer
    And the failure reason indicates a payment charge failure

  # ═══════════════════════════════════════════
  # NEGATIVE / FAILURE CASES
  # ═══════════════════════════════════════════

  # PURCH-N-01
  # Covers: US-02 US-03 BR-05
  # Verifies: SAGA compensation — pre-auth fails, no stock check, no charge
  Scenario: PURCH-N-01 — Purchase fails because pre-authorisation is declined
    Given the Consumer's credit card has insufficient credit for TWD 30,000
    And the product "iPhone 17" has 10 units in stock in the Inventory service
    When the Consumer submits a purchase request for 1 unit of "iPhone 17" using their credit card
    Then the Account service declines the pre-authorisation request for TWD 30,000
    And the Sales service does not contact the Inventory service for a stock check
    And the Account service is not asked to charge the Consumer
    And the Inventory service stock for "iPhone 17" remains at 10 units
    And the Sales service returns a purchase-failure response to the Consumer
    And the failure reason indicates that pre-authorisation was declined

  # PURCH-N-02
  # Covers: US-02 US-03 BR-03 BR-05
  # Verifies: SAGA compensation — insufficient stock triggers pre-auth release, no charge
  Scenario: PURCH-N-02 — Purchase fails because stock is insufficient
    Given the Consumer's credit card has a credit limit of at least TWD 30,000
    And the product "iPhone 17" has 0 units in stock in the Inventory service
    When the Consumer submits a purchase request for 1 unit of "iPhone 17" using their credit card
    Then the Account service successfully pre-authorises TWD 30,000 on the Consumer's credit card
    And the Inventory service reports 0 units available, which is less than the requested 1
    And the Sales service sends a pre-authorisation release request to the Account service for TWD 30,000
    And the Account service releases the pre-authorisation of TWD 30,000
    And the Account service is not asked to charge the Consumer
    And the Inventory service stock for "iPhone 17" remains at 0 units
    And the Sales service returns a purchase-failure response to the Consumer
    And the failure reason indicates insufficient stock

  # PURCH-N-03
  # Covers: US-02 US-03 BR-04 BR-05
  # Verifies: SAGA compensation — charge fails after stock confirmed, pre-auth released, stock unchanged
  Scenario: PURCH-N-03 — Purchase fails because the charge step is declined after stock confirmation
    Given the Consumer's credit card has a credit limit of at least TWD 30,000
    And the product "iPhone 17" has 10 units in stock in the Inventory service
    And the Account service will decline the charge request after a successful pre-authorisation
    When the Consumer submits a purchase request for 1 unit of "iPhone 17" using their credit card
    Then the Account service successfully pre-authorises TWD 30,000 on the Consumer's credit card
    And the Inventory service confirms that 10 units are available
    And the Account service declines the charge request for TWD 30,000
    And the Sales service sends a pre-authorisation release request to the Account service for TWD 30,000
    And the Account service releases the pre-authorisation of TWD 30,000
    And the Inventory service stock for "iPhone 17" remains at 10 units
    And the Sales service returns a purchase-failure response to the Consumer
    And the failure reason indicates that the payment charge was declined

  # PURCH-N-04
  # Covers: US-02
  # Verifies: Input validation rejects a zero-quantity purchase request
  Scenario: PURCH-N-04 — Purchase request with zero quantity is rejected
    When the Consumer submits a purchase request for 0 units of "iPhone 17" using their credit card
    Then the Sales service returns a validation error response to the Consumer
    And the error indicates that the purchase quantity must be greater than zero
    And the Account service is never contacted
    And the Inventory service is never contacted

  # PURCH-N-05
  # Covers: BR-02 BR-05
  # Verifies: Account service unavailable at pre-auth step — SAGA does not proceed
  Scenario: PURCH-N-05 — Purchase fails because the Account service is unavailable during pre-authorisation
    Given the Account service is unavailable
    And the product "iPhone 17" has 10 units in stock in the Inventory service
    When the Consumer submits a purchase request for 1 unit of "iPhone 17" using their credit card
    Then the Sales service attempts to contact the Account service for pre-authorisation and receives no response
    And the Sales service does not contact the Inventory service for a stock check
    And the Inventory service stock for "iPhone 17" remains at 10 units
    And the Sales service returns a purchase-failure response to the Consumer
    And the failure reason indicates that the payment service is temporarily unavailable

  # PURCH-N-06
  # Covers: BR-03 BR-05
  # Verifies: Inventory service unavailable at stock-check step — pre-auth is released
  Scenario: PURCH-N-06 — Purchase fails because the Inventory service is unavailable during stock check
    Given the Consumer's credit card has a credit limit of at least TWD 30,000
    And the Inventory service is unavailable
    When the Consumer submits a purchase request for 1 unit of "iPhone 17" using their credit card
    Then the Account service successfully pre-authorises TWD 30,000 on the Consumer's credit card
    And the Sales service attempts to contact the Inventory service for a stock check and receives no response
    And the Sales service sends a pre-authorisation release request to the Account service for TWD 30,000
    And the Account service releases the pre-authorisation of TWD 30,000
    And the Account service is not asked to charge the Consumer
    And the Sales service returns a purchase-failure response to the Consumer
    And the failure reason indicates that the inventory service is temporarily unavailable

  # PURCH-N-07
  # Covers: BR-04 BR-05
  # Verifies: Account service unavailable at charge step — pre-auth released, stock unchanged
  Scenario: PURCH-N-07 — Purchase fails because the Account service is unavailable during the charge step
    Given the Consumer's credit card has a credit limit of at least TWD 30,000
    And the product "iPhone 17" has 10 units in stock in the Inventory service
    And the Account service will become unavailable after completing pre-authorisation
    When the Consumer submits a purchase request for 1 unit of "iPhone 17" using their credit card
    Then the Account service successfully pre-authorises TWD 30,000 on the Consumer's credit card
    And the Inventory service confirms that 10 units are available
    And the Sales service attempts to contact the Account service for the charge and receives no response
    And the Sales service sends a pre-authorisation release request to the Account service for TWD 30,000
    And the Inventory service stock for "iPhone 17" remains at 10 units
    And the Sales service returns a purchase-failure response to the Consumer
    And the failure reason indicates that the payment service is temporarily unavailable
```

---

## Feature: Product Return

```gherkin
Feature: Product Return
  As a Consumer
  I want to return a previously purchased product
  So that I receive a refund and the stock is restored

  # ─────────────────────────────────────────────
  # Background — shared preconditions
  # ─────────────────────────────────────────────
  Background:
    Given the Sales service is running and accepting requests
    And the Account service is running and accepting requests
    And the Inventory service is running and accepting requests
    And the unit price of "iPhone 17" is TWD 30,000 per unit

  # ═══════════════════════════════════════════
  # HAPPY PATH
  # ═══════════════════════════════════════════

  # RETN-H-01
  # Covers: US-04 BR-07 BR-09
  # Verifies: Full successful return — refund issued and stock restored
  # Note: Step ordering within return SAGA is subject to OQ-01; this scenario
  #       reflects the ordering stated in US-04 AC (refund first, then stock increment)
  Scenario: RETN-H-01 — Successfully return a single previously purchased unit of iPhone 17
    Given the Consumer has a confirmed purchase record for 1 unit of "iPhone 17" at TWD 30,000
    And the product "iPhone 17" currently has 9 units in stock in the Inventory service
    When the Consumer submits a return request for 1 unit of "iPhone 17"
    Then the Sales service sends a refund request to the Account service for TWD 30,000
    And the Account service successfully refunds TWD 30,000 to the Consumer's credit card
    And the Sales service sends a stock-increment request to the Inventory service for 1 unit of "iPhone 17"
    And the Inventory service increments the stock of "iPhone 17" by 1 resulting in 10 units
    And the Sales service returns a return-success response to the Consumer
    And the response confirms that 1 unit of "iPhone 17" has been returned and TWD 30,000 has been refunded

  # ═══════════════════════════════════════════
  # EDGE CASES
  # (No additional edge cases can be fully specified without resolution of OQ-01)
  # ═══════════════════════════════════════════

  # ═══════════════════════════════════════════
  # NEGATIVE / FAILURE CASES
  # ═══════════════════════════════════════════

  # RETN-N-01
  # Covers: US-04
  # Verifies: Return fails when the Account service declines the refund
  # Note: Compensation behaviour for this failure is subject to OQ-01 / OQ-03
  Scenario: RETN-N-01 — Return fails because the Account service declines the refund
    Given the Consumer has a confirmed purchase record for 1 unit of "iPhone 17" at TWD 30,000
    And the product "iPhone 17" currently has 9 units in stock in the Inventory service
    And the Account service will decline the refund request
    When the Consumer submits a return request for 1 unit of "iPhone 17"
    Then the Account service declines the refund request for TWD 30,000
    And the Inventory service stock for "iPhone 17" remains at 9 units
    And the Sales service returns a return-failure response to the Consumer
    And the failure reason indicates that the refund was declined

  # RETN-N-02
  # Covers: US-04 BR-07
  # Verifies: Return fails when the Inventory service fails to increment stock after refund
  # Note: Whether the refund is reversed is subject to OQ-01 / OQ-03
  Scenario: RETN-N-02 — Return fails because the Inventory service fails to increment stock
    Given the Consumer has a confirmed purchase record for 1 unit of "iPhone 17" at TWD 30,000
    And the product "iPhone 17" currently has 9 units in stock in the Inventory service
    And the Inventory service will fail the stock-increment request
    When the Consumer submits a return request for 1 unit of "iPhone 17"
    Then the Account service successfully refunds TWD 30,000 to the Consumer's credit card
    And the Inventory service fails to increment the stock of "iPhone 17"
    And the Sales service returns a return-failure response to the Consumer
    And the failure reason indicates that the stock could not be restored
    # ⚠️ OQ-01 / OQ-03: Whether the refund is reversed as compensation is not yet specified.
    # This scenario must be revisited once OQ-01 and OQ-03 are resolved.

  # RETN-N-03
  # Covers: US-04
  # Verifies: Return fails when the Account service is unavailable
  Scenario: RETN-N-03 — Return fails because the Account service is unavailable
    Given the Consumer has a confirmed purchase record for 1 unit of "iPhone 17" at TWD 30,000
    And the product "iPhone 17" currently has 9 units in stock in the Inventory service
    And the Account service is unavailable
    When the Consumer submits a return request for 1 unit of "iPhone 17"
    Then the Sales service attempts to contact the Account service for a refund and receives no response
    And the Inventory service stock for "iPhone 17" remains at 9 units
    And the Sales service returns a return-failure response to the Consumer
    And the failure reason indicates that the payment service is temporarily unavailable

  # RETN-N-04
  # Covers: US-04 BR-07
  # Verifies: Return fails when the Inventory service is unavailable
  # Note: Whether the refund is reversed is subject to OQ-01 / OQ-03
  Scenario: RETN-N-04 — Return fails because the Inventory service is unavailable
    Given the Consumer has a confirmed purchase record for 1 unit of "iPhone 17" at TWD 30,000
    And the product "iPhone 17" currently has 9 units in stock in the Inventory service
    And the Inventory service is unavailable
    When the Consumer submits a return request for 1 unit of "iPhone 17"
    Then the Account service successfully refunds TWD 30,000 to the Consumer's credit card
    And the Sales service attempts to contact the Inventory service for a stock increment and receives no response
    And the Sales service returns a return-failure response to the Consumer
    And the failure reason indicates that the inventory service is temporarily unavailable
    # ⚠️ OQ-01 / OQ-03: Whether the refund is reversed as compensation is not yet specified.
    # This scenario must be revisited once OQ-01 and OQ-03 are resolved.

  # RETN-N-05
  # Covers: US-04
  # Verifies: Input validation rejects a zero-quantity return request
  Scenario: RETN-N-05 — Return request with zero quantity is rejected
    Given the Consumer has a confirmed purchase record for 1 unit of "iPhone 17" at TWD 30,000
    When the Consumer submits a return request for 0 units of "iPhone 17"
    Then the Sales service returns a validation error response to the Consumer
    And the error indicates that the return quantity must be greater than zero
    And the Account service is never contacted
    And the Inventory service is never contacted
```

---

## Coverage Report

### Scenario Count by Feature and Type

| Feature | Happy | Edge | Negative | Total |
|---|---|---|---|---|
| Product Stock Enquiry | 2 | 1 | 3 | **6** |
| Product Purchase | 2 | 4 | 7 | **13** |
| Product Return | 1 | 0 | 5 | **6** |
| **Total** | **5** | **5** | **15** | **25** |

> Edge-case count for Product Return is 0 because the return SAGA step ordering and compensation rules are blocked by **OQ-01** and **OQ-03**. Additional edge cases must be authored once those open questions are resolved.

---

### Business Rule Coverage Matrix

| Rule | Scenario(s) | Status |
|---|---|---|
| BR-01 — iPhone 17 unit price TWD 30,000 | PURCH-H-01, PURCH-H-02, PURCH-E-01, PURCH-E-02, RETN-H-01 | ✅ Covered |
| BR-02 — Pre-auth before stock check | PURCH-H-01, PURCH-E-03, PURCH-N-01, PURCH-N-05 | ✅ Covered |
| BR-03 — Stock ≥ requested quantity gate | PURCH-H-01, PURCH-H-02, PURCH-E-01, PURCH-E-02, PURCH-N-02, PURCH-N-06 | ✅ Covered |
| BR-04 — Charge only after stock confirmed | PURCH-H-01, PURCH-E-04, PURCH-N-01, PURCH-N-07 | ✅ Covered |
| BR-05 — SAGA compensation on failure | PURCH-E-02, PURCH-N-01, PURCH-N-02, PURCH-N-03, PURCH-N-05, PURCH-N-06, PURCH-N-07 | ✅ Covered |
| BR-06 — Stock deducted only on confirmed sale | PURCH-H-01, PURCH-H-02, PURCH-E-01, PURCH-E-04 | ✅ Covered |
| BR-07 — Stock incremented on return | RETN-H-01, RETN-N-02, RETN-N-04 | ✅ Covered |
| BR-08 — Credit card only | PURCH-H-01 Background | ✅ Covered |
| BR-09 — Currency TWD | PURCH-H-01, PURCH-H-02, RETN-H-01 | ✅ Covered |

---

### Open Question Impact Register

| OQ | Affected Scenarios | Impact |
|---|---|---|
| **OQ-01** — Return flow step ordering | RETN-H-01, RETN-N-02, RETN-N-04 | Scenarios authored on the ordering stated in US-04 AC; must be re-validated when OQ-01 is resolved. |
| **OQ-02** — Price fixed vs. configurable | PURCH-H-01, PURCH-H-02, PURCH-E-01, PURCH-E-02, RETN-H-01 | If price becomes configurable, Background setup and amount assertions must be parameterised. |
| **OQ-03** — Explicit compensation actions | PURCH-E-02, PURCH-N-02, PURCH-N-03, PURCH-N-06, PURCH-N-07, RETN-N-02, RETN-N-04 | Compensation steps in return failure scenarios are marked with inline warnings; must be completed once OQ-03 is resolved. |
| **OQ-04** — Timing of stock deduction | PURCH-H-01, PURCH-E-04 | Scenarios assume deduction occurs after charge confirmation (BR-06); must be verified against final implementation decision. |