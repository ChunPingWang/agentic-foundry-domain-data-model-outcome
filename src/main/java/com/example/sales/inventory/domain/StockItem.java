package com.example.sales.inventory.domain;

/**
 * Inventory bounded context domain model (pure, no JPA annotations).
 */
public class StockItem {
    private final String productName;
    private int quantity;

    public StockItem(String productName, int quantity) {
        if (productName == null || productName.isBlank()) {
            throw new IllegalArgumentException("productName must not be blank");
        }
        if (quantity < 0) {
            throw new IllegalArgumentException("quantity must not be negative");
        }
        this.productName = productName;
        this.quantity = quantity;
    }

    public boolean hasAtLeast(int requested) {
        return this.quantity >= requested;
    }

    public void deduct(int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("deduction amount must be positive");
        }
        if (!hasAtLeast(amount)) {
            throw new IllegalStateException("insufficient stock");
        }
        this.quantity -= amount;
    }

    public void increment(int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("increment amount must be positive");
        }
        this.quantity += amount;
    }

    public String getProductName() {
        return productName;
    }

    public int getQuantity() {
        return quantity;
    }
}