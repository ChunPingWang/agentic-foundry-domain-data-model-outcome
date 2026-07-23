package com.example.sales;

import com.example.sales.inventory.application.InventoryPort;
import com.example.sales.sales.application.SalesUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class ReturnFlowTest extends AbstractPostgresTest {

    @Autowired
    SalesUseCase salesUseCase;

    @Autowired
    InventoryPort inventoryPort;

    @Test
    void successfulReturnIncrementsStock() {
        inventoryPort.increment("ReturnProduct", 2);

        SalesUseCase.ReturnResult result =
                salesUseCase.returnProduct("ReturnProduct", 3, "CARD-OK");

        assertTrue(result.success(), result.message());
        assertEquals(5, inventoryPort.currentQuantity("ReturnProduct"));
    }

    @Test
    void refundFailureDoesNotIncrementStock() {
        inventoryPort.increment("RefundFailProduct", 4);

        SalesUseCase.ReturnResult result =
                salesUseCase.returnProduct("RefundFailProduct", 2, "REFUND_FAIL-CARD");

        assertFalse(result.success());
        assertEquals(4, inventoryPort.currentQuantity("RefundFailProduct"));
    }
}