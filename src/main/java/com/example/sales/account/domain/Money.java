package com.example.sales.account.domain;

import java.math.BigDecimal;

/**
 * Account bounded context value object. Currency fixed to TWD (BR-09).
 */
public record Money(BigDecimal amount) {
    public static final String CURRENCY = "TWD";

    public Money {
        if (amount == null || amount.signum() < 0) {
            throw new IllegalArgumentException("amount must be non-negative");
        }
    }

    public static Money of(long value) {
        return new Money(BigDecimal.valueOf(value));
    }
}