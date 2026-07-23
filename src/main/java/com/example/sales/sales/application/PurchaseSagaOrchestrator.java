package com.example.sales.sales.application;

import com.example.sales.account.application.PaymentPort;
import com.example.sales.account.domain.Money;
import com.example.sales.inventory.application.InventoryAvailability;
import com.example.sales.inventory.application.InventoryPort;
import com.example.sales.sales.domain.Product;
import org.springframework.stereotype.Service;

/**
 * SAGA orchestrator for the purchase and return flows.
 *
 * NOTE (fallback rationale): Apache Camel's saga-starter is not yet compatible
 * with Spring Boot 4.1, so per the hard-constraint fallback clause we implement
 * an explicit Spring-orchestrated SAGA with try/compensation steps below.
 *
 * Purchase ordering (BR-02, BR-03, BR-04, BR-06):
 *   1. pre-authorise full amount (Account)   -- compensation: release
 *   2. check stock >= requested (Inventory)  -- gate (BR-03)
 *   3. deduct stock (Inventory)              -- compensation: increment
 *   4. charge the pre-authorised amount (Account)
 * On any failure, previously completed steps are compensated (BR-05).
 */
@Service
public class PurchaseSagaOrchestrator implements SalesUseCase {

    private final PaymentPort paymentPort;
    private final InventoryPort inventoryPort;
    private final InventoryAvailability inventoryAvailability;

    public PurchaseSagaOrchestrator(PaymentPort paymentPort,
                                    InventoryPort inventoryPort,
                                    InventoryAvailability inventoryAvailability) {
        this.paymentPort = paymentPort;
        this.inventoryPort = inventoryPort;
        this.inventoryAvailability = inventoryAvailability;
    }

    @Override
    public int queryStock(String productName) {
        if (productName == null || productName.isBlank()) {
            throw new IllegalArgumentException("productName must not be blank");
        }
        return inventoryPort.currentQuantity(productName);
    }

    @Override
    public PurchaseResult purchase(String productName, int quantity, String cardId) {
        if (productName == null || productName.isBlank()) {
            return PurchaseResult.fail("productName must not be blank");
        }
        if (quantity <= 0) {
            return PurchaseResult.fail("quantity must be positive");
        }

        Money total = Product.totalPrice(productName, quantity);

        String authId = null;
        boolean stockDeducted = false;
        try {
            // Step 1 — pre-authorise BEFORE stock check (BR-02).
            authId = paymentPort.preAuthorise(cardId, total);

            // Step 2 — stock availability gate (BR-03).
            if (!inventoryAvailability.currentQuantityAtLeast(productName, quantity)) {
                compensate(authId, false, productName, quantity);
                return PurchaseResult.fail("Insufficient stock for " + productName);
            }

            // Step 3 — deduct stock (BR-06).
            inventoryPort.deduct(productName, quantity);
            stockDeducted = true;

            // Step 4 — charge (BR-04: only after stock confirmed).
            paymentPort.charge(authId);

            return PurchaseResult.ok();
        } catch (RuntimeException ex) {
            compensate(authId, stockDeducted, productName, quantity);
            return PurchaseResult.fail(ex.getMessage());
        }
    }

    private void compensate(String authId, boolean stockDeducted, String productName, int quantity) {
        // Compensate in reverse order (BR-05).
        if (stockDeducted) {
            safe(() -> inventoryPort.increment(productName, quantity));
        }
        if (authId != null) {
            safe(() -> paymentPort.release(authId));
        }
    }

    @Override
    public ReturnResult returnProduct(String productName, int quantity, String cardId) {
        if (productName == null || productName.isBlank()) {
            return ReturnResult.fail("productName must not be blank");
        }
        if (quantity <= 0) {
            return ReturnResult.fail("quantity must be positive");
        }

        Money total = Product.totalPrice(productName, quantity);

        boolean refunded = false;
        try {
            // Step 1 — refund the charged amount (US-04).
            paymentPort.refund(cardId, total);
            refunded = true;

            // Step 2 — restore stock (BR-07).
            inventoryPort.increment(productName, quantity);

            return ReturnResult.ok();
        } catch (RuntimeException ex) {
            return ReturnResult.fail(ex.getMessage() + (refunded ? " (refund issued, restock failed)" : ""));
        }
    }

    private void safe(Runnable r) {
        try {
            r.run();
        } catch (RuntimeException ignored) {
            // best-effort compensation
        }
    }
}