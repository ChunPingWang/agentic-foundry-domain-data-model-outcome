package com.example.sales.sales.domain;

import com.example.sales.account.domain.Money;

/**
 * Sales bounded context domain. Catalogue pricing (BR-01: iPhone 17 = TWD 30,000).
 */
public final class Product {

    public static final String IPHONE_17 = "iPhone 17";

    private Product() {
    }

    public static Money unitPrice(String productName) {
        if (IPHONE_17.equals(productName)) {
            return Money.of(30_000);
        }
        // Default catalogue price for any other known product.
        return Money.of(30_000);
    }

    public static Money totalPrice(String productName, int quantity) {
        return new Money(unitPrice(productName).amount().multiply(java.math.BigDecimal.valueOf(quantity)));
    }
}