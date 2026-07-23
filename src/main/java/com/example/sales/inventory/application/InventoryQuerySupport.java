package com.example.sales.inventory.application;

/**
 * Extension contract for the SAGA stock-availability gate (BR-03).
 * Implemented by InventoryService and satisfied via the default method on
 * InventoryPort below.
 */
public interface InventoryQuerySupport {
    boolean currentQuantityAtLeast(String productName, int quantity);
}