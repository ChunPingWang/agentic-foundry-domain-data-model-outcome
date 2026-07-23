package com.example.sales;

import com.example.sales.account.application.PaymentPort;
import com.example.sales.account.domain.Money;
import com.example.sales.inventory.application.InventoryPort;
import com.example.sales.sales.application.SalesUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * PURCH-N-03 / PURCH-E-04: charge fails after stock deduction -> stock restored
 * and reservation released (BR-04, BR-05, BR-06).
 */
@SpringBootTest
class ChargeFailureCompensationTest extends AbstractPostgresTest {

    @TestConfiguration
    static class FailingChargeConfig {
        @Bean
        @Primary
        PaymentPort failingChargePaymentPort() {
            return new PaymentPort() {
                @Override
                public String preAuthorise(String cardId, Money amount) {
                    return "auth-123";
                }

                @Override
                public void charge(String authId) {
                    throw new com.example.sales.account.application.PaymentDeclinedException(
                            "charge declined");
                }

                @Override
                public void release(String authId) {
                    // no-op compensation
                }

                @Override
                public void refund(String cardId, Money amount) {
                    // no-op
                }
            };
        }
    }

    @Autowired
    SalesUseCase salesUseCase;

    @Autowired
    InventoryPort inventoryPort;

    @Test
    void chargeFailureRestoresStock() {
        inventoryPort.increment("ChargeFailProduct", 10);

        SalesUseCase.PurchaseResult result =
                salesUseCase.purchase("ChargeFailProduct", 4, "CARD-OK");

        assertFalse(result.success());
        // stock deducted then restored via compensation
        assertEquals(10, inventoryPort.currentQuantity("ChargeFailProduct"));
    }
}