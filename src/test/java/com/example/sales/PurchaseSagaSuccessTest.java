package com.example.sales;

import com.example.sales.inventory.application.InventoryPort;
import com.example.sales.sales.application.SalesUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class PurchaseSagaSuccessTest extends AbstractPostgresTest {

    @Autowired
    SalesUseCase salesUseCase;

    @Autowired
    InventoryPort inventoryPort;

    @Test
    void successfulPurchaseDeductsStock() {
        inventoryPort.increment("SuccessProduct", 10);

        SalesUseCase.PurchaseResult result =
                salesUseCase.purchase("SuccessProduct", 3, "CARD-OK");

        assertTrue(result.success(), result.message());
        assertEquals(7, inventoryPort.currentQuantity("SuccessProduct"));
    }

    @Test
    void exactStockBoundarySucceeds() {
        inventoryPort.increment("BoundaryProduct", 5);

        SalesUseCase.PurchaseResult result =
                salesUseCase.purchase("BoundaryProduct", 5, "CARD-OK");

        assertTrue(result.success(), result.message());
        assertEquals(0, inventoryPort.currentQuantity("BoundaryProduct"));
    }
}