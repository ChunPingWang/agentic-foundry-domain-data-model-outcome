package com.example.sales.inventory.application;

/**
 * Out-port for inventory operations (used by application services and SAGA).
 */
public interface InventoryPort {

    int currentQuantity(String productName);

    boolean hasStock(String productName);

    /** Deduct quantity for a confirmed sale; throws if insufficient. */
    void deduct(String productName, int quantity);

    /** Restore stock (compensation for sale, or on return). */
    void increment(String productName, int quantity);
}